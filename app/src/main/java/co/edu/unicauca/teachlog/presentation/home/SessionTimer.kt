package co.edu.unicauca.teachlog.presentation.home

import co.edu.unicauca.teachlog.domain.model.ActivitySession
import java.time.Duration
import java.time.Instant

fun activeDurationSeconds(session: ActivitySession, now: Instant): Long =
    session.segments.sumOf { segment ->
        val end = segment.endedAt ?: now
        Duration.between(segment.startedAt, end).seconds.coerceAtLeast(0)
    }

fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3_600
    val minutes = (totalSeconds % 3_600) / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, seconds)
}
