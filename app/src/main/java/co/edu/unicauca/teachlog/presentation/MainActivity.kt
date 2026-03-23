package co.edu.unicauca.teachlog.presentation

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.lifecycleScope
import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import co.edu.unicauca.teachlog.core.network.ApiClient
import co.edu.unicauca.teachlog.core.network.ServiceFactory
import co.edu.unicauca.teachlog.data.remote.dto.LoginRequestDto
import co.edu.unicauca.teachlog.data.repository.AuthRepositoryImpl
import co.edu.unicauca.teachlog.domain.usecase.LoginUseCase
import co.edu.unicauca.teachlog.presentation.auth.login.LoginScreen
import co.edu.unicauca.teachlog.presentation.auth.login.LoginViewModel
import co.edu.unicauca.teachlog.presentation.navigation.AppNavGraph
import co.edu.unicauca.teachlog.ui.theme.TeachLogTheme
import kotlinx.coroutines.launch


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)


        val api = ServiceFactory.authApi
        val tokenStore = TokenDataStore(applicationContext)
        ApiClient.init(tokenStore)
        val repository = AuthRepositoryImpl(api, tokenStore)
        val useCase = LoginUseCase(repository)
        val viewModel = LoginViewModel(useCase)

        setContent {
            AppNavGraph(viewModel)
        }
        /*
        lifecycleScope.launch{
            try{
                val response = api.login(
                    LoginRequestDto(
                        email = "nuevo@gmail.com",
                        password = "password123"
                    )
                )
                Log.d("API", response.toString())
            } catch (e: Exception){
                Log.e("API", e.message ?: "error")
            }
        }*/

    }
}
