package co.edu.unicauca.teachlog.presentation.activityselector

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.presentation.home.HomeState
import java.util.UUID
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivitySelectorSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun expandedSelectorShowsActivitiesAndActionsWithoutDraggingSheet() {
        val activity = ActivityDefinition(
            id = UUID.randomUUID(),
            code = "PLANNING",
            name = "Planeación",
            description = null,
            isActive = true,
        )
        composeRule.setContent {
            MaterialTheme {
                ActivitySelectorSheet(
                    state = HomeState(
                        isInitializing = false,
                        isSelectorOpen = true,
                        activities = listOf(activity),
                        selectedActivity = activity,
                    ),
                    onDismiss = {},
                    onSearchChange = {},
                    onSelect = {},
                    onLoadMore = {},
                    onConfirm = {},
                )
            }
        }

        composeRule.onNodeWithText("Seleccionar actividad").assertIsDisplayed()
        composeRule.onNodeWithText("Planeación").assertIsDisplayed()
        composeRule.onNodeWithText("Iniciar con esta actividad").assertIsDisplayed()
        composeRule.onNodeWithText("Sugerir una actividad").assertIsDisplayed()
    }
}
