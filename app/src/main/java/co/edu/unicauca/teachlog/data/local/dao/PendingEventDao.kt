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

    @Update
    suspend fun update(events: List<PendingEventEntity>)
}
