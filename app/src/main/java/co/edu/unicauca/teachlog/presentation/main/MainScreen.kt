package co.edu.unicauca.teachlog.presentation.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.annotation.DrawableRes
import co.edu.unicauca.teachlog.R
import co.edu.unicauca.teachlog.presentation.history.HistoryScreen
import co.edu.unicauca.teachlog.presentation.history.HistoryViewModel
import co.edu.unicauca.teachlog.presentation.health.HealthConnectScreen
import co.edu.unicauca.teachlog.presentation.health.HealthConnectViewModel
import co.edu.unicauca.teachlog.presentation.home.HomeScreen
import co.edu.unicauca.teachlog.presentation.navigation.Routes
import co.edu.unicauca.teachlog.presentation.profile.ProfileScreen
import co.edu.unicauca.teachlog.presentation.profile.ProfileViewModel
import co.edu.unicauca.teachlog.presentation.retrospective.RetrospectiveScreen
import co.edu.unicauca.teachlog.presentation.retrospective.RetrospectiveViewModel
import co.edu.unicauca.teachlog.presentation.suggestion.SuggestionScreen
import co.edu.unicauca.teachlog.presentation.suggestion.SuggestionViewModel

private enum class MainDestination(
    val route: String,
    val label: String,
    @param:DrawableRes val iconRes: Int,
) {
    HOME(Routes.HOME, "Inicio", R.drawable.ic_nav_home),
    HISTORY(Routes.HISTORY, "Historial", R.drawable.ic_nav_history),
    PROFILE(Routes.PROFILE, "Perfil", R.drawable.ic_nav_profile),
}

@Composable
fun MainScreen(
    homeViewModel: co.edu.unicauca.teachlog.presentation.home.HomeViewModel,
    retrospectiveViewModel: RetrospectiveViewModel,
    historyViewModel: HistoryViewModel,
    profileViewModel: ProfileViewModel,
    healthConnectViewModel: HealthConnectViewModel,
    suggestionViewModel: SuggestionViewModel,
    onCompleteOnboarding: () -> Unit,
    onLoggedOut: () -> Unit,
    openRetrospective: Boolean = false,
    onRetrospectiveOpened: () -> Unit = {},
) {
    val profileState by profileViewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var routeHistory by rememberSaveable { mutableStateOf(listOf(Routes.HOME)) }
    val selectedRoute = routeHistory.last()
    var isRetrospectiveOpen by rememberSaveable { mutableStateOf(false) }
    var isSuggestionOpen by rememberSaveable { mutableStateOf(false) }
    var isHealthConnectOpen by rememberSaveable { mutableStateOf(false) }
    var confirmationMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openRetrospective) {
        if (openRetrospective) {
            isRetrospectiveOpen = true
            onRetrospectiveOpened()
        }
    }

    LaunchedEffect(confirmationMessage) {
        confirmationMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            confirmationMessage = null
        }
    }

    BackHandler(
        enabled = isHealthConnectOpen || isSuggestionOpen || isRetrospectiveOpen ||
            routeHistory.size > 1,
    ) {
        when {
            isHealthConnectOpen -> isHealthConnectOpen = false
            isSuggestionOpen -> isSuggestionOpen = false
            isRetrospectiveOpen -> isRetrospectiveOpen = false
            routeHistory.size > 1 -> routeHistory = routeHistory.dropLast(1)
        }
    }

    if (isHealthConnectOpen) {
        HealthConnectScreen(
            viewModel = healthConnectViewModel,
            onBack = { isHealthConnectOpen = false },
        )
        return
    }

    if (isSuggestionOpen) {
        SuggestionScreen(suggestionViewModel) { isSuggestionOpen = false }
        return
    }

    if (isRetrospectiveOpen) {
        RetrospectiveScreen(
            retrospectiveViewModel,
            onClose = { isRetrospectiveOpen = false },
            onSaved = {
                isRetrospectiveOpen = false
                routeHistory = listOf(Routes.HOME)
                confirmationMessage = "Registro de actividad pasada guardado"
            },
            onSuggestActivity = { isSuggestionOpen = true },
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                MainDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = selectedRoute == destination.route,
                        onClick = {
                            if (selectedRoute != destination.route) {
                                routeHistory = routeHistory + destination.route
                            }
                        },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (destination == MainDestination.PROFILE &&
                                        profileState.hasSyncAttention
                                    ) {
                                        Badge(
                                            containerColor = if (profileState.hasSyncError) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        )
                                    }
                                }
                            ) {
                                Icon(
                                    painter = painterResource(destination.iconRes),
                                    contentDescription = destination.label,
                                )
                            }
                        },
                        label = { Text(destination.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (selectedRoute) {
                Routes.HISTORY -> HistoryScreen(
                    historyViewModel,
                    onSuggestActivity = { isSuggestionOpen = true },
                )
                Routes.PROFILE -> ProfileScreen(
                    viewModel = profileViewModel,
                    onOpenHealthConnect = { isHealthConnectOpen = true },
                    onLoggedOut = onLoggedOut,
                )
                else -> HomeScreen(
                    homeViewModel,
                    onRegisterPastActivity = { isRetrospectiveOpen = true },
                    onCompleteOnboarding = onCompleteOnboarding,
                    onSuggestActivity = { isSuggestionOpen = true },
                    onSessionSaved = {
                        routeHistory = listOf(Routes.HOME)
                        confirmationMessage = "Sesión guardada"
                    },
                )
            }
        }
    }
}
