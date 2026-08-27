package co.edu.unicauca.teachlog.domain.model

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

sealed interface LocalDateTimeResolution {
    data class Unique(val instant: Instant) : LocalDateTimeResolution
    data class Ambiguous(val instants: List<Instant>) : LocalDateTimeResolution
    data object Nonexistent : LocalDateTimeResolution
}

fun resolveLocalDateTime(
    localDateTime: LocalDateTime,
    zoneId: ZoneId,
): LocalDateTimeResolution {
    val offsets = zoneId.rules.getValidOffsets(localDateTime)
    return when (offsets.size) {
        0 -> LocalDateTimeResolution.Nonexistent
        1 -> LocalDateTimeResolution.Unique(localDateTime.toInstant(offsets.single()))
        else -> LocalDateTimeResolution.Ambiguous(
            offsets.map(localDateTime::toInstant).sorted()
        )
    }
}

data class RetrospectiveDraft(
    val id: UUID,
    val teachingContextId: UUID,
    val zoneId: String,
    val startedAt: Instant,
    val endedAt: Instant,
    val periods: List<DraftActivityPeriod>,
) {
    init {
        ZoneId.of(zoneId)
    }

    fun validationErrors(): Set<DraftValidationError> = SessionEditDraft(
        sessionId = id,
        startedAt = startedAt,
        endedAt = endedAt,
        periods = periods,
        pauses = emptyList(),
    ).validateForSubmission()

    val canSubmit: Boolean
        get() = validationErrors().isEmpty()
}
