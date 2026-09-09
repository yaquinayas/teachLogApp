package co.edu.unicauca.teachlog.presentation.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.domain.model.OnboardingStatus
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun profileShowsJwtEmailAndSeparateOnboardingStatus() {
        composeRule.setContent {
            ProfileContent(
                state = ProfileState(
                    email = "docente@unicauca.edu.co",
                    onboardingStatus = OnboardingStatus.COMPLETED,
                    isLoading = false,
                    eventPendingCount = 2,
                    eventLastSuccessfulSyncEpochMillis = 1_787_006_700_000,
                    healthBlockedCount = 1,
                ),
                onLogout = {},
            )
        }

        composeRule.onNodeWithText("Perfil").assertIsDisplayed()
        composeRule.onNodeWithText("docente@unicauca.edu.co").assertIsDisplayed()
        composeRule.onNodeWithText("Encuesta inicial").assertIsDisplayed()
        composeRule.onNodeWithText("Completada").assertIsDisplayed()
        composeRule.onNodeWithText("Sincronización de actividad").assertIsDisplayed()
        composeRule.onNodeWithText("2 pendientes de sincronizar").assertIsDisplayed()
        composeRule.onNodeWithText("Última sincronización:", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("1 requiere revisión").assertIsDisplayed()
        composeRule.onNodeWithText("Cerrar sesión").assertIsDisplayed()
    }
}
