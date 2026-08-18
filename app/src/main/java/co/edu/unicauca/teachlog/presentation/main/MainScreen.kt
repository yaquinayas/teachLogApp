package co.edu.unicauca.teachlog.presentation.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import co.edu.unicauca.teachlog.presentation.history.HistoryScreen
import co.edu.unicauca.teachlog.presentation.history.HistoryViewModel
import co.edu.unicauca.teachlog.presentation.home.HomeScreen
import co.edu.unicauca.teachlog.presentation.navigation.Routes
import co.edu.unicauca.teachlog.presentation.profile.ProfileScreen
import co.edu.unicauca.teachlog.presentation.profile.ProfileViewModel
import co.edu.unicauca.teachlog.presentation.retrospective.RetrospectiveScreen
import co.edu.unicauca.teachlog.presentation.retrospective.RetrospectiveViewModel

private enum class MainDestination(
    val route: String,
    val label: String,
    val shortLabel: String,
) {
    HOME(Routes.HOME, "Inicio", "I"),
    HISTORY(Routes.HISTORY, "Historial", "H"),
    PROFILE(Routes.PROFILE, "Perfil", "P"),
}

@Composable
fun MainScreen(
    homeViewModel: co.edu.unicauca.teachlog.presentation.home.HomeViewModel,
    retrospectiveViewModel: RetrospectiveViewModel,
    historyViewModel: HistoryViewModel,
    profileViewModel: ProfileViewModel,
    onCompleteOnboarding: () -> Unit,
    onLoggedOut: () -> Unit,
) {
    var selectedRoute by rememberSaveable { mutableStateOf(Routes.HOME) }
    var isRetrospectiveOpen by rememberSaveable { mutableStateOf(false) }

    if (isRetrospectiveOpen) {
        RetrospectiveScreen(retrospectiveViewModel) { isRetrospectiveOpen = false }
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                MainDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = selectedRoute == destination.route,
                        onClick = { selectedRoute = destination.route },
                        icon = { Text(destination.shortLabel) },
                        label = { Text(destination.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (selectedRoute) {
                Routes.HISTORY -> HistoryScreen(historyViewModel)
                Routes.PROFILE -> ProfileScreen(profileViewModel, onLoggedOut)
                else -> HomeScreen(
                    homeViewModel,
                    onRegisterPastActivity = { isRetrospectiveOpen = true },
                    onCompleteOnboarding = onCompleteOnboarding,
                )
            }
        }
    }
}
