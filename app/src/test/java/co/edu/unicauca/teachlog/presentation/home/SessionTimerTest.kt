package co.edu.unicauca.teachlog.presentation.home

import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.ActivitySegment
import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.CaptureMode
import co.edu.unicauca.teachlog.domain.model.SessionPause
import co.edu.unicauca.teachlog.domain.model.SessionState
import java.time.Instant
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionTimerTest {
    @Test
    fun durationIsDerivedFromSegmentsAndExcludesPause() {
        val sessionId = UUID.randomUUID()
        val activity = ActivityReference(UUID.randomUUID(), "Planeación")
        val session = ActivitySession(
            id = sessionId,
            captureMode = CaptureMode.LIVE,
            state = SessionState.STARTED,
            startedAt = Instant.parse("2026-08-17T13:00:00Z"),
            endedAt = null,
            segments = listOf(
                ActivitySegment(
                    UUID.randomUUID(),
                    sessionId,
                    activity,
                    Instant.parse("2026-08-17T13:00:00Z"),
                    Instant.parse("2026-08-17T14:00:00Z"),
                ),
                ActivitySegment(
                    UUID.randomUUID(),
                    sessionId,
                    activity,
                    Instant.parse("2026-08-17T14:15:00Z"),
                    null,
                ),
            ),
            pauses = listOf(
                SessionPause(
                    Instant.parse("2026-08-17T14:00:00Z"),
                    Instant.parse("2026-08-17T14:15:00Z"),
                )
            ),
            version = null,
        )

        val seconds = activeDurationSeconds(session, Instant.parse("2026-08-17T15:00:00Z"))

        assertEquals(6_300, seconds)
        assertEquals("01:45:00", formatDuration(seconds))
    }

    @Test
    fun pausedSessionDoesNotAdvanceAfterLastSegmentEnd() {
        val sessionId = UUID.randomUUID()
        val session = ActivitySession(
            id = sessionId,
            captureMode = CaptureMode.LIVE,
            state = SessionState.PAUSED,
            startedAt = Instant.parse("2026-08-17T13:00:00Z"),
            endedAt = null,
            segments = listOf(
                ActivitySegment(
                    UUID.randomUUID(),
                    sessionId,
                    ActivityReference(UUID.randomUUID(), "Planeación"),
                    Instant.parse("2026-08-17T13:00:00Z"),
                    Instant.parse("2026-08-17T14:00:00Z"),
                )
            ),
            pauses = emptyList(),
            version = null,
        )

        assertEquals(3_600, activeDurationSeconds(session, Instant.parse("2026-08-17T18:00:00Z")))
    }
}
