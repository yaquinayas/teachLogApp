package co.edu.unicauca.teachlog.presentation.retrospective

import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.DraftValidationError
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

data class RetrospectiveState(
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val selectedActivity: ActivityDefinition? = null,
    val isSelectorOpen: Boolean = false,
    val activities: List<ActivityDefinition> = emptyList(),
    val search: String = "",
    val isLoadingActivities: Boolean = false,
    val editorDraft: SessionEditDraft? = null,
    val editorErrors: Set<DraftValidationError> = emptySet(),
    val editingPeriodId: UUID? = null,
    val isSaving: Boolean = false,
    val message: String? = null,
)
