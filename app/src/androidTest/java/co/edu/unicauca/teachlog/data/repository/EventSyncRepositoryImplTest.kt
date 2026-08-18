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
import java.io.IOException
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response

@RunWith(AndroidJUnit4::class)
class EventSyncRepositoryImplTest {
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
    fun acceptedAndRejectedEventsReceiveTheirFinalStates() = runBlocking {
        createTwoPendingEvents()
        val pending = database.pendingEventDao().getPendingBatch(TEACHER_ID, 50)
        val api = FakeTrackingEventsApi {
            EventBatchResponseDto(
                accepted = listOf(pending[0].id),
                rejected = listOf(RejectedEventDto(pending[1].id, "invalid transition")),
            )
        }

        val result = EventSyncRepositoryImpl(database, api).syncNextBatch(TEACHER_ID)
        val stored = database.pendingEventDao().getByIds(pending.map { it.id }).associateBy { it.id }

        assertEquals(2, result.sentCount)
        assertEquals(1, result.syncedCount)
        assertEquals(1, result.errorCount)
        assertEquals("SYNCED", stored.getValue(pending[0].id).syncState)
        assertEquals("ERROR", stored.getValue(pending[1].id).syncState)
        assertEquals("invalid transition", stored.getValue(pending[1].id).lastError)
    }

    @Test
    fun transportFailureLeavesEveryEventPending() = runBlocking {
        createTwoPendingEvents()
        val api = FakeTrackingEventsApi { throw IOException("offline") }

        runCatching { EventSyncRepositoryImpl(database, api).syncNextBatch(TEACHER_ID) }

        val pending = database.pendingEventDao().getPendingBatch(TEACHER_ID, 50)
        assertEquals(2, pending.size)
        assertEquals(listOf("PENDING", "PENDING"), pending.map { it.syncState })
    }

    @Test
    fun forbiddenResponseMarksSentBatchAsError() = runBlocking {
        createTwoPendingEvents()
        val eventIds = database.pendingEventDao().getPendingBatch(TEACHER_ID, 50).map { it.id }
        val api = FakeTrackingEventsApi {
            throw HttpException(
                Response.error<Any>(
                    403,
                    "{}".toResponseBody("application/json".toMediaType()),
                )
            )
        }

        val result = EventSyncRepositoryImpl(database, api).syncNextBatch(TEACHER_ID)
        val original = database.pendingEventDao().getByIds(eventIds)

        assertEquals(2, result.errorCount)
        assertEquals(0, database.pendingEventDao().getPendingBatch(TEACHER_ID, 50).size)
        assertEquals(listOf("ERROR", "ERROR"), original.map { it.syncState })
    }

    private suspend fun createTwoPendingEvents() {
        ActivitySessionRepositoryImpl(database).startLiveSession(
            teacherId = TEACHER_ID,
            activity = ActivityReference(UUID.randomUUID(), "Planeación"),
            startedAt = Instant.parse("2026-08-17T13:00:00Z"),
        )
    }

    private class FakeTrackingEventsApi(
        private val response: suspend (EventBatchRequestDto) -> EventBatchResponseDto,
    ) : TrackingEventsApi {
        override suspend fun sendBatch(request: EventBatchRequestDto): EventBatchResponseDto =
            response(request)
    }

    private companion object {
        const val TEACHER_ID = "teacher-1"
    }
}
