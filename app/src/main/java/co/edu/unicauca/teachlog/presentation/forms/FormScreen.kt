package co.edu.unicauca.teachlog.presentation.forms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp

@Composable
fun FormScreen(
    viewModel: FormViewModel,
    onCompleted: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val state by viewModel.state.collectAsState()
    val answers = remember {mutableStateMapOf<String,String>()}

    LaunchedEffect(state) {
        when (state){
            is FormState.SuccessSubmitted -> {
                snackbarHostState.showSnackbar("Formulario enviado")
                onCompleted()
            }
            is FormState.Error -> {
                snackbarHostState.showSnackbar("Error al enviar")
            }
            is FormState.CompletionPending -> {
                snackbarHostState.showSnackbar(
                    (state as FormState.CompletionPending).message,
                )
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

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    elevation = CardDefaults.cardElevation(4.dp)
                ){
                    Column(
                        modifier = Modifier
                            .padding(padding)
                            .padding(16.dp)
                        //si muchos campos
                        //.verticalScroll(rememberScrollState())
                    ) {
                        /*val form = (state as FormState.Success)
                        Text(
                            text = form.title,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )*/
                        components.forEach { component ->
                            when (component.type) {
                                "textfield" -> {
                                    TextField(
                                        value = answers[component.key] ?: "",
                                        onValueChange = { value ->
                                            answers[component.key] = value
                                        },
                                        label = { Text(component.label) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                "select" -> {
                                    var expanded by remember { mutableStateOf(false) }
                                    var selected = answers[component.key] ?: ""
                                    Text(component.label)
                                    OutlinedButton(
                                        onClick = { expanded = true },
                                        modifier = Modifier.fillMaxWidth()
                                        ) {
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
                                    versionId = form.id,
                                    version = form.version,
                                    answers = answers
                                )
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp)
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator()
                            } else {
                                Text("Enviar")
                            }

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

            is FormState.CompletingOnboarding -> {
                Column {
                    CircularProgressIndicator()
                    Text("Confirmando encuesta...")
                }
            }

            is FormState.CompletionPending -> {
                Column {
                    Text((state as FormState.CompletionPending).message)
                    Button(onClick = viewModel::retryOnboardingCompletion) {
                        Text("Reintentar")
                    }
                }
            }

            is FormState.SuccessSubmitted -> {
                Text("Formulario enviado")
            }

            is FormState.Error -> {
                Text("Error")
            }
        }
    }
}
