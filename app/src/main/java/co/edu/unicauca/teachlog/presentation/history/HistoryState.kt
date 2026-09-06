package co.edu.unicauca.teachlog.presentation.history

import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.SessionSyncState
import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.DraftValidationError
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import java.util.UUID
import co.edu.unicauca.teachlog.presentation.sessioneditor.PeriodDistributionState

data class HistoryState(
    val sessions: List<ActivitySession> = emptyList(),
    val syncStates: Map<UUID, SessionSyncState?> = emptyMap(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val message: String? = null,
    val selectedSession: ActivitySession? = null,
    val editorDraft: SessionEditDraft? = null,
    val editorErrors: Set<DraftValidationError> = emptySet(),
    val editingPeriodId: UUID? = null,
    val isSavingEditor: Boolean = false,
    val isSelectorOpen: Boolean = false,
    val search: String = "",
    val activities: List<ActivityDefinition> = emptyList(),
    val selectedActivity: ActivityDefinition? = null,
    val isLoadingActivities: Boolean = false,
    val canLoadMoreActivities: Boolean = false,
    val periodDistribution: PeriodDistributionState? = null,
)
