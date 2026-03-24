package co.edu.unicauca.teachlog.presentation.forms

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*

@Composable
fun FormScreen (viewModel: FormViewModel) {
    val snackbarHostState = remember { SnackbarHostState() }
    val state by viewModel.state.collectAsState()
    val answers = remember {mutableStateMapOf<String,String>()}

    LaunchedEffect(state) {
        when (state){
            is FormState.SuccessSubmitted -> {
                snackbarHostState.showSnackbar("Formulario enviado")
            }
            is FormState.Error -> {
                snackbarHostState.showSnackbar("Error al enviar")
            }
            else -> {}
        }
    }

    Scaffold (
        snackbarHost = {SnackbarHost(snackbarHostState)}
    ) { padding ->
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
                                    value = answers[component.key] ?: "",
                                    onValueChange = { value ->
                                        answers[component.key] = value
                                    },
                                    label = { Text(component.label) }
                                )
                            }

                            "select" -> {
                                var expanded by remember { mutableStateOf(false) }
                                var selected = answers[component.key] ?: ""
                                Text(component.label)
                                Button(onClick = { expanded = true }) {
                                    Text(selected.ifEmpty { "Seleccionar" })
                                }
                                DropdownMenu(
                                    expanded = expanded,
                                    onDismissRequest = { expanded = false }
                                ) {
                                    component.data?.values?.forEach { option ->

                                        DropdownMenuItem(
                                            text = { Text(option.label) },
                                            onClick = {
                                                answers[component.key] = option.value
                                                expanded = false
                                            }
                                        )
                                    }
                                }

                            }
                        }
                    }
                    val isSubmitting = state is FormState.Submitting
                    Button(
                        onClick = {
                            val form = (state as FormState.Success).form

                            viewModel.submitForm(
                                formId = form.form_id,
                                version = form.version,
                                answers = answers
                            )
                        },
                        enabled = !isSubmitting
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator()
                        } else {
                            Text("Enviar")
                        }

                    }
                }
            }

            is FormState.Submitting -> {
                Column {
                    CircularProgressIndicator()
                    Text("Enviando...")
                }
            }

            is FormState.SuccessSubmitted -> {
                Text("Formulario enviado")
            }

            is FormState.Error -> {
                Text("Error")
            }
            else -> {}
        }
    }
}