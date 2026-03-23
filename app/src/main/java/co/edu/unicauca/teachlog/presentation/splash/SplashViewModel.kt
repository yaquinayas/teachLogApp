package co.edu.unicauca.teachlog.presentation.splash

import androidx.annotation.CheckResult
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SplashViewModel(
    private val tokenStore: TokenDataStore
): ViewModel() {

    fun checkSession(onResult: (Boolean) -> Unit){
        viewModelScope.launch {
            val token = tokenStore.getToken().first()
            onResult(token != null)
        }
    }

}