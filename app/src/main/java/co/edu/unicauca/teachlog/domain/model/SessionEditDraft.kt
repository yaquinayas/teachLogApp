package co.edu.unicauca.teachlog.domain.model

import java.time.Duration
import java.time.Instant
import java.util.UUID

data class DraftActivityPeriod(
    val id: UUID,
    val activity: ActivityReference?,
    val startedAt: Instant,
    val endedAt: Instant,
)

enum class DraftValidationError {
    INVALID_SESSION_RANGE,
    INVALID_PERIOD_RANGE,
    PERIOD_OUTSIDE_SESSION,
    PERIOD_OVERLAP,
    PERIOD_OVERLAPS_PAUSE,
    INVALID_PAUSE_RANGE,
    PAUSE_OUTSIDE_SESSION,
    PAUSE_OVERLAP,
    UNCLASSIFIED_PERIOD,
    UNCLASSIFIED_TIME,
}

data class SessionEditDraft(
    val sessionId: UUID,
    val startedAt: Instant,
    val endedAt: Instant,
    val periods: List<DraftActivityPeriod>,
    val pauses: List<SessionPause>,
) {
    fun assignActivity(periodId: UUID, activity: ActivityReference): SessionEditDraft =
        copy(
            periods = periods.map { period ->
                if (period.id == periodId) period.copy(activity = activity) else period
            }
        )

    fun splitPeriod(
        periodId: UUID,
        splitAt: Instant,
        newPeriodId: UUID = UUID.randomUUID(),
    ): SessionEditDraft {
        val target = requireNotNull(periods.singleOrNull { it.id == periodId }) {
            "Draft period not found"
        }
        require(splitAt > target.startedAt && splitAt < target.endedAt) {
            "Split must be inside the period"
        }
        return copy(
            periods = periods.flatMap { period ->
                if (period.id != periodId) listOf(period)
                else listOf(
                    period.copy(endedAt = splitAt),
                    period.copy(id = newPeriodId, startedAt = splitAt),
                )
            }.sortedBy { it.startedAt }
        )
    }

    fun updatePeriod(
        periodId: UUID,
        startedAt: Instant,
        endedAt: Instant,
    ): SessionEditDraft = copy(
        periods = periods.map { period ->
            if (period.id == periodId) {
                period.copy(startedAt = startedAt, endedAt = endedAt)
            } else {
                period
            }
        }.sortedBy { it.startedAt }
    )

    fun updateSessionRange(startedAt: Instant, endedAt: Instant): SessionEditDraft =
        copy(startedAt = startedAt, endedAt = endedAt)

    fun replacePeriodDistribution(
        periodId: UUID,
        replacements: List<DraftActivityPeriod>,
    ): SessionEditDraft {
        val original = requireNotNull(periods.singleOrNull { it.id == periodId }) {
            "Draft period not found"
        }
        require(replacements.isNotEmpty()) { "Distribution cannot be empty" }
        val ordered = replacements.sortedBy { it.startedAt }
        require(ordered.first().startedAt == original.startedAt) {
            "Distribution must preserve the original start"
        }
        require(ordered.last().endedAt == original.endedAt) {
            "Distribution must preserve the original end"
        }
        require(ordered.all { it.activity != null && it.startedAt < it.endedAt }) {
            "Distribution periods must be classified and valid"
        }
        require(ordered.zipWithNext().all { (first, second) -> first.endedAt == second.startedAt }) {
            "Distribution must be contiguous"
        }
        return copy(
            periods = periods.flatMap { period ->
                if (period.id == periodId) ordered else listOf(period)
            }.sortedBy { it.startedAt }
        )
    }

    fun validateForSubmission(): Set<DraftValidationError> {
        val errors = linkedSetOf<DraftValidationError>()
        if (startedAt >= endedAt) errors += DraftValidationError.INVALID_SESSION_RANGE

        periods.forEach { period ->
            if (period.startedAt >= period.endedAt) errors += DraftValidationError.INVALID_PERIOD_RANGE
            if (period.startedAt < startedAt || period.endedAt > endedAt) {
                errors += DraftValidationError.PERIOD_OUTSIDE_SESSION
            }
            if (period.activity == null) errors += DraftValidationError.UNCLASSIFIED_PERIOD
        }
        pauses.forEach { pause ->
            val pauseEnd = pause.endedAt
            if (pauseEnd == null || pause.startedAt >= pauseEnd) {
                errors += DraftValidationError.INVALID_PAUSE_RANGE
            } else if (pause.startedAt < startedAt || pauseEnd > endedAt) {
                errors += DraftValidationError.PAUSE_OUTSIDE_SESSION
            }
        }

        val validPeriods = periods.filter { it.startedAt < it.endedAt }.sortedBy { it.startedAt }
        if (validPeriods.hasOverlap { it.startedAt to it.endedAt }) {
            errors += DraftValidationError.PERIOD_OVERLAP
        }
        val validPauses = pauses.mapNotNull { pause ->
            pause.endedAt?.takeIf { pause.startedAt < it }?.let { pause.startedAt to it }
        }.sortedBy { it.first }
        if (validPauses.hasIntervalOverlap()) errors += DraftValidationError.PAUSE_OVERLAP

        if (validPeriods.any { period ->
                validPauses.any { pause ->
                    period.startedAt < pause.second && period.endedAt > pause.first
                }
            }) {
            errors += DraftValidationError.PERIOD_OVERLAPS_PAUSE
        }

        if (startedAt < endedAt &&
            DraftValidationError.INVALID_PERIOD_RANGE !in errors &&
            DraftValidationError.PERIOD_OUTSIDE_SESSION !in errors &&
            DraftValidationError.PERIOD_OVERLAP !in errors &&
            DraftValidationError.INVALID_PAUSE_RANGE !in errors &&
            DraftValidationError.PAUSE_OUTSIDE_SESSION !in errors &&
            DraftValidationError.PAUSE_OVERLAP !in errors &&
            DraftValidationError.PERIOD_OVERLAPS_PAUSE !in errors
        ) {
            val sessionDuration = Duration.between(startedAt, endedAt)
            val pauseDuration = validPauses.fold(Duration.ZERO) { total, pause ->
                total.plus(Duration.between(pause.first, pause.second))
            }
            val periodDuration = validPeriods.fold(Duration.ZERO) { total, period ->
                total.plus(Duration.between(period.startedAt, period.endedAt))
            }
            if (periodDuration != sessionDuration.minus(pauseDuration)) {
                errors += DraftValidationError.UNCLASSIFIED_TIME
            }
        }
        return errors
    }

    companion object {
        fun from(session: ActivitySession): SessionEditDraft {
            val sessionEnd = requireNotNull(session.endedAt) { "Editing requires a completed session" }
            return SessionEditDraft(
                sessionId = session.id,
                startedAt = session.startedAt,
                endedAt = sessionEnd,
                periods = (session.segments.map { segment ->
                    DraftActivityPeriod(
                        id = segment.id,
                        activity = segment.activity,
                        startedAt = segment.startedAt,
                        endedAt = requireNotNull(segment.endedAt) {
                            "Editing requires closed activity periods"
                        },
                    )
                } + session.classification().unclassifiedIntervals.map { interval ->
                    DraftActivityPeriod(
                        id = UUID.randomUUID(),
                        activity = null,
                        startedAt = interval.startedAt,
                        endedAt = interval.endedAt,
                    )
                }).sortedBy { it.startedAt },
                pauses = session.pauses,
            )
        }
    }
}

private fun <T> List<T>.hasOverlap(interval: (T) -> Pair<Instant, Instant>): Boolean =
    zipWithNext().any { (first, second) -> interval(first).second > interval(second).first }

private fun List<Pair<Instant, Instant>>.hasIntervalOverlap(): Boolean =
    zipWithNext().any { (first, second) -> first.second > second.first }
