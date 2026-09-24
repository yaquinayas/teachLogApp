package co.edu.unicauca.teachlog.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import co.edu.unicauca.teachlog.data.local.entity.ActivitySegmentEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionPauseEntity
import co.edu.unicauca.teachlog.data.local.model.SessionWithDetails
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Upsert
    suspend fun upsertSession(session: SessionEntity)

    @Upsert
    suspend fun upsertSegment(segment: ActivitySegmentEntity)

    @Upsert
    suspend fun upsertPause(pause: SessionPauseEntity)

    @Query("DELETE FROM activity_segments WHERE sessionId = :sessionId")
    suspend fun deleteSegments(sessionId: String)

    @Query("DELETE FROM session_pauses WHERE sessionId = :sessionId")
    suspend fun deletePauses(sessionId: String)

    @Query("DELETE FROM sessions WHERE id = :sessionId AND teacherId = :teacherId")
    suspend fun deleteOwnedSession(sessionId: String, teacherId: String): Int

    @Transaction
    @Query("SELECT * FROM sessions WHERE id = :sessionId")
    suspend fun getSession(sessionId: String): SessionWithDetails?

    @Transaction
    @Query(
        "SELECT * FROM sessions WHERE teacherId = :teacherId " +
            "ORDER BY startedAtEpochMillis DESC LIMIT :limit OFFSET :offset"
    )
    suspend fun getHistoryPage(
        teacherId: String,
        limit: Int,
        offset: Int,
    ): List<SessionWithDetails>

    @Transaction
    @Query(
        "SELECT * FROM sessions WHERE teacherId = :teacherId " +
            "ORDER BY startedAtEpochMillis DESC"
    )
    fun observeHistory(teacherId: String): Flow<List<SessionWithDetails>>

    @Query("SELECT COUNT(*) FROM sessions WHERE teacherId = :teacherId")
    suspend fun countByTeacher(teacherId: String): Int

    @Query(
        "SELECT COUNT(*) FROM sessions WHERE teacherId = :teacherId " +
            "AND state != 'CANCELLED' AND startedAtEpochMillis < :dayEndEpochMillis " +
            "AND (endedAtEpochMillis IS NULL OR endedAtEpochMillis > :dayStartEpochMillis)"
    )
    suspend fun countOverlappingDay(
        teacherId: String,
        dayStartEpochMillis: Long,
        dayEndEpochMillis: Long,
    ): Int

    @Transaction
    @Query(
        "SELECT * FROM sessions " +
            "WHERE teacherId = :teacherId AND state IN ('STARTED', 'PAUSED') " +
            "ORDER BY startedAtEpochMillis DESC LIMIT 1"
    )
    fun observeActiveSession(teacherId: String): Flow<SessionWithDetails?>

    @Transaction
    @Query(
        "SELECT * FROM sessions WHERE teacherId = :teacherId AND state = 'COMPLETED' " +
            "ORDER BY startedAtEpochMillis DESC"
    )
    fun observeCompletedSessions(teacherId: String): Flow<List<SessionWithDetails>>

    @Transaction
    @Query(
        "SELECT * FROM sessions " +
            "WHERE teacherId = :teacherId AND state IN ('STARTED', 'PAUSED') " +
            "ORDER BY startedAtEpochMillis DESC LIMIT 1"
    )
    suspend fun getActiveSession(teacherId: String): SessionWithDetails?

    @Query(
        "SELECT * FROM sessions WHERE teacherId = :teacherId AND id != :excludedSessionId " +
            "AND state != 'CANCELLED' AND startedAtEpochMillis < :endedAtEpochMillis " +
            "AND (endedAtEpochMillis IS NULL OR endedAtEpochMillis > :startedAtEpochMillis) " +
            "ORDER BY startedAtEpochMillis LIMIT 1"
    )
    suspend fun findOverlap(
        teacherId: String,
        excludedSessionId: String,
        startedAtEpochMillis: Long,
        endedAtEpochMillis: Long,
    ): co.edu.unicauca.teachlog.data.local.entity.SessionEntity?
}
