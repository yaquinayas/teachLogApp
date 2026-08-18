package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.ActivitySession

data class SessionHistoryPage(
    val sessions: List<ActivitySession>,
    val hasMore: Boolean,
)

interface SessionHistoryRepository {
    suspend fun loadPage(teacherId: String, offset: Int): SessionHistoryPage
    suspend fun refreshDetail(teacherId: String, sessionId: String): ActivitySession
}
