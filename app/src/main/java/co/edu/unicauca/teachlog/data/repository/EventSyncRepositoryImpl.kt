package co.edu.unicauca.teachlog.data.repository

import androidx.room.withTransaction
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.mapper.PendingEventNetworkMapper
import co.edu.unicauca.teachlog.data.remote.api.TrackingEventsApi
import co.edu.unicauca.teachlog.data.remote.dto.EventBatchRequestDto
import co.edu.unicauca.teachlog.domain.repository.EventSyncRepository
import co.edu.unicauca.teachlog.domain.repository.EventSyncResult
import retrofit2.HttpException

class EventSyncRepositoryImpl(
    private val database: TeachLogDatabase,
    private val api: TrackingEventsApi,
    private val mapper: PendingEventNetworkMapper = PendingEventNetworkMapper(),
) : EventSyncRepository {
    override suspend fun syncNextBatch(teacherId: String): EventSyncResult {
        val pending = database.pendingEventDao().getPendingBatch(teacherId, MAX_BATCH_SIZE)
        if (pending.isEmpty()) return EventSyncResult(0, 0, 0, 0)

        val sentIds = pending.mapTo(linkedSetOf()) { it.id }
        val response = try {
            api.sendBatch(EventBatchRequestDto(pending.map(mapper::map)))
        } catch (error: HttpException) {
            if (error.code() != HTTP_FORBIDDEN) throw error
            database.pendingEventDao().markError(
                ids = pending.map { it.id },
                reason = "Forbidden",
            )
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

    private companion object {
        const val MAX_BATCH_SIZE = 50
        const val HTTP_FORBIDDEN = 403
    }
}
