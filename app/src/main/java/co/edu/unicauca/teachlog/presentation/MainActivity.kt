package co.edu.unicauca.teachlog.presentation

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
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
    private val openRetrospective = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)
        openRetrospective.value = intent.getBooleanExtra(EXTRA_OPEN_RETROSPECTIVE, false)
        enableEdgeToEdge()



        val tokenStore = TokenDataStore(applicationContext)

        ApiClient.init(tokenStore)
        val authApi = ServiceFactory.provideAuthApi()
        val formsApi = ServiceFactory.provideFormsApi()
        val repository = AuthRepositoryImpl(authApi, tokenStore)
        val useCase = LoginUseCase(repository)
        val viewModel = LoginViewModel(useCase)

        setContent {
            TeachLogTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AppNavGraph(
                        viewModel = viewModel,
                        openRetrospective = openRetrospective.value,
                        onRetrospectiveOpened = { openRetrospective.value = false },
                    )
                }
            }
        }


    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        openRetrospective.value = intent.getBooleanExtra(EXTRA_OPEN_RETROSPECTIVE, false)
    }

    companion object {
        const val EXTRA_OPEN_RETROSPECTIVE = "open_retrospective"
    }
}
