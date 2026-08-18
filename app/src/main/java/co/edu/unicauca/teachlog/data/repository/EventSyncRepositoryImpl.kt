package co.edu.unicauca.teachlog.data.repository

import androidx.room.withTransaction
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.mapper.PendingEventNetworkMapper
import co.edu.unicauca.teachlog.data.remote.api.TrackingEventsApi
import co.edu.unicauca.teachlog.data.remote.dto.EventBatchRequestDto
import co.edu.unicauca.teachlog.data.local.entity.ActivitySegmentEntity
import co.edu.unicauca.teachlog.domain.repository.EventSyncRepository
import co.edu.unicauca.teachlog.domain.repository.EventSyncResult
import retrofit2.HttpException

class EventSyncRepositoryImpl(
    private val database: TeachLogDatabase,
    private val api: TrackingEventsApi,
    private val mapper: PendingEventNetworkMapper = PendingEventNetworkMapper(),
) : EventSyncRepository {
    override suspend fun syncNextBatch(teacherId: String): EventSyncResult {
        val first = database.pendingEventDao().getFirstPending(teacherId)
            ?: return EventSyncResult(0, 0, 0, 0)
        val pending = first.batchId?.let { batchId ->
            database.pendingEventDao().getPendingBatchById(teacherId, batchId)
        } ?: database.pendingEventDao().getUngroupedPendingBatch(teacherId, MAX_BATCH_SIZE)
        if (pending.isEmpty()) return EventSyncResult(0, 0, 0, 0)

        val sentIds = pending.mapTo(linkedSetOf()) { it.id }
        val response = try {
            api.sendBatch(EventBatchRequestDto(pending.map(mapper::map)))
        } catch (error: HttpException) {
            if (error.code() != HTTP_FORBIDDEN) throw error
            database.withTransaction {
                database.pendingEventDao().markError(
                    ids = pending.map { it.id },
                    reason = "Forbidden",
                )
                first.batchId?.let { batchId ->
                    database.sessionEditDraftDao().markBatchError(batchId, "Forbidden")
                }
            }
            return EventSyncResult(
                sentCount = pending.size,
                syncedCount = 0,
                errorCount = pending.size,
                pendingCount = 0,
            )
        }
        val syncedIds = (response.accepted + response.ignored)
            .filterTo(linkedSetOf()) { it in sentIds }
        val rejected = response.rejected
            .filter { it.event_id in sentIds && it.event_id !in syncedIds }
            .associate { it.event_id to it.reason }

        val editBatchId = first.batchId
        if (editBatchId != null) {
            return handleAtomicEditBatch(
                batchId = editBatchId,
                sentIds = sentIds,
                syncedIds = syncedIds,
                rejected = rejected,
            )
        }

        database.withTransaction {
            if (syncedIds.isNotEmpty()) {
                database.pendingEventDao().markSynced(syncedIds.toList())
            }
            rejected.forEach { (id, reason) ->
                database.pendingEventDao().markError(id, reason)
            }
        }

        return EventSyncResult(
            sentCount = pending.size,
            syncedCount = syncedIds.size,
            errorCount = rejected.size,
            pendingCount = sentIds.size - syncedIds.size - rejected.size,
        )
    }

    private suspend fun handleAtomicEditBatch(
        batchId: String,
        sentIds: Set<String>,
        syncedIds: Set<String>,
        rejected: Map<String, String>,
    ): EventSyncResult {
        if (rejected.isNotEmpty()) {
            val reason = rejected.values.first()
            database.withTransaction {
                database.pendingEventDao().markError(sentIds.toList(), reason)
                database.sessionEditDraftDao().markBatchError(batchId, reason)
            }
            return EventSyncResult(sentIds.size, 0, sentIds.size, 0)
        }
        if (syncedIds != sentIds) {
            return EventSyncResult(sentIds.size, 0, 0, sentIds.size)
        }

        database.withTransaction {
            database.pendingEventDao().markSynced(sentIds.toList())
            val draft = requireNotNull(database.sessionEditDraftDao().getDraftByBatchId(batchId)) {
                "Prepared edit draft not found"
            }
            val session = requireNotNull(database.sessionDao().getSession(draft.draft.sessionId)) {
                "Edited session not found"
            }
            database.sessionDao().upsertSession(
                session.session.copy(
                    startedAtEpochMillis = draft.draft.startedAtEpochMillis,
                    endedAtEpochMillis = draft.draft.endedAtEpochMillis,
                )
            )
            database.sessionDao().deleteSegments(draft.draft.sessionId)
            draft.periods.forEach { period ->
                database.sessionDao().upsertSegment(
                    ActivitySegmentEntity(
                        id = period.id,
                        sessionId = period.sessionId,
                        activityDefinitionId = requireNotNull(period.activityDefinitionId),
                        activityName = period.activityName,
                        startedAtEpochMillis = period.startedAtEpochMillis,
                        endedAtEpochMillis = period.endedAtEpochMillis,
                    )
                )
            }
            database.sessionEditDraftDao().deleteDraft(draft.draft.sessionId)
        }
        return EventSyncResult(sentIds.size, sentIds.size, 0, 0)
    }

    private companion object {
        const val MAX_BATCH_SIZE = 50
        const val HTTP_FORBIDDEN = 403
    }
}
