package co.edu.unicauca.teachlog.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import co.edu.unicauca.teachlog.data.local.entity.RetrospectiveDraftEntity
import co.edu.unicauca.teachlog.data.local.entity.RetrospectivePeriodEntity
import co.edu.unicauca.teachlog.data.local.model.RetrospectiveDraftWithPeriods

@Dao
interface RetrospectiveDraftDao {
    @Upsert
    suspend fun upsertDraft(draft: RetrospectiveDraftEntity)

    @Upsert
    suspend fun upsertPeriods(periods: List<RetrospectivePeriodEntity>)

    @Query("DELETE FROM retrospective_periods WHERE draftId = :draftId")
    suspend fun deletePeriods(draftId: String)

    @Transaction
    @Query("SELECT * FROM retrospective_drafts WHERE id = :draftId")
    suspend fun getDraft(draftId: String): RetrospectiveDraftWithPeriods?

    @Transaction
    @Query("SELECT * FROM retrospective_drafts WHERE batchId = :batchId LIMIT 1")
    suspend fun getDraftByBatchId(batchId: String): RetrospectiveDraftWithPeriods?

    @Query(
        "UPDATE retrospective_drafts SET status = 'ERROR', lastError = :reason " +
            "WHERE batchId = :batchId"
    )
    suspend fun markBatchError(batchId: String, reason: String)

    @Query("DELETE FROM retrospective_drafts WHERE id = :draftId")
    suspend fun deleteDraft(draftId: String)
}
