package co.edu.unicauca.teachlog.presentation.sessioneditor

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.DraftValidationError
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import java.time.Instant
import java.util.UUID
import org.junit.Rule
import org.junit.Test

class SessionEditorScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun unclassifiedTimeDisablesSave() {
        composeRule.setContent {
            MaterialTheme {
                SessionEditorScreen(
                    draft = draft(activity = null),
                    errors = setOf(DraftValidationError.UNCLASSIFIED_PERIOD),
                    isSaving = false,
                    onSelectActivity = {},
                    onSplit = {},
                    onUpdatePeriod = { _, _, _ -> },
                    onUpdateSessionRange = { _, _ -> },
                    onSave = {},
                    onClose = {},
                )
            }
        }

        composeRule.onNodeWithText("Sin clasificar").assertExists()
        composeRule.onNodeWithText("Clasifica todo el tiempo activo antes de guardar.")
            .assertExists()
        composeRule.onNodeWithText("Guardar cambios").assertIsNotEnabled()
    }

    @Test
    fun classifiedDraftEnablesSaveAndOffersEditorActions() {
        composeRule.setContent {
            MaterialTheme {
                SessionEditorScreen(
                    draft = draft(
                        ActivityReference(UUID.randomUUID(), "Planeación")
                    ),
                    errors = emptySet(),
                    isSaving = false,
                    onSelectActivity = {},
                    onSplit = {},
                    onUpdatePeriod = { _, _, _ -> },
                    onUpdateSessionRange = { _, _ -> },
                    onSave = {},
                    onClose = {},
                )
            }
        }

        composeRule.onNodeWithText("Cambiar actividad").assertExists()
        composeRule.onNodeWithText("Dividir en dos").assertExists()
        composeRule.onNodeWithText("Cambiar inicio de sesión").assertExists()
        composeRule.onNodeWithText("Cambiar fin de sesión").assertExists()
        composeRule.onNodeWithText("Guardar cambios").assertIsEnabled()
    }

    private fun draft(activity: ActivityReference?) = SessionEditDraft(
        sessionId = UUID.randomUUID(),
        startedAt = Instant.parse("2026-08-17T13:00:00Z"),
        endedAt = Instant.parse("2026-08-17T15:00:00Z"),
        periods = listOf(
            DraftActivityPeriod(
                id = UUID.randomUUID(),
                activity = activity,
                startedAt = Instant.parse("2026-08-17T13:00:00Z"),
                endedAt = Instant.parse("2026-08-17T15:00:00Z"),
            )
        ),
        pauses = emptyList(),
    )
}
