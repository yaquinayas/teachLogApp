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
                ),
                onLogout = {},
            )
        }

        composeRule.onNodeWithText("Perfil").assertIsDisplayed()
        composeRule.onNodeWithText("docente@unicauca.edu.co").assertIsDisplayed()
        composeRule.onNodeWithText("Encuesta inicial").assertIsDisplayed()
        composeRule.onNodeWithText("Completada").assertIsDisplayed()
        composeRule.onNodeWithText("Cerrar sesión").assertIsDisplayed()
    }
}
