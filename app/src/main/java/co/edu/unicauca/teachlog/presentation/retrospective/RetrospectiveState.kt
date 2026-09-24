package co.edu.unicauca.teachlog.presentation.retrospective

import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.TeachingContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

enum class RetrospectiveStep { SETUP, ACTIVITIES }

data class RetrospectiveActivityEntry(
    val id: UUID = UUID.randomUUID(),
    val startedAt: LocalDateTime,
    val activity: ActivityDefinition? = null,
    val durationMinutes: String = "",
) {
    fun durationMinutesValue(): Long? = durationMinutes.toLongOrNull()?.takeIf { it > 0 }

    fun endedAt(): LocalDateTime? = durationMinutesValue()?.let { minutes ->
        runCatching { startedAt.plusMinutes(minutes) }.getOrNull()
    }

    fun canAddAnotherActivity(): Boolean = (durationMinutesValue() ?: 0) >= 2
}

data class RetrospectiveState(
    val date: LocalDate,
    val startTime: LocalTime,
    val step: RetrospectiveStep = RetrospectiveStep.SETUP,
    val entries: List<RetrospectiveActivityEntry> = emptyList(),
    val teachingContexts: List<TeachingContext> = emptyList(),
    val selectedTeachingContext: TeachingContext? = null,
    val isLoadingContexts: Boolean = true,
    val isRefreshingContexts: Boolean = false,
    val isSelectorOpen: Boolean = false,
    val activities: List<ActivityDefinition> = emptyList(),
    val selectedActivity: ActivityDefinition? = null,
    val search: String = "",
    val isLoadingActivities: Boolean = false,
    val isRefreshingActivities: Boolean = false,
    val isSaving: Boolean = false,
    val message: String? = null,
)
