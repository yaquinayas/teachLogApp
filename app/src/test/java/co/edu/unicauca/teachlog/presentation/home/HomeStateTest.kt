package co.edu.unicauca.teachlog.presentation.home

import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.CaptureMode
import co.edu.unicauca.teachlog.domain.model.SessionState
import java.time.Instant
import java.util.UUID
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStateTest {
    @Test
    fun activeSessionRequiresRecoveryAtConfiguredThreshold() {
        val session = activeSession(Instant.parse("2026-08-17T10:00:00Z"))

        assertFalse(requiresSessionRecovery(session, Instant.parse("2026-08-17T13:59:59Z")))
        assertTrue(requiresSessionRecovery(session, Instant.parse("2026-08-17T14:00:00Z")))
    }

    private fun activeSession(startedAt: Instant) = ActivitySession(
        id = UUID.randomUUID(),
        captureMode = CaptureMode.LIVE,
        state = SessionState.STARTED,
        startedAt = startedAt,
        endedAt = null,
        segments = emptyList(),
        pauses = emptyList(),
        version = null,
    )
}
