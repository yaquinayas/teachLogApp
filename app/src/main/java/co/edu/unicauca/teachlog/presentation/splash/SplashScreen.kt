package co.edu.unicauca.teachlog.presentation.splash

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun SplashScreen(state: SplashState, onRetry: () -> Unit) {
    when (state) {
        SplashState.Loading,
        SplashState.GoToLogin,
        SplashState.GoToOnboarding,
        SplashState.GoToHome -> CircularProgressIndicator()
        SplashState.Error -> Column {
            Text("No fue posible comprobar el estado de la encuesta")
            Button(onClick = onRetry) {
                Text("Reintentar")
            }
        }
    }
}
