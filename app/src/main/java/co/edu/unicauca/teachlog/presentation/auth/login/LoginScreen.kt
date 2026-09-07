package co.edu.unicauca.teachlog.presentation.auth.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions

import co.edu.unicauca.teachlog.presentation.auth.login.LoginState
import co.edu.unicauca.teachlog.presentation.auth.login.LoginViewModel

@Composable
fun LoginScreen(viewModel: LoginViewModel,
                onLoginSuccess: () -> Unit){

    val state by viewModel.state.collectAsState()

    var email by remember { mutableStateOf("") }
    var password by remember {mutableStateOf("")}
    var passwordVisible by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(state) {
        when (val currentState = state) {
            is LoginState.Success -> onLoginSuccess()
            is LoginState.Error -> {
                if (currentState.type == LoginErrorType.INVALID_CREDENTIALS) {
                    password = ""
                }
                val message = when (currentState.type) {
                    LoginErrorType.INVALID_CREDENTIALS -> "Usuario o contraseña incorrecta"
                    LoginErrorType.NO_CONNECTION -> "Sin conexión a Internet"
                    LoginErrorType.SERVICE_UNAVAILABLE -> "Servicio no disponible"
                }
                snackbarHostState.showSnackbar(message)
                viewModel.consumeError()
            }
            else -> Unit
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { contentPadding ->
      Column (
        modifier = Modifier.fillMaxSize().padding(contentPadding).padding(24.dp),
        verticalArrangement = Arrangement.Center,
      ) {
        Text(
            text = "TeachLog",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(24.dp))

        TextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email")},
            modifier = Modifier.fillMaxWidth()
        )

        TextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                TextButton(onClick = { passwordVisible = !passwordVisible }) {
                    Text(if (passwordVisible) "Ocultar" else "Mostrar")
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button (onClick = {
            focusManager.clearFocus()
            keyboardController?.hide()
            viewModel.login(email, password)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Login")
        }

        when (state){
            is LoginState.Idle -> {}
            is LoginState.Loading -> CircularProgressIndicator()
            is LoginState.Success -> {}
            is LoginState.Error -> {}

        }
      }
    }
}
