package co.edu.unicauca.teachlog.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.HealthOutboxEntity
import co.edu.unicauca.teachlog.data.remote.api.HealthDataApi
import co.edu.unicauca.teachlog.data.remote.dto.HealthBatchRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.HealthBatchResponseDto
import co.edu.unicauca.teachlog.data.remote.dto.HealthOperationDto
import co.edu.unicauca.teachlog.data.remote.dto.HealthOperationResultDto
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import retrofit2.Response

@RunWith(AndroidJUnit4::class)
class HealthBatchSyncRepositoryImplTest {
    private lateinit var database: TeachLogDatabase
    private val json = Json { encodeDefaults = true; explicitNulls = true }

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
    fun forbiddenResponseKeepsPendingOperations() = runBlocking {
        enqueue(1)
        val repository = repository { error(403) }

        val result = repository.syncNextBatch(TEACHER_ID)

        assertTrue(result.authorizationDenied)
        assertEquals(1, database.healthSyncDao().getPending(TEACHER_ID, 10).size)
    }

    @Test
    fun serverErrorIsRecoverableAndKeepsPendingOperations() = runBlocking {
        enqueue(1)
        val repository = repository { error(500) }

        val thrown = runCatching { repository.syncNextBatch(TEACHER_ID) }.exceptionOrNull()

        assertTrue(thrown is IOException)
        assertEquals(1, database.healthSyncDao().getPending(TEACHER_ID, 10).size)
    }

    @Test
    fun networkFailureIsRecoverableAndKeepsPendingOperations() = runBlocking {
        enqueue(1)
        val repository = repository { throw IOException("offline") }

        val thrown = runCatching { repository.syncNextBatch(TEACHER_ID) }.exceptionOrNull()

        assertTrue(thrown is IOException)
        assertEquals(1, database.healthSyncDao().getPending(TEACHER_ID, 10).size)
    }

    @Test
    fun unauthorizedAfterRefreshIsRecoverableAndKeepsPendingOperations() = runBlocking {
        enqueue(1)
        val repository = repository { error(401) }

        val thrown = runCatching { repository.syncNextBatch(TEACHER_ID) }.exceptionOrNull()

        assertTrue(thrown is IOException)
        assertEquals("AUTHENTICATION_REQUIRED", thrown?.message)
        assertEquals(1, database.healthSyncDao().getPending(TEACHER_ID, 10).size)
    }

    @Test
    fun incoherentSuccessKeepsPendingOperations() = runBlocking {
        enqueue(1)
        val repository = repository {
            Response.success(
                HealthBatchResponseDto(
                    listOf(HealthOperationResultDto(0, "STEPS", "other-record", "ACCEPTED"))
                )
            )
        }

        val thrown = runCatching { repository.syncNextBatch(TEACHER_ID) }.exceptionOrNull()

        assertTrue(thrown is IOException)
        assertEquals(1, database.healthSyncDao().getPending(TEACHER_ID, 10).size)
    }

    @Test
    fun payloadTooLargeResponseSplitsAndConfirmsValidSublots() = runBlocking {
        enqueue(3)
        var calls = 0
        val repository = repository { request ->
            calls++
            if (request.operations.size > 1) error(413) else accepted(request)
        }

        val result = repository.syncNextBatch(TEACHER_ID)

        assertEquals(3, result.confirmed)
        assertEquals(5, calls)
        assertEquals(0, database.healthSyncDao().getPending(TEACHER_ID, 10).size)
    }

    @Test
    fun oversizedIndividualOperationIsBlockedWithoutHttpRequest() = runBlocking {
        val oversized = HealthOperationDto(
            operation = "UPSERT",
            dataType = "STEPS",
            record = buildJsonObject {
                put("health_connect_record_id", "record-1")
                put("test_payload", "x".repeat(10 * 1024 * 1024))
            },
        )
        database.healthSyncDao().upsertOperations(listOf(entity(1, oversized)))
        var calls = 0
        val repository = repository {
            calls++
            accepted(it)
        }

        val result = repository.syncNextBatch(TEACHER_ID)

        assertEquals(1, result.blocked)
        assertEquals(0, calls)
        assertEquals(0, database.healthSyncDao().getPending(TEACHER_ID, 10).size)
        assertEquals(1, database.healthSyncDao().observeBlockedCount(TEACHER_ID).first())
    }

    private suspend fun enqueue(count: Int) {
        database.healthSyncDao().upsertOperations(
            (1..count).map { index ->
                entity(index, operation(index))
            }
        )
    }

    private fun entity(index: Int, operation: HealthOperationDto) = HealthOutboxEntity(
        id = "operation-$index",
        teacherId = TEACHER_ID,
        dataType = "STEPS",
        operation = "UPSERT",
        healthConnectRecordId = "record-$index",
        payloadJson = json.encodeToString(operation),
        pendingChangesToken = "token",
        syncState = "PENDING",
        attemptCount = 0,
        createdAtEpochMillis = index.toLong(),
        lastAttemptAtEpochMillis = null,
        lastError = null,
    )

    private fun operation(index: Int) = HealthOperationDto(
        operation = "UPSERT",
        dataType = "STEPS",
        record = buildJsonObject { put("health_connect_record_id", "record-$index") },
    )

    private fun accepted(request: HealthBatchRequestDto): Response<HealthBatchResponseDto> =
        Response.success(
            HealthBatchResponseDto(
                request.operations.mapIndexed { index, operation ->
                    HealthOperationResultDto(
                        operationIndex = index,
                        dataType = operation.dataType,
                        healthConnectRecordId = operation.record
                            ?.get("health_connect_record_id").toString().trim('"'),
                        status = "ACCEPTED",
                    )
                }
            )
        )

    private fun error(code: Int): Response<HealthBatchResponseDto> = Response.error(
        code,
        "{}".toResponseBody("application/json".toMediaType()),
    )

    private fun repository(
        handler: suspend (HealthBatchRequestDto) -> Response<HealthBatchResponseDto>,
    ) = HealthBatchSyncRepositoryImpl(database, FakeHealthDataApi(handler))

    private class FakeHealthDataApi(
        private val handler: suspend (HealthBatchRequestDto) -> Response<HealthBatchResponseDto>,
    ) : HealthDataApi {
        override suspend fun sendBatch(request: HealthBatchRequestDto) = handler(request)
    }

    private companion object {
        const val TEACHER_ID = "teacher-1"
    }
}
