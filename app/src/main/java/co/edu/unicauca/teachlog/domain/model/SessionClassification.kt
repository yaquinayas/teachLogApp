package co.edu.unicauca.teachlog.domain.model

import java.time.Duration
import java.time.Instant

data class TimeInterval(
    val startedAt: Instant,
    val endedAt: Instant,
) {
    init {
        require(startedAt < endedAt) { "Interval start must be before interval end" }
    }

    val duration: Duration
        get() = Duration.between(startedAt, endedAt)
}

data class SessionClassification(
    val state: ClassificationState,
    val activeDuration: Duration,
    val classifiedDuration: Duration,
    val unclassifiedIntervals: List<TimeInterval>,
)

fun ActivitySession.classification(): SessionClassification {
    val sessionEnd = requireNotNull(endedAt) {
        "Classification requires a session end"
    }
    require(startedAt < sessionEnd) { "Session start must be before session end" }

    val sessionInterval = TimeInterval(startedAt, sessionEnd)
    val pauseIntervals = pauses.mapNotNull { pause ->
        pause.endedAt?.let { TimeInterval(pause.startedAt, it) }
    }.normalizedWithin(sessionInterval)
    val activeIntervals = listOf(sessionInterval).subtract(pauseIntervals)

    val classifiedIntervals = segments.mapNotNull { segment ->
        segment.endedAt?.let { TimeInterval(segment.startedAt, it) }
    }.normalizedWithin(sessionInterval).intersect(activeIntervals)

    val unclassifiedIntervals = activeIntervals.subtract(classifiedIntervals)
    val activeDuration = activeIntervals.totalDuration()
    val classifiedDuration = classifiedIntervals.totalDuration()
    val state = when {
        classifiedDuration.isZero -> ClassificationState.UNCLASSIFIED
        unclassifiedIntervals.isEmpty() -> ClassificationState.CLASSIFIED
        else -> ClassificationState.PARTIALLY_CLASSIFIED
    }

    return SessionClassification(
        state = state,
        activeDuration = activeDuration,
        classifiedDuration = classifiedDuration,
        unclassifiedIntervals = unclassifiedIntervals,
    )
}

private fun List<TimeInterval>.normalizedWithin(bounds: TimeInterval): List<TimeInterval> =
    mapNotNull { interval ->
        val start = maxOf(interval.startedAt, bounds.startedAt)
        val end = minOf(interval.endedAt, bounds.endedAt)
        if (start < end) TimeInterval(start, end) else null
    }.sortedBy(TimeInterval::startedAt).fold(emptyList()) { result, interval ->
        val previous = result.lastOrNull()
        if (previous == null || previous.endedAt < interval.startedAt) {
            result + interval
        } else {
            result.dropLast(1) + TimeInterval(previous.startedAt, maxOf(previous.endedAt, interval.endedAt))
        }
    }

private fun List<TimeInterval>.subtract(excluded: List<TimeInterval>): List<TimeInterval> =
    fold(emptyList()) { result, source ->
        result + excluded.fold(listOf(source)) { remaining, exclusion ->
            remaining.flatMap { interval -> interval.subtract(exclusion) }
        }
    }

private fun TimeInterval.subtract(excluded: TimeInterval): List<TimeInterval> {
    if (excluded.endedAt <= startedAt || excluded.startedAt >= endedAt) return listOf(this)

    return buildList {
        if (startedAt < excluded.startedAt) {
            add(TimeInterval(startedAt, minOf(endedAt, excluded.startedAt)))
        }
        if (excluded.endedAt < endedAt) {
            add(TimeInterval(maxOf(startedAt, excluded.endedAt), endedAt))
        }
    }
}

private fun List<TimeInterval>.intersect(other: List<TimeInterval>): List<TimeInterval> =
    flatMap { first ->
        other.mapNotNull { second ->
            val start = maxOf(first.startedAt, second.startedAt)
            val end = minOf(first.endedAt, second.endedAt)
            if (start < end) TimeInterval(start, end) else null
        }
    }.sortedBy(TimeInterval::startedAt)

private fun List<TimeInterval>.totalDuration(): Duration =
    fold(Duration.ZERO) { total, interval -> total.plus(interval.duration) }
