package co.edu.unicauca.teachlog.domain.model

import java.time.Duration
import java.time.Instant
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionClassificationTest {
    private val sessionId = UUID.randomUUID()
    private val activity = ActivityReference(UUID.randomUUID(), "Planeación")

    @Test
    fun `session without segments is unclassified`() {
        val result = session().classification()

        assertEquals(ClassificationState.UNCLASSIFIED, result.state)
        assertEquals(Duration.ofHours(2), result.activeDuration)
        assertEquals(Duration.ZERO, result.classifiedDuration)
        assertEquals(1, result.unclassifiedIntervals.size)
    }

    @Test
    fun `session with a gap is partially classified`() {
        val result = session(
            segments = listOf(segment("2026-08-16T13:00:00Z", "2026-08-16T13:40:00Z")),
        ).classification()

        assertEquals(ClassificationState.PARTIALLY_CLASSIFIED, result.state)
        assertEquals(Duration.ofMinutes(40), result.classifiedDuration)
        assertEquals(Duration.ofMinutes(80), result.unclassifiedIntervals.single().duration)
    }

    @Test
    fun `pauses do not require classification`() {
        val result = session(
            pauses = listOf(SessionPause(at("2026-08-16T14:00:00Z"), at("2026-08-16T14:15:00Z"))),
            segments = listOf(
                segment("2026-08-16T13:00:00Z", "2026-08-16T14:00:00Z"),
                segment("2026-08-16T14:15:00Z", "2026-08-16T15:00:00Z"),
            ),
        ).classification()

        assertEquals(ClassificationState.CLASSIFIED, result.state)
        assertEquals(Duration.ofMinutes(105), result.activeDuration)
        assertEquals(result.activeDuration, result.classifiedDuration)
        assertTrue(result.unclassifiedIntervals.isEmpty())
    }

    @Test
    fun `time before first activity remains unclassified`() {
        val result = session(
            segments = listOf(segment("2026-08-16T13:30:00Z", "2026-08-16T15:00:00Z")),
        ).classification()

        assertEquals(ClassificationState.PARTIALLY_CLASSIFIED, result.state)
        assertEquals(
            TimeInterval(at("2026-08-16T13:00:00Z"), at("2026-08-16T13:30:00Z")),
            result.unclassifiedIntervals.single(),
        )
    }

    private fun session(
        segments: List<ActivitySegment> = emptyList(),
        pauses: List<SessionPause> = emptyList(),
    ) = ActivitySession(
        id = sessionId,
        captureMode = CaptureMode.LIVE,
        state = SessionState.COMPLETED,
        startedAt = at("2026-08-16T13:00:00Z"),
        endedAt = at("2026-08-16T15:00:00Z"),
        segments = segments,
        pauses = pauses,
        version = 1,
    )

    private fun segment(startedAt: String, endedAt: String) = ActivitySegment(
        id = UUID.randomUUID(),
        sessionId = sessionId,
        activity = activity,
        startedAt = at(startedAt),
        endedAt = at(endedAt),
    )

    private fun at(value: String): Instant = Instant.parse(value)
}
