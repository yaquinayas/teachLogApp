package co.edu.unicauca.teachlog.presentation.sessioneditor

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

fun replaceLocalTime(
    original: Instant,
    hour: Int,
    minute: Int,
    zoneId: ZoneId = ZoneId.systemDefault(),
): Instant {
    require(hour in 0..23) { "Hour must be between 0 and 23" }
    require(minute in 0..59) { "Minute must be between 0 and 59" }
    val originalDate = original.atZone(zoneId).toLocalDate()
    return ZonedDateTime.of(originalDate, LocalTime.of(hour, minute), zoneId).toInstant()
}
