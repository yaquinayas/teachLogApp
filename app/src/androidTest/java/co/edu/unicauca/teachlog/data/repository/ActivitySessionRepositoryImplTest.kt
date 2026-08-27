package co.edu.unicauca.teachlog.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.repository.SessionDiscardResult
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivitySessionRepositoryImplTest {
    private lateinit var database: TeachLogDatabase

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
    fun startLiveSessionPersistsSessionSegmentAndOrderedEvents() = runBlocking {
        val repository = ActivitySessionRepositoryImpl(database)
        val activity = ActivityReference(UUID.randomUUID(), "Planeación")
        val startedAt = Instant.parse("2026-08-17T13:00:00Z")

        val contextId = UUID.fromString("11111111-1111-4111-8111-111111111111")
        val session = repository.startLiveSession("teacher-1", contextId, activity, startedAt)

        val stored = database.sessionDao().getSession(session.id.toString())
        val events = database.pendingEventDao().getPendingBatch("teacher-1", 50)
        val deviceState = database.deviceStateDao().get()

        assertNotNull(stored)
        assertEquals(1, stored?.segments?.size)
        assertEquals(activity.id.toString(), stored?.segments?.single()?.activityDefinitionId)
        assertEquals(contextId.toString(), stored?.session?.teachingContextId)
        assertEquals(contextId, session.teachingContextId)
        assertEquals(listOf("SessionStarted", "ActivityStarted"), events.map { it.eventType })
        assertTrue(events.first().payloadJson.contains("\"teaching_context_id\":\"$contextId\""))
        assertEquals(listOf(1L, 2L), events.map { it.sequenceNumber })
        assertEquals(3L, deviceState?.nextSequenceNumber)
    }

    @Test
    fun pauseResumeAndCompletePersistClosedIntervalsAndOrderedEvents() = runBlocking {
        val repository = ActivitySessionRepositoryImpl(database)
        val activity = ActivityReference(UUID.randomUUID(), "Planeación")
        val session = repository.startLiveSession(
            "teacher-1",
            java.util.UUID.fromString("11111111-1111-4111-8111-111111111111"),
            activity,
            Instant.parse("2026-08-17T13:00:00Z"),
        )

        repository.pauseSession(
            "teacher-1",
            session.id,
            Instant.parse("2026-08-17T14:00:00Z"),
        )
        repository.resumeSession(
            "teacher-1",
            session.id,
            activity = null,
            occurredAt = Instant.parse("2026-08-17T14:15:00Z"),
        )
        val completed = repository.completeSession(
            "teacher-1",
            session.id,
            Instant.parse("2026-08-17T15:00:00Z"),
        )

        val events = database.pendingEventDao().getPendingBatch("teacher-1", 50)
        assertEquals("COMPLETED", completed.state.name)
        assertEquals(2, completed.segments.size)
        assertEquals(1, completed.pauses.size)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), events.map { it.sequenceNumber })
        assertEquals(
            listOf(
                "SessionStarted",
                "ActivityStarted",
                "SessionPaused",
                "SessionResumed",
                "SessionCompleted",
            ),
            events.map { it.eventType },
        )
        assertNotNull(completed.segments.first().endedAt)
        assertNotNull(completed.segments.last().endedAt)
        assertNotNull(completed.pauses.single().endedAt)
        assertNotNull(completed.endedAt)
    }

    @Test
    fun invalidPauseDoesNotAppendAnEventOrConsumeSequence() = runBlocking {
        val repository = ActivitySessionRepositoryImpl(database)
        val session = repository.startLiveSession(
            "teacher-1",
            java.util.UUID.fromString("11111111-1111-4111-8111-111111111111"),
            ActivityReference(UUID.randomUUID(), "Planeación"),
            Instant.parse("2026-08-17T13:00:00Z"),
        )

        runCatching {
            repository.pauseSession(
                "another-teacher",
                session.id,
                Instant.parse("2026-08-17T14:00:00Z"),
            )
        }

        val events = database.pendingEventDao().getPendingBatch("teacher-1", 50)
        assertEquals(2, events.size)
        assertEquals(3L, database.deviceStateDao().get()?.nextSequenceNumber)
    }

    @Test
    fun cancelPausedSessionClosesPauseAndPersistsCancellation() = runBlocking {
        val repository = ActivitySessionRepositoryImpl(database)
        val session = repository.startLiveSession(
            "teacher-1",
            java.util.UUID.fromString("11111111-1111-4111-8111-111111111111"),
            ActivityReference(UUID.randomUUID(), "Planeación"),
            Instant.parse("2026-08-17T13:00:00Z"),
        )
        repository.pauseSession(
            "teacher-1",
            session.id,
            Instant.parse("2026-08-17T14:00:00Z"),
        )

        val cancelled = repository.cancelSession(
            "teacher-1",
            session.id,
            Instant.parse("2026-08-17T14:15:00Z"),
            reason = "Registro incorrecto",
        )

        val events = database.pendingEventDao().getPendingBatch("teacher-1", 50)
        assertEquals("CANCELLED", cancelled.state.name)
        assertNotNull(cancelled.pauses.single().endedAt)
        assertEquals("SessionCancelled", events.last().eventType)
        assertEquals(4L, events.last().sequenceNumber)
    }

    @Test
    fun discardNeverSyncedSessionDeletesLocalGraphAndOutbox() = runBlocking {
        val repository = ActivitySessionRepositoryImpl(database)
        val session = repository.startLiveSession(
            "teacher-1",
            java.util.UUID.fromString("11111111-1111-4111-8111-111111111111"),
            ActivityReference(UUID.randomUUID(), "Planeación"),
            Instant.parse("2026-08-17T13:00:00Z"),
        )

        val result = repository.discardActiveSession(
            "teacher-1",
            session.id,
            Instant.parse("2026-08-17T14:00:00Z"),
        )

        assertEquals(SessionDiscardResult.DELETED_LOCAL, result)
        assertNull(database.sessionDao().getSession(session.id.toString()))
        assertTrue(database.pendingEventDao().getSyncStates(session.id.toString()).isEmpty())
    }

    @Test
    fun discardSyncedSessionCreatesCancellationEvent() = runBlocking {
        val repository = ActivitySessionRepositoryImpl(database)
        val session = repository.startLiveSession(
            "teacher-1",
            java.util.UUID.fromString("11111111-1111-4111-8111-111111111111"),
            ActivityReference(UUID.randomUUID(), "Planeación"),
            Instant.parse("2026-08-17T13:00:00Z"),
        )
        val initialEvents = database.pendingEventDao().getPendingBatch("teacher-1", 50)
        database.pendingEventDao().markSynced(initialEvents.map { it.id })

        val result = repository.discardActiveSession(
            "teacher-1",
            session.id,
            Instant.parse("2026-08-17T14:00:00Z"),
        )
        val pending = database.pendingEventDao().getPendingBatch("teacher-1", 50)

        assertEquals(SessionDiscardResult.CANCELLATION_PENDING, result)
        assertEquals("CANCELLED", database.sessionDao().getSession(session.id.toString())?.session?.state)
        assertEquals(listOf("SessionCancelled"), pending.map { it.eventType })
    }

    @Test
    fun completedSessionWithActiveGapIsExposedAsPendingClassification() = runBlocking {
        val repository = ActivitySessionRepositoryImpl(database)
        val session = repository.startLiveSession(
            "teacher-1",
            java.util.UUID.fromString("11111111-1111-4111-8111-111111111111"),
            ActivityReference(UUID.randomUUID(), "Planeación"),
            Instant.parse("2026-08-17T13:00:00Z"),
        )
        repository.completeSession(
            "teacher-1",
            session.id,
            Instant.parse("2026-08-17T14:00:00Z"),
        )
        database.sessionDao().deleteSegments(session.id.toString())

        val pending = repository.observePendingClassificationSessions("teacher-1").first()

        assertEquals(listOf(session.id), pending.map { it.id })
    }

    @Test
    fun secondActiveSessionForSameTeacherIsRejectedWithoutNewEvents() = runBlocking {
        val repository = ActivitySessionRepositoryImpl(database)
        repository.startLiveSession(
            "teacher-1",
            java.util.UUID.fromString("11111111-1111-4111-8111-111111111111"),
            ActivityReference(UUID.randomUUID(), "Planeación"),
            Instant.parse("2026-08-17T13:00:00Z"),
        )

        val result = runCatching {
            repository.startLiveSession(
                "teacher-1",
                java.util.UUID.fromString("11111111-1111-4111-8111-111111111111"),
                ActivityReference(UUID.randomUUID(), "Evaluación"),
                Instant.parse("2026-08-17T14:00:00Z"),
            )
        }

        assertEquals(true, result.isFailure)
        assertEquals(2, database.pendingEventDao().getPendingBatch("teacher-1", 50).size)
        assertEquals(3L, database.deviceStateDao().get()?.nextSequenceNumber)
    }
}
