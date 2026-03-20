package co.edu.unicauca.teachlog.presentation.auth.login

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue

import co.edu.unicauca.teachlog.presentation.auth.login.LoginState
import co.edu.unicauca.teachlog.presentation.auth.login.LoginViewModel

@Composable
fun LoginScreen(viewModel: LoginViewModel,
                onLoginSuccess: () -> Unit){

    val state by viewModel.state.collectAsState()

    var email by remember { mutableStateOf("") }
    var password by remember {mutableStateOf("")}

    Column {

        TextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email")}
        )

        TextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") }
        )

        Button (onClick = {
            viewModel.login(email, password)
        }) {
            Text("Login")
        }

        when (state){
            is LoginState.Idle -> {}
            is LoginState.Loading -> CircularProgressIndicator()
            is LoginState.Success ->  onLoginSuccess()
            is LoginState.Error -> Text("Error: ${(state as LoginState.Error).message}")

        }


    }
}