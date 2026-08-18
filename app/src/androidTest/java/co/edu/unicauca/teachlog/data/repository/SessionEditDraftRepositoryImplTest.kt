package co.edu.unicauca.teachlog.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.remote.api.TrackingEventsApi
import co.edu.unicauca.teachlog.data.remote.dto.EventBatchRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.EventBatchResponseDto
import co.edu.unicauca.teachlog.data.remote.dto.RejectedEventDto
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import co.edu.unicauca.teachlog.domain.repository.InvalidSessionEditDraftException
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

    private suspend fun completedSession() = ActivitySessionRepositoryImpl(database).let { repository ->
        val session = repository.startLiveSession(
            TEACHER_ID,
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

    private companion object {
        const val TEACHER_ID = "teacher-1"
    }
}
