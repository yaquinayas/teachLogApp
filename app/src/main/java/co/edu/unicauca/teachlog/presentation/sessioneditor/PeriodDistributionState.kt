package co.edu.unicauca.teachlog.presentation.sessioneditor

import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import java.time.Duration
import java.time.Instant
import java.util.UUID

internal val MIN_DISTRIBUTABLE_DURATION: Duration = Duration.ofMinutes(2)
private val MIN_DISTRIBUTION_ENTRY_DURATION: Duration = Duration.ofMinutes(1)

data class PeriodDistributionEntry(
    val id: UUID,
    val activity: ActivityReference?,
    val startedAt: Instant,
    val endedAt: Instant,
    val isOriginal: Boolean,
)

data class PeriodDistributionState(
    val originalPeriodId: UUID,
    val originalStartedAt: Instant,
    val originalEndedAt: Instant,
    val entries: List<PeriodDistributionEntry>,
) {
    val remaining: Duration
        get() = Duration.between(entries.last().endedAt, originalEndedAt)

    val canAdd: Boolean
        get() = remaining >= MIN_DISTRIBUTION_ENTRY_DURATION

    val canConfirm: Boolean
        get() = remaining.isZero && entries.all { it.activity != null }

    fun updateLastDuration(minutes: Long): PeriodDistributionState {
        require(minutes > 0) { "Duration must be greater than zero" }
        val last = entries.last()
        val changedEnd = last.startedAt.plus(Duration.ofMinutes(minutes))
        require(changedEnd <= originalEndedAt) { "Duration exceeds the original period" }
        return copy(entries = entries.dropLast(1) + last.copy(endedAt = changedEnd))
    }

    fun addActivity(id: UUID = UUID.randomUUID()): PeriodDistributionState {
        require(canAdd) { "No time remains in the original period" }
        val start = entries.last().endedAt
        return copy(
            entries = entries + PeriodDistributionEntry(
                id = id,
                activity = null,
                startedAt = start,
                endedAt = originalEndedAt,
                isOriginal = false,
            )
        )
    }

    fun assignLast(activity: ActivityReference): PeriodDistributionState = copy(
        entries = entries.dropLast(1) + entries.last().copy(activity = activity)
    )

    fun removeLast(): PeriodDistributionState {
        require(entries.size > 1) { "The original activity cannot be removed" }
        val remainingEntries = entries.dropLast(1)
        return copy(
            entries = remainingEntries.dropLast(1) +
                remainingEntries.last().copy(endedAt = originalEndedAt)
        )
    }

    fun toPeriods(): List<DraftActivityPeriod> {
        require(canConfirm) { "Distribution must classify the complete original period" }
        return entries.map { entry ->
            DraftActivityPeriod(
                id = entry.id,
                activity = requireNotNull(entry.activity),
                startedAt = entry.startedAt,
                endedAt = entry.endedAt,
            )
        }
    }

    companion object {
        fun from(period: DraftActivityPeriod): PeriodDistributionState =
            PeriodDistributionState(
                originalPeriodId = period.id,
                originalStartedAt = period.startedAt,
                originalEndedAt = period.endedAt,
                entries = listOf(
                    PeriodDistributionEntry(
                        id = period.id,
                        activity = period.activity,
                        startedAt = period.startedAt,
                        endedAt = period.endedAt,
                        isOriginal = true,
                    )
                ),
            )
    }
}
