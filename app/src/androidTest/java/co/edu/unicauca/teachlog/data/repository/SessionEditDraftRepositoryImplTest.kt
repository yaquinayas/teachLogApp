package co.edu.unicauca.teachlog.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.SessionEntity
import co.edu.unicauca.teachlog.data.remote.api.ActivitySessionsApi
import co.edu.unicauca.teachlog.data.remote.api.TrackingEventsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionDetailDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionSummaryDto
import co.edu.unicauca.teachlog.data.remote.dto.EventBatchRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.EventBatchResponseDto
import co.edu.unicauca.teachlog.data.remote.dto.RejectedEventDto
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import co.edu.unicauca.teachlog.domain.repository.InvalidSessionEditDraftException
import co.edu.unicauca.teachlog.domain.repository.SessionTimeOverlapException
import java.time.Clock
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
class SessionEditDraftRepositoryImplTest {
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
    fun splitDraftCreatesOneAtomicOrderedBatch() = runBlocking {
        val session = completedSession()
        markLifecycleEventsSynced()
        val repository = SessionEditDraftRepositoryImpl(database, clock)
        val original = SessionEditDraft.from(session)
        val split = original.splitPeriod(
            original.periods.single().id,
            Instant.parse("2026-08-17T14:00:00Z"),
            UUID.randomUUID(),
        )

        repository.saveDraft(TEACHER_ID, split)
        val prepared = repository.prepareSubmission(TEACHER_ID, session.id)
        val events = database.pendingEventDao().getPendingBatchById(
            TEACHER_ID,
            requireNotNull(prepared).batchId.toString(),
        )

        assertEquals(2, prepared.eventCount)
        assertEquals(listOf("ActivityEdited", "ActivityEdited"), events.map { it.eventType })
        assertEquals(listOf(4L, 5L), events.map { it.sequenceNumber })
        assertTrue(events.all { it.batchId == prepared.batchId.toString() })
    }

    @Test
    fun incompleteDraftDoesNotCreateBatchOrConsumeSequence() = runBlocking {
        val session = completedSession()
        markLifecycleEventsSynced()
        val repository = SessionEditDraftRepositoryImpl(database, clock)
        val incomplete = SessionEditDraft.from(session).copy(
            periods = listOf(
                DraftActivityPeriod(
                    id = UUID.randomUUID(),
                    activity = null,
                    startedAt = session.startedAt,
                    endedAt = requireNotNull(session.endedAt),
                )
            )
        )
        repository.saveDraft(TEACHER_ID, incomplete)

        val result = runCatching { repository.prepareSubmission(TEACHER_ID, session.id) }

        assertTrue(result.exceptionOrNull() is InvalidSessionEditDraftException)
        assertEquals(4L, database.deviceStateDao().get()?.nextSequenceNumber)
        assertNotNull(repository.getDraft(TEACHER_ID, session.id))
    }

    @Test
    fun discardDeletesDraftAndPreservesCompletedSession() = runBlocking {
        val session = completedSession()
        markLifecycleEventsSynced()
        val repository = SessionEditDraftRepositoryImpl(database, clock)
        repository.saveDraft(TEACHER_ID, SessionEditDraft.from(session))

        repository.discardDraft(TEACHER_ID, session.id)

        assertNull(repository.getDraft(TEACHER_ID, session.id))
        assertNotNull(database.sessionDao().getSession(session.id.toString()))
        assertTrue(database.pendingEventDao().getPendingBatch(TEACHER_ID, 50).isEmpty())
    }

    @Test
    fun completeAcceptanceAppliesDraftAndDeletesIt() = runBlocking {
        val session = completedSession()
        markLifecycleEventsSynced()
        val repository = SessionEditDraftRepositoryImpl(database, clock)
        val newActivity = ActivityReference(UUID.randomUUID(), "Evaluación")
        val edited = SessionEditDraft.from(session).copy(
            periods = SessionEditDraft.from(session).periods.map { it.copy(activity = newActivity) }
        )
        repository.saveDraft(TEACHER_ID, edited)
        repository.prepareSubmission(TEACHER_ID, session.id)
        val api = RespondingApi(reject = false)

        val result = EventSyncRepositoryImpl(database, api).syncNextBatch(TEACHER_ID)
        val stored = database.sessionDao().getSession(session.id.toString())

        assertEquals(1, result.syncedCount)
        assertEquals(newActivity.id.toString(), stored?.segments?.single()?.activityDefinitionId)
        assertEquals(1L, stored?.session?.version)
        assertNull(repository.getDraft(TEACHER_ID, session.id))
    }

    @Test
    fun completeRejectionPreservesDraftAndConfirmedSession() = runBlocking {
        val session = completedSession()
        markLifecycleEventsSynced()
        val repository = SessionEditDraftRepositoryImpl(database, clock)
        val originalActivityId = session.segments.single().activity.id
        val edited = SessionEditDraft.from(session).copy(
            periods = SessionEditDraft.from(session).periods.map {
                it.copy(activity = ActivityReference(UUID.randomUUID(), "Evaluación"))
            }
        )
        repository.saveDraft(TEACHER_ID, edited)
        repository.prepareSubmission(TEACHER_ID, session.id)

        val result = EventSyncRepositoryImpl(database, RespondingApi(reject = true))
            .syncNextBatch(TEACHER_ID)
        val stored = database.sessionDao().getSession(session.id.toString())

        assertEquals(1, result.errorCount)
        assertEquals(originalActivityId.toString(), stored?.segments?.single()?.activityDefinitionId)
        assertNotNull(repository.getDraft(TEACHER_ID, session.id))
    }

    @Test
    fun localOverlapPreservesEditDraftWithoutCreatingBatch() = runBlocking {
        val session = completedSession()
        markLifecycleEventsSynced()
        val repository = SessionEditDraftRepositoryImpl(database, clock)
        val original = SessionEditDraft.from(session)
        val edited = original.updateSessionRange(
            Instant.parse("2026-08-17T12:00:00Z"),
            original.endedAt,
        ).updatePeriod(
            original.periods.single().id,
            Instant.parse("2026-08-17T12:00:00Z"),
            original.periods.single().endedAt,
        )
        database.sessionDao().upsertSession(
            SessionEntity(
                id = UUID.randomUUID().toString(),
                teacherId = TEACHER_ID,
                captureMode = "LIVE",
                state = "COMPLETED",
                startedAtEpochMillis = Instant.parse("2026-08-17T11:30:00Z").toEpochMilli(),
                endedAtEpochMillis = Instant.parse("2026-08-17T12:30:00Z").toEpochMilli(),
                version = 1,
            )
        )
        repository.saveDraft(TEACHER_ID, edited)

        val result = runCatching { repository.prepareSubmission(TEACHER_ID, session.id) }

        assertTrue(result.exceptionOrNull() is SessionTimeOverlapException)
        assertTrue(database.pendingEventDao().getPendingBatch(TEACHER_ID, 50).isEmpty())
        assertNotNull(repository.getDraft(TEACHER_ID, session.id))
    }

    @Test
    fun remoteOverlapPreservesEditDraftWithoutCreatingBatch() = runBlocking {
        val session = completedSession()
        markLifecycleEventsSynced()
        val conflict = ActivitySessionSummaryDto(
            id = UUID.randomUUID().toString(),
            teaching_context_id = "11111111-1111-4111-8111-111111111111",
            state = "Completed",
            capture_mode = "LIVE",
            started_at = "2026-08-17T14:00:00Z",
            ended_at = "2026-08-17T16:00:00Z",
            total_duration_seconds = 7200,
            segment_count = 1,
        )
        val repository = SessionEditDraftRepositoryImpl(
            database = database,
            clock = clock,
            activitySessionsApi = FakeSessionsApi(listOf(conflict)),
        )
        val draft = SessionEditDraft.from(session)
        repository.saveDraft(TEACHER_ID, draft)

        val result = runCatching { repository.prepareSubmission(TEACHER_ID, session.id) }

        assertTrue(result.exceptionOrNull() is SessionTimeOverlapException)
        assertTrue(database.pendingEventDao().getPendingBatch(TEACHER_ID, 50).isEmpty())
        assertNotNull(repository.getDraft(TEACHER_ID, session.id))
    }

    private suspend fun completedSession() = ActivitySessionRepositoryImpl(database).let { repository ->
        val session = repository.startLiveSession(
            TEACHER_ID,
            java.util.UUID.fromString("11111111-1111-4111-8111-111111111111"),
            ActivityReference(UUID.randomUUID(), "Planeación"),
            Instant.parse("2026-08-17T13:00:00Z"),
        )
        repository.completeSession(
            TEACHER_ID,
            session.id,
            Instant.parse("2026-08-17T15:00:00Z"),
        )
    }

    private suspend fun markLifecycleEventsSynced() {
        val events = database.pendingEventDao().getPendingBatch(TEACHER_ID, 50)
        database.pendingEventDao().markSynced(events.map { it.id })
    }

    private class RespondingApi(
        private val reject: Boolean,
    ) : TrackingEventsApi {
        override suspend fun sendBatch(request: EventBatchRequestDto): EventBatchResponseDto {
            val ids = request.events.map { it.getValue("event_id").jsonPrimitive.content }
            return if (reject) {
                EventBatchResponseDto(
                    rejected = listOf(RejectedEventDto(ids.first(), "invalid edit"))
                )
            } else {
                EventBatchResponseDto(accepted = ids)
            }
        }
    }

    private class FakeSessionsApi(
        private val sessions: List<ActivitySessionSummaryDto>,
    ) : ActivitySessionsApi {
        override suspend fun getSessions(
            startedFrom: String?,
            startedTo: String?,
            limit: Int,
            offset: Int,
        ): List<ActivitySessionSummaryDto> = sessions.drop(offset).take(limit)

        override suspend fun getSession(sessionId: String): ActivitySessionDetailDto =
            error("Not used")

        override suspend fun getActiveSession(): Response<JsonElement> =
            Response.success(JsonNull)
    }

    private companion object {
        const val TEACHER_ID = "teacher-1"
    }
}
