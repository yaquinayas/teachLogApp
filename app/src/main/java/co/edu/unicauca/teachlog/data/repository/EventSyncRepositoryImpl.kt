package co.edu.unicauca.teachlog.data.repository

import androidx.room.withTransaction
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.mapper.PendingEventNetworkMapper
import co.edu.unicauca.teachlog.data.remote.api.TrackingEventsApi
import co.edu.unicauca.teachlog.data.remote.dto.EventBatchRequestDto
import co.edu.unicauca.teachlog.data.local.entity.ActivitySegmentEntity
import co.edu.unicauca.teachlog.domain.repository.EventSyncRepository
import co.edu.unicauca.teachlog.domain.repository.EventSyncLocalStatus
import co.edu.unicauca.teachlog.domain.repository.EventSyncResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import retrofit2.HttpException

class EventSyncRepositoryImpl(
    private val database: TeachLogDatabase,
    private val api: TrackingEventsApi,
    private val mapper: PendingEventNetworkMapper = PendingEventNetworkMapper(),
) : EventSyncRepository {
    override fun observeLocalStatus(teacherId: String): Flow<EventSyncLocalStatus> =
        database.pendingEventDao().observeByTeacher(teacherId).map { events ->
            EventSyncLocalStatus(
                pendingCount = events.count { it.syncState == "PENDING" },
                errorCount = events.count { it.syncState == "ERROR" },
                lastSuccessfulSyncEpochMillis = events
                    .asSequence()
                    .filter { it.syncState == "SYNCED" }
                    .mapNotNull { it.lastAttemptAtEpochMillis }
                    .maxOrNull(),
            )
        }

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
                    database.retrospectiveDraftDao().markBatchError(batchId, "Forbidden")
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

        val atomicBatchId = first.batchId
        if (atomicBatchId != null) {
            return handleAtomicBatch(
                batchId = atomicBatchId,
                sentIds = sentIds,
                syncedIds = syncedIds,
                rejected = rejected,
            )
        }

        database.withTransaction {
            if (syncedIds.isNotEmpty()) {
                database.pendingEventDao().markSynced(syncedIds.toList(), System.currentTimeMillis())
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

    private suspend fun handleAtomicBatch(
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
                database.retrospectiveDraftDao().markBatchError(batchId, reason)
            }
            return EventSyncResult(sentIds.size, 0, sentIds.size, 0)
        }
        if (syncedIds != sentIds) {
            return EventSyncResult(sentIds.size, 0, 0, sentIds.size)
        }

        database.withTransaction {
            database.pendingEventDao().markSynced(sentIds.toList(), System.currentTimeMillis())
            val editDraft = database.sessionEditDraftDao().getDraftByBatchId(batchId)
            val retrospectiveDraft = database.retrospectiveDraftDao().getDraftByBatchId(batchId)
            require((editDraft == null) != (retrospectiveDraft == null)) {
                "Prepared atomic draft not found or batch is ambiguous"
            }
            if (editDraft != null) {
                val session = requireNotNull(database.sessionDao().getSession(editDraft.draft.sessionId)) {
                    "Edited session not found"
                }
                database.sessionDao().upsertSession(
                    session.session.copy(
                        startedAtEpochMillis = editDraft.draft.startedAtEpochMillis,
                        endedAtEpochMillis = editDraft.draft.endedAtEpochMillis,
                        version = (session.session.version ?: 0L) + 1L,
                    )
                )
                database.sessionDao().deleteSegments(editDraft.draft.sessionId)
                editDraft.periods.forEach { period ->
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
                database.sessionEditDraftDao().deleteDraft(editDraft.draft.sessionId)
            } else {
                database.retrospectiveDraftDao().deleteDraft(
                    requireNotNull(retrospectiveDraft).draft.id
                )
            }
        }
        return EventSyncResult(sentIds.size, sentIds.size, 0, 0)
    }

    private companion object {
        const val MAX_BATCH_SIZE = 50
        const val HTTP_FORBIDDEN = 403
    }
}
