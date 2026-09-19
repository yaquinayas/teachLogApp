package co.edu.unicauca.teachlog.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.remote.api.ActivitySessionsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySegmentDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionDetailDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionSummaryDto
import co.edu.unicauca.teachlog.data.remote.dto.AcademicGroupDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionPeriodDto
import co.edu.unicauca.teachlog.data.remote.dto.CourseDto
import co.edu.unicauca.teachlog.data.remote.dto.StoredActivityEventDto
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.classification
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import co.edu.unicauca.teachlog.domain.model.SessionSyncState

@RunWith(AndroidJUnit4::class)
class SessionHistoryRepositoryImplTest {
    private lateinit var database: TeachLogDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TeachLogDatabase::class.java,
        ).build()
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun remoteSessionIsImportedOnceWithItsDetail() = runBlocking {
        val remote = detail(UUID.randomUUID().toString(), version = 4)
        val api = FakeApi(listOf(remote))
        val repository = SessionHistoryRepositoryImpl(database, api)

        val page = repository.loadPage(TEACHER_ID, 0)

        assertEquals(1, page.sessions.size)
        assertEquals(remote.id, page.sessions.single().id.toString())
        assertEquals(4L, page.sessions.single().version)
        assertEquals("Programación I", page.sessions.single().teachingContext?.course?.name)
        assertEquals("Grupo A", page.sessions.single().teachingContext?.group?.name)
        assertEquals("Primer periodo 2026", page.sessions.single().teachingContext?.period?.label)
        assertEquals(1, api.detailRequests)
        assertEquals(1, database.sessionDao().countByTeacher(TEACHER_ID))
    }

    @Test
    fun pendingLocalSessionIsNotOverwrittenByRemoteDetail() = runBlocking {
        val local = ActivitySessionRepositoryImpl(database).startLiveSession(
            TEACHER_ID,
            java.util.UUID.fromString("11111111-1111-4111-8111-111111111111"),
            ActivityReference(UUID.randomUUID(), "Local"),
            Instant.parse("2026-08-17T13:00:00Z"),
        )
        val remote = detail(local.id.toString(), version = 8)
        val api = FakeApi(listOf(remote))

        val page = SessionHistoryRepositoryImpl(database, api).loadPage(TEACHER_ID, 0)

        assertEquals("Local", page.sessions.single().segments.single().activity.name)
        assertEquals(null, page.sessions.single().version)
        assertEquals(0, api.detailRequests)
    }

    @Test
    fun completedLocalSessionAppearsBeforeBackendSynchronization() = runBlocking {
        val sessionRepository = ActivitySessionRepositoryImpl(database)
        val session = sessionRepository.startLiveSession(
            TEACHER_ID,
            java.util.UUID.fromString("11111111-1111-4111-8111-111111111111"),
            ActivityReference(UUID.randomUUID(), "Local"),
            Instant.parse("2026-08-17T13:00:00Z"),
        )
        sessionRepository.completeSession(
            TEACHER_ID,
            session.id,
            Instant.parse("2026-08-17T14:00:00Z"),
        )
        val repository = SessionHistoryRepositoryImpl(database, FakeApi(emptyList()))

        val local = repository.observeLocalHistory(TEACHER_ID).first()

        assertEquals(listOf(session.id), local.sessions.map { it.id })
        assertEquals(SessionSyncState.PENDING, local.syncStates[session.id])
    }

    @Test
    fun localHistoryReflectsOutboxSynchronizationChanges() = runBlocking {
        val sessionRepository = ActivitySessionRepositoryImpl(database)
        val session = sessionRepository.startLiveSession(
            TEACHER_ID,
            java.util.UUID.fromString("11111111-1111-4111-8111-111111111111"),
            ActivityReference(UUID.randomUUID(), "Local"),
            Instant.parse("2026-08-17T13:00:00Z"),
        )
        sessionRepository.completeSession(
            TEACHER_ID,
            session.id,
            Instant.parse("2026-08-17T14:00:00Z"),
        )
        val repository = SessionHistoryRepositoryImpl(database, FakeApi(emptyList()))
        val eventIds = database.pendingEventDao().getPendingBatch(TEACHER_ID, 50).map { it.id }

        database.pendingEventDao().markSynced(eventIds)
        val synchronized = repository.observeLocalHistory(TEACHER_ID)
            .first { it.syncStates[session.id] == SessionSyncState.SYNCED }

        assertEquals(SessionSyncState.SYNCED, synchronized.syncStates[session.id])
    }

    @Test
    fun completedSessionClosesItsOpenPauseDuringImport() = runBlocking {
        val sessionId = UUID.randomUUID().toString()
        val remote = detail(sessionId, version = 5).copy(
            segments = listOf(
                ActivitySegmentDto(
                    id = UUID.randomUUID().toString(),
                    activity_definition_id = UUID.randomUUID().toString(),
                    activity_name = "Remota",
                    started_at = "2026-08-17T13:00:00Z",
                    ended_at = "2026-08-17T13:45:00Z",
                )
            ),
            events = listOf(
                storedEvent("SessionPaused", "2026-08-17T13:45:00Z", 1),
                storedEvent("SessionCompleted", "2026-08-17T14:00:00Z", 2),
            ),
        )

        val session = SessionHistoryRepositoryImpl(database, FakeApi(listOf(remote)))
            .loadPage(TEACHER_ID, 0)
            .sessions
            .single()

        assertEquals(Instant.parse("2026-08-17T14:00:00Z"), session.pauses.single().endedAt)
        assertEquals(true, session.classification().unclassifiedIntervals.isEmpty())
    }

    private class FakeApi(
        private val details: List<ActivitySessionDetailDto>,
    ) : ActivitySessionsApi {
        var detailRequests = 0

        override suspend fun getSessions(
            startedFrom: String?,
            startedTo: String?,
            limit: Int,
            offset: Int,
        ): List<ActivitySessionSummaryDto> = details.drop(offset).take(limit).map { detail ->
            ActivitySessionSummaryDto(
                id = detail.id,
            teaching_context_id = "11111111-1111-4111-8111-111111111111",
                state = detail.state,
                capture_mode = detail.capture_mode,
                started_at = detail.started_at,
                ended_at = detail.ended_at,
                total_duration_seconds = 3600,
                segment_count = detail.segments.size,
            )
        }

        override suspend fun getSession(sessionId: String): ActivitySessionDetailDto {
            detailRequests += 1
            return details.single { it.id == sessionId }
        }

        override suspend fun getActiveSession(): Response<JsonElement> =
            Response.success(JsonNull)
    }

    private companion object {
        const val TEACHER_ID = "11111111-1111-4111-8111-111111111111"

        fun storedEvent(type: String, occurredAt: String, sequence: Long) =
            StoredActivityEventDto(
                id = UUID.randomUUID().toString(),
                device_id = UUID.randomUUID().toString(),
                sequence_number = sequence,
                event_type = type,
                occurred_at = occurredAt,
                payload = JsonObject(emptyMap()),
            )

        fun detail(id: String, version: Long) = ActivitySessionDetailDto(
            id = id,
            teaching_context_id = "11111111-1111-4111-8111-111111111111",
            period = ActivitySessionPeriodDto(
                id = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa",
                code = "2026A",
                label = "Primer periodo 2026",
                start_date = "2026-01-01",
                end_date = "2026-12-31",
            ),
            course = CourseDto(
                id = "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb",
                code = "PROG_I",
                name = "Programación I",
            ),
            group = AcademicGroupDto(
                id = "cccccccc-cccc-4ccc-8ccc-cccccccccccc",
                code = "A",
                name = "Grupo A",
            ),
            teacher_id = TEACHER_ID,
            state = "Completed",
            capture_mode = "LIVE",
            started_at = "2026-08-17T13:00:00Z",
            ended_at = "2026-08-17T14:00:00Z",
            version = version,
            segments = listOf(
                ActivitySegmentDto(
                    id = UUID.randomUUID().toString(),
                    activity_definition_id = UUID.randomUUID().toString(),
                    activity_name = "Remota",
                    started_at = "2026-08-17T13:00:00Z",
                    ended_at = "2026-08-17T14:00:00Z",
                )
            ),
        )
    }
}
