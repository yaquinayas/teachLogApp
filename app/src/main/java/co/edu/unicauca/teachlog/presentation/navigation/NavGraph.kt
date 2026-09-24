package co.edu.unicauca.teachlog.presentation.navigation



import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.*
import co.edu.unicauca.teachlog.core.auth.JwtClaimsReader
import co.edu.unicauca.teachlog.core.datastore.OnboardingDataStore
import co.edu.unicauca.teachlog.core.datastore.HealthConnectDataStore
import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import co.edu.unicauca.teachlog.core.datastore.ReminderDataStore
import co.edu.unicauca.teachlog.core.network.ServiceFactory
import co.edu.unicauca.teachlog.data.repository.FormsRepositoryImpl
import co.edu.unicauca.teachlog.data.local.DatabaseFactory
import co.edu.unicauca.teachlog.data.repository.ActivityDefinitionRepositoryImpl
import co.edu.unicauca.teachlog.data.repository.ActiveSessionRecoveryRepositoryImpl
import co.edu.unicauca.teachlog.data.repository.ActivitySessionRepositoryImpl
import co.edu.unicauca.teachlog.data.repository.EventSyncRepositoryImpl
import co.edu.unicauca.teachlog.data.repository.SessionEditDraftRepositoryImpl
import co.edu.unicauca.teachlog.data.repository.RetrospectiveDraftRepositoryImpl
import co.edu.unicauca.teachlog.data.repository.SessionHistoryRepositoryImpl
import co.edu.unicauca.teachlog.data.sync.WorkManagerEventSyncScheduler
import co.edu.unicauca.teachlog.data.sync.WorkManagerHealthSyncScheduler
import co.edu.unicauca.teachlog.data.reminder.WorkManagerDailyReminderScheduler
import co.edu.unicauca.teachlog.data.repository.OnboardingRepositoryImpl
import co.edu.unicauca.teachlog.domain.usecase.CompleteOnboardingUseCase
import co.edu.unicauca.teachlog.domain.usecase.GetTodayFormUseCase
import co.edu.unicauca.teachlog.domain.usecase.GetOnboardingStatusUseCase
import co.edu.unicauca.teachlog.domain.usecase.MarkOnboardingFormSubmittedUseCase
import co.edu.unicauca.teachlog.domain.usecase.SubmitResponseUseCase
import co.edu.unicauca.teachlog.presentation.auth.login.LoginScreen
import co.edu.unicauca.teachlog.presentation.auth.login.LoginViewModel
import co.edu.unicauca.teachlog.presentation.forms.FormScreen
import co.edu.unicauca.teachlog.presentation.forms.FormViewModel
import co.edu.unicauca.teachlog.presentation.main.MainScreen
import co.edu.unicauca.teachlog.presentation.home.HomeViewModel
import co.edu.unicauca.teachlog.presentation.splash.SplashViewModel
import co.edu.unicauca.teachlog.presentation.splash.SplashScreen
import co.edu.unicauca.teachlog.presentation.splash.SplashState
import co.edu.unicauca.teachlog.presentation.retrospective.RetrospectiveViewModel
import co.edu.unicauca.teachlog.presentation.history.HistoryViewModel
import co.edu.unicauca.teachlog.presentation.profile.ProfileViewModel
import co.edu.unicauca.teachlog.presentation.suggestion.SuggestionViewModel
import co.edu.unicauca.teachlog.data.repository.ActivitySuggestionRepositoryImpl
import co.edu.unicauca.teachlog.data.repository.TeachingContextRepositoryImpl
import co.edu.unicauca.teachlog.data.repository.HealthConnectRepositoryImpl
import co.edu.unicauca.teachlog.data.repository.HealthSyncStatusRepositoryImpl
import co.edu.unicauca.teachlog.presentation.health.HealthConnectViewModel


@Composable
fun AppNavGraph(
    viewModel: LoginViewModel,
    openRetrospective: Boolean = false,
    onRetrospectiveOpened: () -> Unit = {},
){
    val navController = rememberNavController()
    val context = LocalContext.current.applicationContext
    val tokenStore = remember { TokenDataStore(context) }
    val onboardingRepository = remember {
        OnboardingRepositoryImpl(
            api = ServiceFactory.provideOnboardingApi(),
            tokenStore = tokenStore,
            onboardingStore = OnboardingDataStore(context),
            claimsReader = JwtClaimsReader(),
        )
    }
    val getOnboardingStatus = remember { GetOnboardingStatusUseCase(onboardingRepository) }
    val completeOnboarding = remember { CompleteOnboardingUseCase(onboardingRepository) }
    val markFormSubmitted = remember {
        MarkOnboardingFormSubmittedUseCase(onboardingRepository)
    }
    val splashViewModel = remember {
        SplashViewModel(tokenStore, getOnboardingStatus)
    }
    val database = remember { DatabaseFactory.create(context) }
    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ){


        composable(Routes.SPLASH) {
            val state by splashViewModel.state.collectAsState()
            SplashScreen(
                state = state,
                onRetry = splashViewModel::checkSession,
            )

            LaunchedEffect(Unit) {
                splashViewModel.checkSession()
            }
            LaunchedEffect(state) {
                val destination = when (state) {
                    SplashState.GoToLogin -> Routes.LOGIN
                    SplashState.GoToOnboarding -> Routes.ONBOARDING
                    SplashState.GoToHome -> Routes.HOME
                    SplashState.Loading,
                    SplashState.Error -> null
                }
                if (destination != null) {
                    navController.navigate(destination) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            }
        }

        composable(Routes.LOGIN){
            LoginScreen(
                viewModel = viewModel,
                onLoginSuccess = {
                    viewModel.consumeLoginSuccess()
                    navController.navigate(Routes.SPLASH) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.ONBOARDING){
            val repository = remember {FormsRepositoryImpl(
                ServiceFactory.provideFormsApi()
            )}
            val getFormUseCase = remember {
                GetTodayFormUseCase(repository)
            }
            val submitUseCase = remember {
                SubmitResponseUseCase(repository)
            }

            val formViewModel = remember {
                FormViewModel(
                    useCase = getFormUseCase,
                    submitUseCase = submitUseCase,
                    markFormSubmittedUseCase = markFormSubmitted,
                    completeOnboardingUseCase = completeOnboarding,
                )
            }

            FormScreen(
                viewModel = formViewModel,
                onCompleted = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.HOME){
            val activityRepository = remember {
                ActivityDefinitionRepositoryImpl(
                    database = database,
                    api = ServiceFactory.provideActivityDefinitionsApi(),
                )
            }
            val homeViewModel = remember {
                HomeViewModel(
                    activityRepository = activityRepository,
                    sessionRepository = ActivitySessionRepositoryImpl(database),
                    activeSessionRecoveryRepository = ActiveSessionRecoveryRepositoryImpl(
                        database = database,
                        api = ServiceFactory.provideActivitySessionsApi(),
                    ),
                    eventSyncRepository = EventSyncRepositoryImpl(
                        database = database,
                        api = ServiceFactory.provideTrackingEventsApi(),
                    ),
                    eventSyncScheduler = WorkManagerEventSyncScheduler(context),
                    sessionEditDraftRepository = SessionEditDraftRepositoryImpl(
                        database = database,
                        activitySessionsApi = ServiceFactory.provideActivitySessionsApi(),
                    ),
                    teachingContextRepository = TeachingContextRepositoryImpl(
                        database = database,
                        api = ServiceFactory.provideTeachingContextsApi(),
                    ),
                    observeEventSyncStates = database.pendingEventDao()::observeSyncStates,
                    teacherIdProvider = {
                        tokenStore.getTokenOnce()?.let(JwtClaimsReader()::subject)
                    },
                    onboardingStatusProvider = getOnboardingStatus::invoke,
                )
            }
            val retrospectiveViewModel = remember {
                RetrospectiveViewModel(
                    repository = RetrospectiveDraftRepositoryImpl(
                        database = database,
                        activitySessionsApi = ServiceFactory.provideActivitySessionsApi(),
                    ),
                    activityRepository = activityRepository,
                    teachingContextRepository = TeachingContextRepositoryImpl(
                        database = database,
                        api = ServiceFactory.provideTeachingContextsApi(),
                    ),
                    eventSyncScheduler = WorkManagerEventSyncScheduler(context),
                    teacherIdProvider = {
                        tokenStore.getTokenOnce()?.let(JwtClaimsReader()::subject)
                    },
                )
            }
            val historyViewModel = remember {
                HistoryViewModel(
                    repository = SessionHistoryRepositoryImpl(
                        database = database,
                        api = ServiceFactory.provideActivitySessionsApi(),
                    ),
                    editRepository = SessionEditDraftRepositoryImpl(
                        database = database,
                        activitySessionsApi = ServiceFactory.provideActivitySessionsApi(),
                    ),
                    activityRepository = activityRepository,
                    eventSyncScheduler = WorkManagerEventSyncScheduler(context),
                    teacherIdProvider = {
                        tokenStore.getTokenOnce()?.let(JwtClaimsReader()::subject)
                    },
                )
            }
            val profileViewModel = remember {
                ProfileViewModel(
                    tokenProvider = tokenStore::getTokenOnce,
                    clearCredentials = tokenStore::clearToken,
                    onboardingStatusProvider = getOnboardingStatus::invoke,
                    eventSyncRepository = EventSyncRepositoryImpl(
                        database = database,
                        api = ServiceFactory.provideTrackingEventsApi(),
                    ),
                    healthSyncStatusRepository = HealthSyncStatusRepositoryImpl(database),
                    eventSyncScheduler = WorkManagerEventSyncScheduler(context),
                    healthSyncScheduler = WorkManagerHealthSyncScheduler(context),
                    reminderDataStore = ReminderDataStore(context),
                    reminderScheduler = WorkManagerDailyReminderScheduler(context),
                )
            }
            val healthConnectViewModel = remember {
                HealthConnectViewModel(
                    teacherIdProvider = {
                        tokenStore.getTokenOnce()?.let(JwtClaimsReader()::subject)
                    },
                    repository = HealthConnectRepositoryImpl(context),
                    dataStore = HealthConnectDataStore(context),
                    syncScheduler = WorkManagerHealthSyncScheduler(context),
                    syncStatusRepository = HealthSyncStatusRepositoryImpl(database),
                )
            }
            val suggestionViewModel = remember {
                SuggestionViewModel(
                    repository = ActivitySuggestionRepositoryImpl(
                        ServiceFactory.provideActivitySuggestionsApi()
                    ),
                    teachingContextRepository = TeachingContextRepositoryImpl(
                        database = database,
                        api = ServiceFactory.provideTeachingContextsApi(),
                    ),
                    activityRepository = activityRepository,
                    teacherIdProvider = {
                        tokenStore.getTokenOnce()?.let(JwtClaimsReader()::subject)
                    },
                )
            }
            MainScreen(
                homeViewModel,
                retrospectiveViewModel,
                historyViewModel,
                profileViewModel,
                healthConnectViewModel,
                suggestionViewModel,
                onCompleteOnboarding = { navController.navigate(Routes.ONBOARDING) },
                openRetrospective = openRetrospective,
                onRetrospectiveOpened = onRetrospectiveOpened,
                onLoggedOut = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.HOME) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}
