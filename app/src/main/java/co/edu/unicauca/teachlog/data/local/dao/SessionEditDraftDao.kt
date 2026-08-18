package co.edu.unicauca.teachlog.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import co.edu.unicauca.teachlog.data.local.entity.DraftActivityPeriodEntity
import co.edu.unicauca.teachlog.data.local.entity.SessionEditDraftEntity
import co.edu.unicauca.teachlog.data.local.model.SessionEditDraftWithPeriods

@Dao
interface SessionEditDraftDao {
    @Upsert
    suspend fun upsertDraft(draft: SessionEditDraftEntity)

    @Upsert
    suspend fun upsertPeriods(periods: List<DraftActivityPeriodEntity>)

    @Query("DELETE FROM draft_activity_periods WHERE sessionId = :sessionId")
    suspend fun deletePeriods(sessionId: String)

    @Transaction
    @Query("SELECT * FROM session_edit_drafts WHERE sessionId = :sessionId")
    suspend fun getDraft(sessionId: String): SessionEditDraftWithPeriods?

    @Transaction
    @Query("SELECT * FROM session_edit_drafts WHERE batchId = :batchId LIMIT 1")
    suspend fun getDraftByBatchId(batchId: String): SessionEditDraftWithPeriods?

    @Query(
        "UPDATE session_edit_drafts SET status = 'ERROR', lastError = :reason " +
            "WHERE batchId = :batchId"
    )
    suspend fun markBatchError(batchId: String, reason: String)

    @Query("DELETE FROM session_edit_drafts WHERE sessionId = :sessionId")
    suspend fun deleteDraft(sessionId: String)
}
