package co.edu.unicauca.teachlog.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.*
import co.edu.unicauca.teachlog.presentation.auth.login.LoginScreen
import co.edu.unicauca.teachlog.presentation.auth.login.LoginViewModel
import co.edu.unicauca.teachlog.presentation.home.HomeScreen

@Composable
fun AppNavGraph(viewModel: LoginViewModel){
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.LOGIN
    ){
        composable(Routes.LOGIN){
            LoginScreen(
                viewModel = viewModel,
                onLoginSuccess = {
                    navController.navigate(Routes.HOME)
                }
            )
        }

        composable(Routes.HOME){
            HomeScreen()
        }
    }
}
