package co.edu.unicauca.teachlog.presentation.navigation



import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.*
import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import co.edu.unicauca.teachlog.core.network.ServiceFactory
import co.edu.unicauca.teachlog.data.repository.FormsRepositoryImpl
import co.edu.unicauca.teachlog.domain.usecase.GetTodayFormUseCase
import co.edu.unicauca.teachlog.domain.usecase.SubmitResponseUseCase
import co.edu.unicauca.teachlog.presentation.auth.login.LoginScreen
import co.edu.unicauca.teachlog.presentation.auth.login.LoginViewModel
import co.edu.unicauca.teachlog.presentation.forms.FormScreen
import co.edu.unicauca.teachlog.presentation.forms.FormViewModel
import co.edu.unicauca.teachlog.presentation.home.HomeScreen
import co.edu.unicauca.teachlog.presentation.splash.SplashViewModel
import co.edu.unicauca.teachlog.presentation.splash.SplashScreen
import okhttp3.Route


@Composable
fun AppNavGraph(viewModel: LoginViewModel){
    val navController = rememberNavController()
    val splashViewModel = SplashViewModel(
        TokenDataStore(LocalContext.current)
    )
    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ){


        composable(Routes.SPLASH) {
            SplashScreen()

            androidx.compose.runtime.LaunchedEffect(Unit) {
                splashViewModel.checkSession { isLoggedIn ->
                    if(isLoggedIn){
                        navController.navigate(Routes.HOME){
                            popUpTo(Routes.SPLASH){ inclusive = true }
                        }
                    } else {
                        navController.navigate(Routes.LOGIN){
                            popUpTo(Routes.SPLASH) { inclusive = true }
                        }
                    }
                }
            }
        }

        composable(Routes.LOGIN){
            LoginScreen(
                viewModel = viewModel,
                onLoginSuccess = {
                    navController.navigate(Routes.HOME)
                }
            )
        }

        composable(Routes.HOME){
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
                FormViewModel(getFormUseCase).apply {
                    setSubmitUseCase(submitUseCase)
                }
            }

            FormScreen(viewModel = formViewModel)
        }
    }
}
