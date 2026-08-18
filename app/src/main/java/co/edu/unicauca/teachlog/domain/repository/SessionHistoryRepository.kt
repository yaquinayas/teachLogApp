package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.SessionSyncState
import java.util.UUID

data class SessionHistoryPage(
    val sessions: List<ActivitySession>,
    val syncStates: Map<UUID, SessionSyncState?>,
    val hasMore: Boolean,
)

interface SessionHistoryRepository {
    suspend fun loadPage(teacherId: String, offset: Int): SessionHistoryPage
    suspend fun refreshDetail(teacherId: String, sessionId: String): ActivitySession
}
