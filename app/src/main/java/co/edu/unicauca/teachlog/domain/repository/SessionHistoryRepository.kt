package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.SessionSyncState
import java.util.UUID
import kotlinx.coroutines.flow.Flow

data class SessionHistoryPage(
    val sessions: List<ActivitySession>,
    val syncStates: Map<UUID, SessionSyncState?>,
    val hasMore: Boolean,
)

data class LocalSessionHistory(
    val sessions: List<ActivitySession>,
    val syncStates: Map<UUID, SessionSyncState?>,
)

interface SessionHistoryRepository {
    fun observeLocalHistory(teacherId: String): Flow<LocalSessionHistory>
    suspend fun loadPage(teacherId: String, offset: Int): SessionHistoryPage
    suspend fun refreshDetail(teacherId: String, sessionId: String): ActivitySession
}
