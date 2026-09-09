package co.edu.unicauca.teachlog.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import co.edu.unicauca.teachlog.data.local.entity.PendingEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingEventDao {
    @Insert
    suspend fun insert(event: PendingEventEntity)

    @Query(
        "SELECT * FROM pending_events " +
            "WHERE teacherId = :teacherId AND syncState = 'PENDING' " +
            "ORDER BY occurredAtEpochMillis, sequenceNumber LIMIT :limit"
    )
    suspend fun getPendingBatch(teacherId: String, limit: Int): List<PendingEventEntity>

    @Query(
        "SELECT * FROM pending_events WHERE teacherId = :teacherId AND syncState = 'PENDING' " +
            "ORDER BY occurredAtEpochMillis, sequenceNumber LIMIT 1"
    )
    suspend fun getFirstPending(teacherId: String): PendingEventEntity?

    @Query(
        "SELECT * FROM pending_events WHERE teacherId = :teacherId AND syncState = 'PENDING' " +
            "AND batchId IS NULL ORDER BY occurredAtEpochMillis, sequenceNumber LIMIT :limit"
    )
    suspend fun getUngroupedPendingBatch(teacherId: String, limit: Int): List<PendingEventEntity>

    @Query(
        "SELECT * FROM pending_events WHERE teacherId = :teacherId AND syncState = 'PENDING' " +
            "AND batchId = :batchId ORDER BY occurredAtEpochMillis, sequenceNumber"
    )
    suspend fun getPendingBatchById(teacherId: String, batchId: String): List<PendingEventEntity>

    @Query("SELECT * FROM pending_events WHERE teacherId = :teacherId")
    fun observeByTeacher(teacherId: String): Flow<List<PendingEventEntity>>

    @Query("SELECT syncState FROM pending_events WHERE sessionId = :sessionId")
    fun observeSyncStates(sessionId: String): Flow<List<String>>

    @Query("SELECT syncState FROM pending_events WHERE sessionId = :sessionId")
    suspend fun getSyncStates(sessionId: String): List<String>

    @Query(
        "SELECT COUNT(*) > 0 FROM pending_events WHERE sessionId = :sessionId " +
            "AND syncState IN ('PENDING', 'ERROR')"
    )
    suspend fun hasProtectedChanges(sessionId: String): Boolean

    @Query(
        "SELECT COUNT(*) > 0 FROM pending_events WHERE sessionId = :sessionId " +
            "AND syncState = 'SYNCED'"
    )
    suspend fun hasSyncedEvents(sessionId: String): Boolean

    @Query("DELETE FROM pending_events WHERE sessionId = :sessionId")
    suspend fun deleteBySession(sessionId: String)

    @Query("SELECT * FROM pending_events WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<PendingEventEntity>

    @Query(
        "UPDATE pending_events SET syncState = 'SYNCED', lastAttemptAtEpochMillis = :syncedAt, " +
            "lastError = NULL " +
            "WHERE id IN (:ids)"
    )
    suspend fun markSynced(ids: List<String>, syncedAt: Long = System.currentTimeMillis())

    @Query(
        "UPDATE pending_events SET syncState = 'ERROR', lastError = :reason " +
            "WHERE id = :id"
    )
    suspend fun markError(id: String, reason: String)

    @Query(
        "UPDATE pending_events SET syncState = 'ERROR', lastError = :reason " +
            "WHERE id IN (:ids)"
    )
    suspend fun markError(ids: List<String>, reason: String)

    @Update
    suspend fun update(events: List<PendingEventEntity>)
}
