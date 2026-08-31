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
import co.edu.unicauca.teachlog.data.remote.dto.AcademicGroupDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySessionPeriodDto
import co.edu.unicauca.teachlog.data.remote.dto.CourseDto
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.encodeToJsonElement
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.HttpException
import retrofit2.Response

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
        assertEquals("Programación I", stored?.session?.courseName)
        assertEquals("Grupo A", stored?.session?.groupName)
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

    @Test
    fun successfulNullResponseAllowsStartWhenThereIsNoRemoteActiveSession() = runBlocking {
        val canStart = ActiveSessionRecoveryRepositoryImpl(
            database,
            FakeActivitySessionsApi(active = null),
        ).canStartNewSession(TEACHER_ID)

        assertTrue(canStart)
    }

    @Test
    fun notFoundResponseAllowsStartWhenThereIsNoRemoteActiveSession() = runBlocking {
        val api = FakeActivitySessionsApi(null).apply { failure = httpError(404) }

        val canStart = ActiveSessionRecoveryRepositoryImpl(database, api)
            .canStartNewSession(TEACHER_ID)

        assertTrue(canStart)
    }

    @Test
    fun serverErrorIsNotTreatedAsAbsenceOfActiveSession() = runBlocking {
        val api = FakeActivitySessionsApi(null).apply { failure = httpError(500) }

        val result = runCatching {
            ActiveSessionRecoveryRepositoryImpl(database, api)
                .canStartNewSession(TEACHER_ID)
        }

        assertTrue(result.exceptionOrNull() is HttpException)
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

        override suspend fun getActiveSession(): Response<JsonElement> {
            failure?.let { throw it }
            return Response.success(active?.let(Json::encodeToJsonElement) ?: JsonNull)
        }
    }

    private companion object {
        const val TEACHER_ID = "11111111-1111-4111-8111-111111111111"
        val ACTIVE_SESSION = ActivitySessionDetailDto(
            id = "22222222-2222-4222-8222-222222222222",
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

        fun httpError(code: Int) = HttpException(
            Response.error<Any>(
                code,
                "{}".toResponseBody("application/json".toMediaType()),
            )
        )
    }
}
