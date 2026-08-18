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
import java.time.Instant
import java.util.UUID
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SuggestionScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun formOnlyRequestsNameAndOptionalDescription() {
        composeRule.setContent { content(SuggestionState()) }

        composeRule.onNodeWithText("Sugerir una actividad").assertIsDisplayed()
        composeRule.onNodeWithText("Nombre").assertIsDisplayed()
        composeRule.onNodeWithText("Descripción opcional").assertIsDisplayed()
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
        proposedName = name,
        proposedDescription = null,
        status = status,
        reviewComment = reviewComment,
        createdActivityDefinitionId = null,
        createdAt = Instant.parse("2026-08-17T13:00:00Z"),
        updatedAt = Instant.parse("2026-08-17T13:00:00Z"),
    )
}
