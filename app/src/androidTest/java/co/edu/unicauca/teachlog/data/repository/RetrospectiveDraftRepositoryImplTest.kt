package co.edu.unicauca.teachlog.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.SessionEntity
import co.edu.unicauca.teachlog.data.remote.api.TrackingEventsApi
import co.edu.unicauca.teachlog.data.remote.api.ActivitySessionsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionDetailDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionSummaryDto
import co.edu.unicauca.teachlog.data.remote.dto.EventBatchRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.EventBatchResponseDto
import co.edu.unicauca.teachlog.data.remote.dto.RejectedEventDto
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.CaptureMode
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.RetrospectiveDraft
import co.edu.unicauca.teachlog.domain.model.SessionState
import co.edu.unicauca.teachlog.domain.repository.SessionTimeOverlapException
import java.time.Clock
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull

@RunWith(AndroidJUnit4::class)
class RetrospectiveDraftRepositoryImplTest {
    private lateinit var database: TeachLogDatabase
    private val clock = Clock.fixed(Instant.parse("2026-08-17T16:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TeachLogDatabase::class.java,
        ).build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun draftSurvivesRepositoryRoundTripAndIsIsolatedByTeacher() = runBlocking {
        val repository = RetrospectiveDraftRepositoryImpl(database)
        val draft = retrospectiveDraft()

        repository.save("teacher-1", draft)

        assertEquals(draft, repository.get("teacher-1", draft.id))
        assertNull(repository.get("teacher-2", draft.id))
    }

    @Test
    fun discardDeletesOnlyTheEditableDraft() = runBlocking {
        val repository = RetrospectiveDraftRepositoryImpl(database)
        val draft = retrospectiveDraft()
        repository.save(TEACHER_ID, draft)

        repository.discard(TEACHER_ID, draft.id)

        assertNull(repository.get(TEACHER_ID, draft.id))
        assertNull(database.sessionDao().getSession(draft.id.toString()))
        assertTrue(database.pendingEventDao().getPendingBatch(TEACHER_ID, 50).isEmpty())
    }

    @Test
    fun fullyClassifiedDraftCreatesOneAtomicChronologicalBatch() = runBlocking {
        val repository = RetrospectiveDraftRepositoryImpl(database, clock)
        val draft = retrospectiveDraft()
        repository.save(TEACHER_ID, draft)

        val prepared = repository.prepareSubmission(TEACHER_ID, draft.id)
        val events = database.pendingEventDao().getPendingBatchById(
            TEACHER_ID,
            prepared.batchId.toString(),
        )
        val storedSession = database.sessionDao().getSession(draft.id.toString())

        assertEquals(3, prepared.eventCount)
        assertEquals(
            listOf("SessionStarted", "ActivityStarted", "SessionCompleted"),
            events.map { it.eventType },
        )
        assertEquals(listOf(1L, 2L, 3L), events.map { it.sequenceNumber })
        assertEquals(
            listOf(draft.startedAt, draft.startedAt, draft.endedAt),
            events.map { Instant.ofEpochMilli(it.occurredAtEpochMillis) },
        )
        assertTrue(events.all { it.batchId == prepared.batchId.toString() })
        assertTrue(
            events.first().payloadJson.contains(
                "\"teaching_context_id\":\"${draft.teachingContextId}\""
            )
        )
        assertEquals(CaptureMode.RETROSPECTIVE.name, storedSession?.session?.captureMode)
        assertEquals(SessionState.COMPLETED.name, storedSession?.session?.state)
        assertEquals(draft.teachingContextId.toString(), storedSession?.session?.teachingContextId)
    }

    @Test
    fun incompleteDraftDoesNotCreateBatchOrConsumeSequence() = runBlocking {
        val repository = RetrospectiveDraftRepositoryImpl(database, clock)
        val draft = retrospectiveDraft().let { complete ->
            complete.copy(periods = complete.periods.map { it.copy(activity = null) })
        }
        repository.save(TEACHER_ID, draft)

        val result = runCatching { repository.prepareSubmission(TEACHER_ID, draft.id) }

        assertTrue(result.isFailure)
        assertNull(database.deviceStateDao().get())
        assertTrue(database.pendingEventDao().getPendingBatch(TEACHER_ID, 50).isEmpty())
        assertNotNull(repository.get(TEACHER_ID, draft.id))
    }

    @Test
    fun localOverlapPreservesDraftWithoutCreatingBatch() = runBlocking {
        val repository = RetrospectiveDraftRepositoryImpl(database, clock)
        val draft = retrospectiveDraft()
        database.sessionDao().upsertSession(
            SessionEntity(
                id = UUID.randomUUID().toString(),
                teacherId = TEACHER_ID,
                captureMode = CaptureMode.LIVE.name,
                state = SessionState.COMPLETED.name,
                startedAtEpochMillis = Instant.parse("2026-08-17T12:30:00Z").toEpochMilli(),
                endedAtEpochMillis = Instant.parse("2026-08-17T13:30:00Z").toEpochMilli(),
                version = null,
            )
        )
        repository.save(TEACHER_ID, draft)

        val result = runCatching { repository.prepareSubmission(TEACHER_ID, draft.id) }

        assertTrue(result.exceptionOrNull() is SessionTimeOverlapException)
        assertTrue(database.pendingEventDao().getPendingBatch(TEACHER_ID, 50).isEmpty())
        assertNotNull(repository.get(TEACHER_ID, draft.id))
    }

    @Test
    fun remoteOverlapPreservesDraftWithoutCreatingBatch() = runBlocking {
        val remote = remoteSession(
            start = "2026-08-17T13:30:00Z",
            end = "2026-08-17T14:30:00Z",
        )
        val api = FakeActivitySessionsApi(listOf(remote))
        val repository = RetrospectiveDraftRepositoryImpl(
            database = database,
            clock = clock,
            activitySessionsApi = api,
        )
        val draft = retrospectiveDraft()
        repository.save(TEACHER_ID, draft)

        val result = runCatching { repository.prepareSubmission(TEACHER_ID, draft.id) }

        assertTrue(result.exceptionOrNull() is SessionTimeOverlapException)
        assertEquals(draft.startedAt.toString(), api.startedFrom)
        assertEquals(draft.endedAt.toString(), api.startedTo)
        assertTrue(database.pendingEventDao().getPendingBatch(TEACHER_ID, 50).isEmpty())
        assertNotNull(repository.get(TEACHER_ID, draft.id))
    }

    @Test
    fun remoteTransportFailureAllowsOfflineBatchPreparation() = runBlocking {
        val api = FakeActivitySessionsApi(emptyList()).apply {
            failure = IOException("offline")
        }
        val repository = RetrospectiveDraftRepositoryImpl(
            database = database,
            clock = clock,
            activitySessionsApi = api,
        )
        val draft = retrospectiveDraft()
        repository.save(TEACHER_ID, draft)

        val prepared = repository.prepareSubmission(TEACHER_ID, draft.id)

        assertEquals(3, prepared.eventCount)
    }

    @Test
    fun completeAcceptanceDeletesRetrospectiveDraft() = runBlocking {
        val repository = RetrospectiveDraftRepositoryImpl(database, clock)
        val draft = retrospectiveDraft()
        repository.save(TEACHER_ID, draft)
        repository.prepareSubmission(TEACHER_ID, draft.id)

        val result = EventSyncRepositoryImpl(database, RespondingApi(reject = false))
            .syncNextBatch(TEACHER_ID)

        assertEquals(3, result.syncedCount)
        assertNull(repository.get(TEACHER_ID, draft.id))
        assertNotNull(database.sessionDao().getSession(draft.id.toString()))
    }

    @Test
    fun rejectionPreservesDraftAndMarksWholeBatchAsError() = runBlocking {
        val repository = RetrospectiveDraftRepositoryImpl(database, clock)
        val draft = retrospectiveDraft()
        repository.save(TEACHER_ID, draft)
        val prepared = repository.prepareSubmission(TEACHER_ID, draft.id)
        val eventIds = database.pendingEventDao().getPendingBatchById(
            TEACHER_ID,
            prepared.batchId.toString(),
        ).map { it.id }

        val result = EventSyncRepositoryImpl(database, RespondingApi(reject = true))
            .syncNextBatch(TEACHER_ID)
        val events = database.pendingEventDao().getByIds(eventIds)

        assertEquals(3, result.errorCount)
        assertNotNull(repository.get(TEACHER_ID, draft.id))
        assertNotNull(database.sessionDao().getSession(draft.id.toString()))
        assertEquals(listOf("ERROR", "ERROR", "ERROR"), events.map { it.syncState })
    }

    private fun retrospectiveDraft(): RetrospectiveDraft {
        val start = Instant.parse("2026-08-17T13:00:00Z")
        val end = Instant.parse("2026-08-17T15:00:00Z")
        return RetrospectiveDraft(
            id = UUID.randomUUID(),
            teachingContextId = UUID.fromString("11111111-1111-4111-8111-111111111111"),
            zoneId = "America/Bogota",
            startedAt = start,
            endedAt = end,
            periods = listOf(
                DraftActivityPeriod(
                    id = UUID.randomUUID(),
                    activity = ActivityReference(UUID.randomUUID(), "Planeación"),
                    startedAt = start,
                    endedAt = end,
                )
            ),
        )
    }

    private class RespondingApi(
        private val reject: Boolean,
    ) : TrackingEventsApi {
        override suspend fun sendBatch(request: EventBatchRequestDto): EventBatchResponseDto {
            val ids = request.events.map { it.getValue("event_id").jsonPrimitive.content }
            return if (reject) {
                EventBatchResponseDto(
                    rejected = listOf(RejectedEventDto(ids.first(), "overlap detected"))
                )
            } else {
                EventBatchResponseDto(accepted = ids)
            }
        }
    }

    private class FakeActivitySessionsApi(
        private val sessions: List<ActivitySessionDetailDto>,
    ) : ActivitySessionsApi {
        var failure: Throwable? = null
        var startedFrom: String? = null
        var startedTo: String? = null

        override suspend fun getSessions(
            startedFrom: String?,
            startedTo: String?,
            limit: Int,
            offset: Int,
        ): List<ActivitySessionSummaryDto> {
            failure?.let { throw it }
            this.startedFrom = startedFrom
            this.startedTo = startedTo
            return sessions.drop(offset).take(limit).map { session ->
                ActivitySessionSummaryDto(
                    id = session.id,
            teaching_context_id = "11111111-1111-4111-8111-111111111111",
                    state = session.state,
                    capture_mode = session.capture_mode,
                    started_at = session.started_at,
                    ended_at = session.ended_at,
                    total_duration_seconds = 0,
                    segment_count = session.segments.size,
                )
            }
        }

        override suspend fun getSession(sessionId: String): ActivitySessionDetailDto =
            sessions.single { it.id == sessionId }

        override suspend fun getActiveSession(): Response<JsonElement> =
            Response.success(JsonNull)
    }

    private fun remoteSession(start: String, end: String?) = ActivitySessionDetailDto(
        id = UUID.randomUUID().toString(),
            teaching_context_id = "11111111-1111-4111-8111-111111111111",
        teacher_id = TEACHER_ID,
        state = "Completed",
        capture_mode = "LIVE",
        started_at = start,
        ended_at = end,
        version = 1,
    )

    private companion object {
        const val TEACHER_ID = "teacher-1"
    }
}
