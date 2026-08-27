package co.edu.unicauca.teachlog.data.repository

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.time.TimeRangeFilter
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.HealthOutboxEntity
import co.edu.unicauca.teachlog.data.local.entity.HealthSyncStateEntity
import co.edu.unicauca.teachlog.data.mapper.HealthConnectRecordMapper
import co.edu.unicauca.teachlog.data.remote.dto.HealthOperationDto
import co.edu.unicauca.teachlog.domain.repository.HealthDataRepository
import co.edu.unicauca.teachlog.domain.repository.HealthInitialReadResult
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class HealthDataRepositoryImpl(
    private val database: TeachLogDatabase,
    private val client: HealthConnectClient,
    private val now: () -> Instant = Instant::now,
) : HealthDataRepository {
    private val dao = database.healthSyncDao()
    private val json = Json { encodeDefaults = true; explicitNulls = true }

    override suspend fun enqueueInitialRead(teacherId: String): HealthInitialReadResult {
        val heartRate = enqueueTypeIfNeeded(
            teacherId = teacherId,
            dataType = HEART_RATE,
            recordClass = HeartRateRecord::class,
            mapper = HealthConnectRecordMapper::heartRate,
        )
        val steps = enqueueTypeIfNeeded(
            teacherId = teacherId,
            dataType = STEPS,
            recordClass = StepsRecord::class,
            mapper = HealthConnectRecordMapper::steps,
        )
        return HealthInitialReadResult(heartRate, steps)
    }

    private suspend fun <T : Record> enqueueTypeIfNeeded(
        teacherId: String,
        dataType: String,
        recordClass: kotlin.reflect.KClass<T>,
        mapper: (T) -> HealthOperationDto,
    ): Int {
        if (dao.getState(teacherId, dataType) != null) return 0
        val token = client.getChangesToken(ChangesTokenRequest(setOf(recordClass)))
        dao.upsertState(newState(teacherId, dataType, token))

        val end = now()
        val start = end.minus(HISTORY_DAYS, ChronoUnit.DAYS)
        var pageToken: String? = null
        var count = 0
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = recordClass,
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    pageSize = PAGE_SIZE,
                    pageToken = pageToken,
                )
            )
            val operations = response.records
                .filter { it.metadata.dataOrigin.packageName in ALLOWED_ORIGINS }
                .map { record -> outbox(teacherId, dataType, mapper(record)) }
            if (operations.isNotEmpty()) dao.upsertOperations(operations)
            count += operations.size
            pageToken = response.pageToken
        } while (pageToken != null)
        return count
    }

    private fun newState(teacherId: String, dataType: String, token: String) =
        HealthSyncStateEntity(
            teacherId = teacherId,
            dataType = dataType,
            confirmedChangesToken = null,
            pendingChangesToken = token,
            initialSyncComplete = false,
            lastSuccessfulSyncEpochMillis = null,
            lastError = null,
        )

    private fun outbox(
        teacherId: String,
        dataType: String,
        operation: HealthOperationDto,
    ): HealthOutboxEntity {
        val recordId = operation.record?.get("health_connect_record_id")
            ?.toString()?.trim('"') ?: requireNotNull(operation.healthConnectRecordId)
        return HealthOutboxEntity(
            id = "$teacherId:$dataType:${operation.operation}:$recordId",
            teacherId = teacherId,
            dataType = dataType,
            operation = operation.operation,
            healthConnectRecordId = recordId,
            payloadJson = json.encodeToString(operation),
            pendingChangesToken = null,
            syncState = "PENDING",
            attemptCount = 0,
            createdAtEpochMillis = now().toEpochMilli(),
            lastAttemptAtEpochMillis = null,
            lastError = null,
        )
    }

    private companion object {
        const val HEART_RATE = "HEART_RATE"
        const val STEPS = "STEPS"
        const val HISTORY_DAYS = 30L
        const val PAGE_SIZE = 1000
        val ALLOWED_ORIGINS = setOf(
            "com.huami.watch.hmwatchmanager",
            "com.xiaomi.wearable",
        )
    }
}
