package co.edu.unicauca.teachlog.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.remote.api.ActivitySessionsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySegmentDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionDetailDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionSummaryDto
import co.edu.unicauca.teachlog.data.remote.dto.StoredActivityEventDto
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActiveSessionRecoveryRepositoryImplTest {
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
    fun remotePausedSessionIsImportedWithoutCreatingPendingEvents() = runBlocking {
        val repository = ActiveSessionRecoveryRepositoryImpl(
            database,
            FakeActivitySessionsApi(ACTIVE_SESSION),
        )

        val canStart = repository.canStartNewSession(TEACHER_ID)
        val stored = database.sessionDao().getActiveSession(TEACHER_ID)

        assertFalse(canStart)
        assertEquals("PAUSED", stored?.session?.state)
        assertEquals(1, stored?.segments?.size)
        assertEquals(1, stored?.pauses?.size)
        assertEquals(null, stored?.pauses?.single()?.endedAtEpochMillis)
        assertTrue(database.pendingEventDao().getPendingBatch(TEACHER_ID, 50).isEmpty())
    }

    @Test
    fun networkFailureAllowsStartWhenThereIsNoLocalSession() = runBlocking {
        val api = FakeActivitySessionsApi(null).apply { failure = IOException("offline") }

        val canStart = ActiveSessionRecoveryRepositoryImpl(database, api)
            .canStartNewSession(TEACHER_ID)

        assertTrue(canStart)
    }

    private class FakeActivitySessionsApi(
        private val active: ActivitySessionDetailDto?,
    ) : ActivitySessionsApi {
        var failure: Throwable? = null

        override suspend fun getSessions(
            startedFrom: String?,
            startedTo: String?,
            limit: Int,
            offset: Int,
        ): List<ActivitySessionSummaryDto> = emptyList()

        override suspend fun getSession(sessionId: String): ActivitySessionDetailDto =
            error("Not used")

        override suspend fun getActiveSession(): ActivitySessionDetailDto? {
            failure?.let { throw it }
            return active
        }
    }

    private companion object {
        const val TEACHER_ID = "11111111-1111-4111-8111-111111111111"
        val ACTIVE_SESSION = ActivitySessionDetailDto(
            id = "22222222-2222-4222-8222-222222222222",
            teacher_id = TEACHER_ID,
            state = "Paused",
            capture_mode = "LIVE",
            started_at = "2026-08-17T13:00:00Z",
            ended_at = null,
            version = 3,
            segments = listOf(
                ActivitySegmentDto(
                    id = "33333333-3333-4333-8333-333333333333",
                    activity_definition_id = "44444444-4444-4444-8444-444444444444",
                    activity_name = "Planeación",
                    started_at = "2026-08-17T13:00:00Z",
                    ended_at = "2026-08-17T14:00:00Z",
                )
            ),
            events = listOf(
                StoredActivityEventDto(
                    id = "55555555-5555-4555-8555-555555555555",
                    device_id = "device-server",
                    sequence_number = 3,
                    event_type = "SessionPaused",
                    occurred_at = "2026-08-17T14:00:00Z",
                    payload = JsonObject(emptyMap()),
                )
            ),
        )
    }
}
