package co.edu.unicauca.teachlog.presentation.retrospective

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.pressBack
import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.ActivityTaxonomyReference
import co.edu.unicauca.teachlog.domain.model.AcademicGroup
import co.edu.unicauca.teachlog.domain.model.AcademicPeriod
import co.edu.unicauca.teachlog.domain.model.Course
import co.edu.unicauca.teachlog.domain.model.TeachingContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class RetrospectiveScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun previousActivityIsLockedAndNextStartIsFixed() {
        var removeRequested = false
        val activity = ActivityDefinition(
            id = UUID.randomUUID(),
            code = "PLANNING",
            name = "Planeación",
            description = null,
            isActive = true,
        )
        composeRule.setContent {
            RetrospectiveActivities(
                state = RetrospectiveState(
                    date = LocalDate.parse("2026-09-05"),
                    startTime = LocalTime.parse("08:00"),
                    step = RetrospectiveStep.ACTIVITIES,
                    entries = listOf(
                        RetrospectiveActivityEntry(
                            startedAt = LocalDateTime.parse("2026-09-05T08:00:00"),
                            activity = activity,
                            durationMinutes = "60",
                        ),
                        RetrospectiveActivityEntry(
                            startedAt = LocalDateTime.parse("2026-09-05T09:00:00"),
                        ),
                    ),
                    isLoadingContexts = false,
                ),
                onStartChange = {},
                onSelectActivity = {},
                onDurationChange = {},
                onAdd = {},
                onRemoveCurrent = { removeRequested = true },
                onSave = {},
                onBack = {},
            )
        }

        composeRule.onNodeWithText("Bloqueada").assertIsDisplayed()
        composeRule.onNodeWithText("Duración: 60 min").assertIsDisplayed()
        composeRule.onNodeWithText("Hora inicial: 2026-09-05 09:00 AM").assertIsDisplayed()
        composeRule.onNodeWithText("Seleccionar actividad").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Eliminar actividad actual")
            .assertIsDisplayed()
            .performClick()
        composeRule.runOnIdle { check(removeRequested) }
        composeRule.onNodeWithText("Eliminar actividad actual").assertDoesNotExist()
    }

    @Test
    fun initialTimeButtonOpensTwelveHourClock() {
        composeRule.setContent {
            RetrospectiveActivities(
                state = RetrospectiveState(
                    date = LocalDate.parse("2026-09-05"),
                    startTime = LocalTime.parse("13:30"),
                    step = RetrospectiveStep.ACTIVITIES,
                    entries = listOf(
                        RetrospectiveActivityEntry(
                            startedAt = LocalDateTime.parse("2026-09-05T13:30:00"),
                        )
                    ),
                    isLoadingContexts = false,
                ),
                onStartChange = {},
                onSelectActivity = {},
                onDurationChange = {},
                onAdd = {},
                onRemoveCurrent = {},
                onSave = {},
                onBack = {},
            )
        }

        composeRule.onNodeWithText("Hora inicial: 01:30 PM").performClick()
        composeRule.onNodeWithText("Seleccionar hora inicial").assertIsDisplayed()
        composeRule.onNodeWithText("Aceptar").assertIsDisplayed()
    }

    @Test
    fun cachedActivitiesRemainVisibleWhileRefreshing() {
        val activity = ActivityDefinition(
            id = UUID.randomUUID(),
            code = "PLANNING",
            name = "Planeación",
            description = "Preparación y organización de actividades académicas.",
            isActive = true,
            category = ActivityTaxonomyReference(
                UUID.randomUUID(),
                "CATEGORY_1",
                "Análisis",
                1,
            ),
        )
        composeRule.setContent {
            RetrospectiveActivitySelector(
                state = RetrospectiveState(
                    date = LocalDate.parse("2026-09-05"),
                    startTime = LocalTime.parse("08:00"),
                    activities = listOf(activity),
                    isLoadingContexts = false,
                    isRefreshingActivities = true,
                ),
                onDismiss = {},
                onSearch = {},
                onSelect = {},
                onConfirm = {},
                onSuggestActivity = {},
            )
        }

        composeRule.onNodeWithText("Planeación").assertIsDisplayed()
        composeRule.onAllNodesWithText("Análisis").assertCountEquals(1)
        composeRule.onNodeWithText("Preparación y organización de actividades académicas.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Asignar actividad").assertIsDisplayed()
    }

    @Test
    fun dateButtonOpensCalendar() {
        composeRule.setContent {
            RetrospectiveSetup(
                state = RetrospectiveState(
                    date = LocalDate.parse("2026-09-05"),
                    startTime = LocalTime.parse("08:00"),
                    isLoadingContexts = false,
                ),
                onSelectContext = {},
                onDateChange = {},
                onContinue = {},
                onClose = {},
            )
        }

        composeRule.onNodeWithText("Fecha: 2026-09-05").performClick()
        composeRule.onNodeWithText("Aceptar").assertIsDisplayed()
    }

    @Test
    fun selectedContextHasExplicitSelectedState() {
        val context = teachingContext()
        composeRule.setContent {
            RetrospectiveSetup(
                state = RetrospectiveState(
                    date = LocalDate.parse("2026-09-05"),
                    startTime = LocalTime.parse("08:00"),
                    teachingContexts = listOf(context),
                    selectedTeachingContext = context,
                    isLoadingContexts = false,
                ),
                onSelectContext = {},
                onDateChange = {},
                onContinue = {},
                onClose = {},
            )
        }

        composeRule.onNodeWithText("Cálculo")
            .assertIsDisplayed()
            .assertIsSelected()
        composeRule.onNodeWithText("Grupo A · 2026-2").assertIsDisplayed()
    }

    @Test
    fun retrospectiveDiscardActionIsAvailable() {
        composeRule.setContent {
            RetrospectiveSetup(
                state = RetrospectiveState(
                    date = LocalDate.parse("2026-09-05"),
                    startTime = LocalTime.parse("08:00"),
                    isLoadingContexts = false,
                ),
                onSelectContext = {},
                onDateChange = {},
                onContinue = {},
                onClose = {},
                onDiscard = {},
            )
        }

        composeRule.onNodeWithText("Descartar").assertIsDisplayed()
    }

    @Test
    fun systemBackFromActivitiesReturnsToSetup() {
        val wentBack = AtomicBoolean(false)
        composeRule.setContent {
            RetrospectiveActivities(
                state = RetrospectiveState(
                    date = LocalDate.parse("2026-09-05"),
                    startTime = LocalTime.parse("08:00"),
                    step = RetrospectiveStep.ACTIVITIES,
                    entries = listOf(
                        RetrospectiveActivityEntry(
                            startedAt = LocalDateTime.parse("2026-09-05T08:00:00"),
                        )
                    ),
                    isLoadingContexts = false,
                ),
                onStartChange = {},
                onSelectActivity = {},
                onDurationChange = {},
                onAdd = {},
                onRemoveCurrent = {},
                onSave = {},
                onBack = { wentBack.set(true) },
            )
        }

        pressBack()

        composeRule.runOnIdle { check(wentBack.get()) }
    }

    private fun teachingContext() = TeachingContext(
        id = UUID.randomUUID(),
        period = AcademicPeriod(
            id = UUID.randomUUID(),
            code = "2026-2",
            label = "2026-2",
            startDate = LocalDate.parse("2026-07-01"),
            endDate = LocalDate.parse("2026-12-31"),
        ),
        course = Course(UUID.randomUUID(), "CALC", "Cálculo"),
        group = AcademicGroup(UUID.randomUUID(), "A", "Grupo A"),
    )
}
