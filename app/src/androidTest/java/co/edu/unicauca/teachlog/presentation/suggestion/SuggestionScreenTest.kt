package co.edu.unicauca.teachlog.presentation.suggestion

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.domain.model.ActivitySuggestion
import co.edu.unicauca.teachlog.domain.model.ActivitySuggestionStatus
import co.edu.unicauca.teachlog.domain.model.AcademicGroup
import co.edu.unicauca.teachlog.domain.model.AcademicPeriod
import co.edu.unicauca.teachlog.domain.model.ActivityTaxonomyReference
import co.edu.unicauca.teachlog.domain.model.Course
import co.edu.unicauca.teachlog.domain.model.TeachingContext
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SuggestionScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun formRequiresContextCategoryNameAndOptionalDescription() {
        val context = teachingContext()
        val category = ActivityTaxonomyReference(UUID.randomUUID(), "DESIGN", "Diseño")
        composeRule.setContent {
            content(
                SuggestionState(
                    teachingContexts = listOf(context),
                    selectedTeachingContext = context,
                    categories = listOf(category),
                )
            )
        }

        composeRule.onNodeWithText("Sugerir una actividad").assertIsDisplayed()
        composeRule.onNodeWithText("Nombre").assertIsDisplayed()
        composeRule.onNodeWithText("Descripción opcional").assertIsDisplayed()
        composeRule.onNodeWithText("Seleccionado: Programación I · Grupo A").assertIsDisplayed()
        composeRule.onNodeWithText("Diseño").assertIsDisplayed()
        composeRule.onNodeWithText("Mis sugerencias").assertIsDisplayed()
    }

    @Test
    fun approvedSuggestionIsReadOnlyAndRejectedCommentIsVisible() {
        composeRule.setContent {
            content(
                SuggestionState(
                    mode = SuggestionMode.LIST,
                    suggestions = listOf(
                        suggestion("Actividad aprobada", ActivitySuggestionStatus.APPROVED),
                        suggestion(
                            "Actividad rechazada",
                            ActivitySuggestionStatus.REJECTED,
                            reviewComment = "Ya existe en el catálogo",
                        ),
                    ),
                )
            )
        }

        composeRule.onNodeWithText("Aprobada").assertIsDisplayed()
        composeRule.onNodeWithText("Rechazada").assertIsDisplayed()
        composeRule.onNodeWithText("Comentario: Ya existe en el catálogo").assertIsDisplayed()
        composeRule.onAllNodesWithText("Editar").assertCountEquals(0)
        composeRule.onAllNodesWithText("Eliminar").assertCountEquals(0)
    }

    @Composable
    private fun content(state: SuggestionState) = SuggestionContent(
        state = state,
        onNameChange = {},
        onDescriptionChange = {},
        onSelectContext = {},
        onSelectCategory = {},
        onSubmit = {},
        onOpenForm = {},
        onOpenList = {},
        onEdit = {},
        onDelete = {},
        onLoadMore = {},
        onClose = {},
    )

    private fun suggestion(
        name: String,
        status: ActivitySuggestionStatus,
        reviewComment: String? = null,
    ) = ActivitySuggestion(
        id = UUID.randomUUID(),
        teacherId = UUID.randomUUID(),
        teachingContextId = UUID.randomUUID(),
        category = co.edu.unicauca.teachlog.domain.model.ActivityTaxonomyReference(
            UUID.randomUUID(), "DESIGN", "Diseño"
        ),
        model = co.edu.unicauca.teachlog.domain.model.ActivityTaxonomyReference(
            UUID.randomUUID(), "ADDIE", "ADDIE"
        ),
        proposedName = name,
        proposedDescription = null,
        status = status,
        reviewComment = reviewComment,
        createdActivityDefinitionId = null,
        createdAt = Instant.parse("2026-08-17T13:00:00Z"),
        updatedAt = Instant.parse("2026-08-17T13:00:00Z"),
    )

    private fun teachingContext() = TeachingContext(
        id = UUID.randomUUID(),
        period = AcademicPeriod(
            UUID.randomUUID(),
            "2026A",
            "Primer periodo 2026",
            LocalDate.parse("2026-01-01"),
            LocalDate.parse("2026-12-31"),
        ),
        course = Course(UUID.randomUUID(), "PROG_I", "Programación I"),
        group = AcademicGroup(UUID.randomUUID(), "A", "Grupo A"),
    )
}
