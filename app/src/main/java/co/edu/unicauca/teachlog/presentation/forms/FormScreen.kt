package co.edu.unicauca.teachlog.presentation.forms

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

@Composable
fun FormScreen (viewModel: FormViewModel) {
    val state by viewModel.state.collectAsState()

    when (state) {

        is FormState.Loading -> {
            CircularProgressIndicator()
        }

        is FormState.Success -> {
            val form = (state as FormState.Success).form
            val components = form.structure.components

            Column {

                components.forEach { component ->
                    when (component.type) {
                        "textfield" -> {
                            TextField(
                                value = "",
                                onValueChange = {},
                                label = {Text(component.label)}
                            )
                        }
                        "select" -> {
                            Text(component.label)
                            component.data?.values?.forEach { option ->
                                Text("- ${option.label}")
                            }
                        }
                    }
                }
            }
        }

        is FormState.Error -> {
            Text("Error")
        }
    }

}