package co.edu.unicauca.teachlog.presentation.history

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.pressBack
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.ActivitySegment
import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.CaptureMode
import co.edu.unicauca.teachlog.domain.model.SessionState
import co.edu.unicauca.teachlog.domain.model.SessionSyncState
import java.time.Instant
import java.util.UUID
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class HistoryScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun historyShowsSummaryClassificationSyncStateAndPagination() {
        val session = completedSession()
        composeRule.setContent {
            HistoryContent(
                state = HistoryState(
                    sessions = listOf(session),
                    syncStates = mapOf(session.id to SessionSyncState.PENDING),
                    isLoading = false,
                    isRefreshing = true,
                    hasMore = true,
                ),
                onRetry = {},
                onLoadMore = {},
            )
        }

        composeRule.onNodeWithText("Historial").assertIsDisplayed()
        composeRule.onNodeWithText("Planeación").assertIsDisplayed()
        composeRule.onNodeWithText("Sin clasificar: 0 h 30 min").assertIsDisplayed()
        composeRule.onNodeWithText("Pendiente de sincronizar").assertIsDisplayed()
        composeRule.onNodeWithText("Cargar más").assertIsDisplayed()
    }

    @Test
    fun detailShowsDistributionAndCompleteActionForUnclassifiedTime() {
        val session = completedSession()
        composeRule.setContent {
            SessionDetailContent(
                session = session,
                syncState = SessionSyncState.SYNCED,
                isLoading = false,
                message = null,
                onEdit = {},
                onClose = {},
            )
        }

        composeRule.onNodeWithText("Detalle de sesión").assertIsDisplayed()
        composeRule.onNodeWithText("Planeación").assertIsDisplayed()
        composeRule.onNodeWithText("Tiempo sin clasificar: 0 h 30 min").assertIsDisplayed()
        composeRule.onNodeWithText("Sin clasificar").assertIsDisplayed()
        composeRule.onNodeWithText("Completar").assertIsDisplayed()
        composeRule.onNodeWithText("Sincronizado").assertIsDisplayed()
    }

    @Test
    fun systemBackFromDetailReturnsToHistory() {
        val closed = AtomicBoolean(false)
        composeRule.setContent {
            SessionDetailContent(
                session = completedSession(),
                syncState = SessionSyncState.SYNCED,
                isLoading = false,
                message = null,
                onEdit = {},
                onClose = { closed.set(true) },
            )
        }

        pressBack()

        composeRule.runOnIdle { check(closed.get()) }
    }

    private fun completedSession(): ActivitySession {
        val sessionId = UUID.randomUUID()
        val activityId = UUID.randomUUID()
        return ActivitySession(
            id = sessionId,
            captureMode = CaptureMode.LIVE,
            state = SessionState.COMPLETED,
            startedAt = Instant.parse("2026-08-17T13:00:00Z"),
            endedAt = Instant.parse("2026-08-17T14:00:00Z"),
            segments = listOf(
                ActivitySegment(
                    id = UUID.randomUUID(),
                    sessionId = sessionId,
                    activity = ActivityReference(activityId, "Planeación"),
                    startedAt = Instant.parse("2026-08-17T13:00:00Z"),
                    endedAt = Instant.parse("2026-08-17T13:30:00Z"),
                )
            ),
            pauses = emptyList(),
            version = 1,
        )
    }
}
