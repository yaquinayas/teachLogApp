package co.edu.unicauca.teachlog.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import co.edu.unicauca.teachlog.data.local.entity.HealthOutboxEntity
import co.edu.unicauca.teachlog.data.local.entity.HealthOutboxCandidate
import co.edu.unicauca.teachlog.data.local.entity.HealthSyncStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthSyncDao {
    @Upsert
    suspend fun upsertState(state: HealthSyncStateEntity)

    @Query("SELECT * FROM health_sync_states WHERE teacherId = :teacherId AND dataType = :dataType")
    suspend fun getState(teacherId: String, dataType: String): HealthSyncStateEntity?

    @Query("SELECT * FROM health_sync_states WHERE teacherId = :teacherId ORDER BY dataType")
    fun observeStates(teacherId: String): Flow<List<HealthSyncStateEntity>>

    @Upsert
    suspend fun upsertOperations(operations: List<HealthOutboxEntity>)

    @Query(
        "SELECT * FROM health_outbox WHERE teacherId = :teacherId AND syncState = 'PENDING' " +
            "ORDER BY createdAtEpochMillis LIMIT :limit"
    )
    suspend fun getPending(teacherId: String, limit: Int): List<HealthOutboxEntity>

    @Query(
        "SELECT id, teacherId, dataType, operation, healthConnectRecordId, " +
            "pendingChangesToken, syncState, attemptCount, createdAtEpochMillis, " +
            "lastAttemptAtEpochMillis, lastError, " +
            "COALESCE(LENGTH(CAST(payloadJson AS BLOB)), -1) AS payloadByteSize, " +
            "COALESCE(LENGTH(payloadJson), -1) AS payloadCharLength " +
            "FROM health_outbox WHERE teacherId = :teacherId AND syncState = 'PENDING' " +
            "ORDER BY createdAtEpochMillis LIMIT :limit"
    )
    suspend fun getPendingCandidates(teacherId: String, limit: Int): List<HealthOutboxCandidate>

    @Query("SELECT SUBSTR(payloadJson, :start, :length) FROM health_outbox WHERE id = :id")
    suspend fun getPayloadChunk(id: String, start: Int, length: Int): String?

    @Query("SELECT COUNT(*) FROM health_outbox WHERE teacherId = :teacherId AND syncState = 'PENDING'")
    fun observePendingCount(teacherId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM health_outbox WHERE teacherId = :teacherId AND syncState = 'BLOCKED'")
    fun observeBlockedCount(teacherId: String): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM health_outbox WHERE teacherId = :teacherId " +
            "AND dataType = :dataType AND pendingChangesToken = :token AND syncState != 'SYNCED'"
    )
    suspend fun countUnconfirmedForToken(teacherId: String, dataType: String, token: String): Int

    @Query("DELETE FROM health_outbox WHERE id IN (:ids)")
    suspend fun deleteConfirmed(ids: List<String>)

    @Query(
        "UPDATE health_outbox SET attemptCount = attemptCount + 1, " +
            "lastAttemptAtEpochMillis = :attemptedAt WHERE id IN (:ids)"
    )
    suspend fun markAttempted(ids: List<String>, attemptedAt: Long)

    @Query(
        "UPDATE health_outbox SET syncState = 'BLOCKED', lastError = :reason, " +
            "lastAttemptAtEpochMillis = :attemptedAt WHERE id = :id"
    )
    suspend fun markBlocked(id: String, reason: String, attemptedAt: Long)

    @Query(
        "UPDATE health_sync_states SET confirmedChangesToken = :token, " +
            "pendingChangesToken = NULL, initialSyncComplete = 1, " +
            "lastSuccessfulSyncEpochMillis = :confirmedAt, lastError = NULL " +
            "WHERE teacherId = :teacherId AND dataType = :dataType " +
            "AND pendingChangesToken = :token"
    )
    suspend fun markPendingTokenConfirmed(
        teacherId: String,
        dataType: String,
        token: String,
        confirmedAt: Long,
    )

    @Query(
        "UPDATE health_sync_states SET confirmedChangesToken = NULL, " +
            "pendingChangesToken = NULL, initialSyncComplete = 0, " +
            "lastError = 'CHANGES_TOKEN_EXPIRED' " +
            "WHERE teacherId = :teacherId AND dataType = :dataType " +
            "AND pendingChangesToken IS NULL"
    )
    suspend fun markChangesTokenExpired(teacherId: String, dataType: String)

    @Query(
        "DELETE FROM health_sync_states WHERE teacherId = :teacherId " +
            "AND dataType = :dataType AND initialSyncComplete = 0"
    )
    suspend fun deleteIncompleteInitialState(teacherId: String, dataType: String)

    @Query(
        "DELETE FROM health_outbox WHERE teacherId = :teacherId AND dataType = :dataType " +
            "AND pendingChangesToken = :token"
    )
    suspend fun deleteOperationsForToken(teacherId: String, dataType: String, token: String)

    @Transaction
    suspend fun enqueueWithPendingToken(
        state: HealthSyncStateEntity,
        operations: List<HealthOutboxEntity>,
    ) {
        upsertState(state)
        if (operations.isNotEmpty()) upsertOperations(operations)
    }

    @Transaction
    suspend fun confirmPendingTokenIfComplete(
        teacherId: String,
        dataType: String,
        confirmedAt: Long,
    ): Boolean {
        val token = getState(teacherId, dataType)?.pendingChangesToken ?: return false
        if (countUnconfirmedForToken(teacherId, dataType, token) != 0) return false
        markPendingTokenConfirmed(teacherId, dataType, token, confirmedAt)
        return true
    }

    @Transaction
    suspend fun discardIncompleteInitialRead(teacherId: String, dataType: String) {
        val state = getState(teacherId, dataType) ?: return
        if (state.initialSyncComplete) return
        state.pendingChangesToken?.let { token ->
            deleteOperationsForToken(teacherId, dataType, token)
        }
        deleteIncompleteInitialState(teacherId, dataType)
    }
}
