package co.edu.unicauca.teachlog.data.repository

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.time.TimeRangeFilter
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.HealthOutboxEntity
import co.edu.unicauca.teachlog.data.local.entity.HealthSyncStateEntity
import co.edu.unicauca.teachlog.data.mapper.HealthConnectRecordMapper
import co.edu.unicauca.teachlog.data.remote.dto.HealthOperationDto
import co.edu.unicauca.teachlog.domain.repository.HealthDataRepository
import co.edu.unicauca.teachlog.domain.repository.HealthChangesReadResult
import co.edu.unicauca.teachlog.domain.repository.HealthInitialReadResult
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class HealthDataRepositoryImpl(
    private val database: TeachLogDatabase,
    private val client: HealthConnectClient,
    private val now: () -> Instant = Instant::now,
    private val debugLog: (String) -> Unit = {},
) : HealthDataRepository {
    private val dao = database.healthSyncDao()
    private val json = Json { encodeDefaults = true; explicitNulls = true }

    override suspend fun enqueueInitialRead(teacherId: String): HealthInitialReadResult {
        val granted = client.permissionController.getGrantedPermissions()
        val heartRate = if (HEART_RATE_PERMISSION in granted) enqueueTypeIfNeeded(
            teacherId = teacherId,
            dataType = HEART_RATE,
            recordClass = HeartRateRecord::class,
            mapper = HealthConnectRecordMapper::heartRate,
        ) else 0
        val steps = if (STEPS_PERMISSION in granted) enqueueTypeIfNeeded(
            teacherId = teacherId,
            dataType = STEPS,
            recordClass = StepsRecord::class,
            mapper = HealthConnectRecordMapper::steps,
        ) else 0
        return HealthInitialReadResult(heartRate, steps)
    }

    override suspend fun enqueueNextChanges(
        teacherId: String,
        dataType: String,
    ): HealthChangesReadResult? {
        val state = dao.getState(teacherId, dataType)
            ?.takeIf { it.initialSyncComplete && it.pendingChangesToken == null }
            ?: return null
        val confirmedToken = state.confirmedChangesToken ?: return null
        val granted = client.permissionController.getGrantedPermissions()
        if (requiredPermission(dataType) !in granted) return null

        debugLog("$dataType: consultando cambios")
        val response = client.getChanges(confirmedToken)
        if (response.changesTokenExpired) {
            dao.markChangesTokenExpired(teacherId, dataType)
            debugLog("$dataType: token expirado")
            return HealthChangesReadResult(0, false, true)
        }
        val nextToken = response.nextChangesToken
        val operations = response.changes.mapNotNull { change ->
            val operation = when (change) {
                is UpsertionChange -> mapUpsertion(dataType, change)
                is DeletionChange -> HealthConnectRecordMapper.deletion(dataType, change.recordId)
                else -> null
            }
            operation?.let { outbox(teacherId, dataType, nextToken, it) }
        }
        dao.enqueueWithPendingToken(
            state.copy(pendingChangesToken = nextToken, lastError = null),
            operations,
        )
        debugLog("$dataType: cambios encolados=${operations.size}, hasMore=${response.hasMore}")
        return HealthChangesReadResult(operations.size, response.hasMore, false)
    }

    override suspend fun confirmPendingTokens(teacherId: String): Int =
        listOf(HEART_RATE, STEPS).count { dataType ->
            dao.confirmPendingTokenIfComplete(teacherId, dataType, now().toEpochMilli())
        }

    private fun requiredPermission(dataType: String): String = when (dataType) {
        HEART_RATE -> HEART_RATE_PERMISSION
        STEPS -> STEPS_PERMISSION
        else -> error("Unsupported health data type")
    }

    private fun mapUpsertion(dataType: String, change: UpsertionChange): HealthOperationDto? {
        if (change.record.metadata.dataOrigin.packageName !in ALLOWED_ORIGINS) return null
        return when {
            dataType == HEART_RATE && change.record is HeartRateRecord ->
                HealthConnectRecordMapper.heartRate(change.record as HeartRateRecord)
            dataType == STEPS && change.record is StepsRecord ->
                HealthConnectRecordMapper.steps(change.record as StepsRecord)
            else -> null
        }
    }

    private suspend fun <T : Record> enqueueTypeIfNeeded(
        teacherId: String,
        dataType: String,
        recordClass: kotlin.reflect.KClass<T>,
        mapper: (T) -> HealthOperationDto,
    ): Int {
        val currentState = dao.getState(teacherId, dataType)
        if (currentState?.initialSyncComplete == true) return 0
        if (currentState != null) dao.discardIncompleteInitialRead(teacherId, dataType)
        debugLog("$dataType: reservando token")
        val token = client.getChangesToken(
            ChangesTokenRequest(setOf(recordClass), ALLOWED_DATA_ORIGINS)
        )
        debugLog("$dataType: token reservado")
        dao.upsertState(newState(teacherId, dataType, token))

        val end = now()
        val start = end.minus(HISTORY_DAYS, ChronoUnit.DAYS)
        var pageToken: String? = null
        var count = 0
        try {
            do {
                debugLog("$dataType: leyendo página")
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
                    .map { record -> outbox(teacherId, dataType, token, mapper(record)) }
                if (operations.isNotEmpty()) dao.upsertOperations(operations)
                count += operations.size
                debugLog("$dataType: página encolada=${operations.size}")
                pageToken = response.pageToken
            } while (!pageToken.isNullOrBlank())
        } catch (error: Exception) {
            dao.deleteIncompleteInitialState(teacherId, dataType)
            throw error
        }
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
        pendingChangesToken: String,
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
            pendingChangesToken = pendingChangesToken,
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
        val HEART_RATE_PERMISSION = HealthPermission.getReadPermission(HeartRateRecord::class)
        val STEPS_PERMISSION = HealthPermission.getReadPermission(StepsRecord::class)
        val ALLOWED_ORIGINS = setOf(
            "com.huami.watch.hmwatchmanager",
            "com.xiaomi.wearable",
        )
        val ALLOWED_DATA_ORIGINS = ALLOWED_ORIGINS.mapTo(mutableSetOf(), ::DataOrigin)
    }
}
