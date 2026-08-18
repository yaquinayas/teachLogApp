package co.edu.unicauca.teachlog.presentation.history

import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.SessionSyncState
import java.util.UUID

data class HistoryState(
    val sessions: List<ActivitySession> = emptyList(),
    val syncStates: Map<UUID, SessionSyncState?> = emptyMap(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val message: String? = null,
)
