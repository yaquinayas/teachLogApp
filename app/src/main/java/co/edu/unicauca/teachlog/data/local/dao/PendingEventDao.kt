package co.edu.unicauca.teachlog.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import co.edu.unicauca.teachlog.data.local.entity.PendingEventEntity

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

    @Query("SELECT * FROM pending_events WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<PendingEventEntity>

    @Query(
        "UPDATE pending_events SET syncState = 'SYNCED', lastError = NULL " +
            "WHERE id IN (:ids)"
    )
    suspend fun markSynced(ids: List<String>)

    @Query(
        "UPDATE pending_events SET syncState = 'ERROR', lastError = :reason " +
            "WHERE id = :id"
    )
    suspend fun markError(id: String, reason: String)

    @Update
    suspend fun update(events: List<PendingEventEntity>)
}
