package co.edu.unicauca.teachlog.presentation.sessioneditor

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

    @Test
    fun fixedDistributionModeKeepsSessionRangeAndOffersPeriodDistribution() {
        composeRule.setContent {
            MaterialTheme {
                SessionEditorScreen(
                    draft = draft(ActivityReference(UUID.randomUUID(), "Planeación")),
                    errors = emptySet(),
                    isSaving = false,
                    onSelectActivity = {},
                    onSplit = {},
                    onUpdatePeriod = { _, _, _ -> },
                    onUpdateSessionRange = { _, _ -> },
                    onSave = {},
                    onClose = {},
                    mode = SessionEditorMode.FIXED_DISTRIBUTION,
                )
            }
        }

        composeRule.onNodeWithText("Inicio y fin de sesión fijos").assertExists()
        composeRule.onNodeWithText("Tiempo activo: 2 h 0 min").assertExists()
        composeRule.onNodeWithText("Distribuir este periodo").assertExists()
    }

    @Test
    fun distributionSheetShowsRemainingTimeAndConfirmationActions() {
        val draft = draft(ActivityReference(UUID.randomUUID(), "Planeación"))
        val distribution = PeriodDistributionState.from(draft.periods.single())
            .updateLastDuration(60)
        composeRule.setContent {
            MaterialTheme {
                SessionEditorScreen(
                    draft = draft,
                    errors = emptySet(),
                    isSaving = false,
                    onSelectActivity = {},
                    onSplit = {},
                    onUpdatePeriod = { _, _, _ -> },
                    onUpdateSessionRange = { _, _ -> },
                    onSave = {},
                    onClose = {},
                    mode = SessionEditorMode.FIXED_DISTRIBUTION,
                    periodDistribution = distribution,
                )
            }
        }

        composeRule.onNodeWithText("Distribuir periodo").assertExists()
        composeRule.onNodeWithText("Tiempo restante: 1 h 0 min").assertExists()
        composeRule.onNodeWithText("Duración (minutos)").performClick().assertIsDisplayed()
        composeRule.onNodeWithText("Agregar actividad").assertExists()
        composeRule.onNodeWithText("Confirmar distribución").assertIsNotEnabled()
        composeRule.onNodeWithText("Cancelar").assertExists()
    }

    @Test
    fun addedDistributionActivityUsesTrashIconInsideCard() {
        val draft = draft(ActivityReference(UUID.randomUUID(), "Planeación"))
        val distribution = PeriodDistributionState.from(draft.periods.single())
            .updateLastDuration(60)
            .addActivity()
        var removeRequested = false
        composeRule.setContent {
            MaterialTheme {
                SessionEditorScreen(
                    draft = draft,
                    errors = emptySet(),
                    isSaving = false,
                    onSelectActivity = {},
                    onSplit = {},
                    onUpdatePeriod = { _, _, _ -> },
                    onUpdateSessionRange = { _, _ -> },
                    onSave = {},
                    onClose = {},
                    mode = SessionEditorMode.FIXED_DISTRIBUTION,
                    periodDistribution = distribution,
                    onRemoveDistributionActivity = { removeRequested = true },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Eliminar actividad actual")
            .assertIsDisplayed()
            .performClick()
        composeRule.runOnIdle { check(removeRequested) }
        composeRule.onNodeWithText("Eliminar última actividad").assertDoesNotExist()
    }

    @Test
    fun discardChangesRequiresConfirmation() {
        composeRule.setContent {
            MaterialTheme {
                SessionEditorScreen(
                    draft = draft(ActivityReference(UUID.randomUUID(), "Planeación")),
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

        composeRule.onNodeWithText("Descartar cambios").performClick()

        composeRule.onNodeWithText("Se perderán los cambios realizados. La sesión original se conservará.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Descartar").assertExists()
        composeRule.onNodeWithText("Cancelar").assertExists()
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
