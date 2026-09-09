package co.edu.unicauca.teachlog.presentation.suggestion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import co.edu.unicauca.teachlog.domain.model.ActivitySuggestion
import co.edu.unicauca.teachlog.domain.model.ActivitySuggestionStatus

@Composable
fun SuggestionScreen(
    viewModel: SuggestionViewModel,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    SuggestionContent(
        state = state,
        onNameChange = viewModel::updateName,
        onDescriptionChange = viewModel::updateDescription,
        onSelectContext = viewModel::selectTeachingContext,
        onSelectCategory = viewModel::selectCategory,
        onSubmit = viewModel::submit,
        onOpenForm = viewModel::openForm,
        onOpenList = viewModel::openList,
        onEdit = viewModel::edit,
        onDelete = viewModel::delete,
        onLoadMore = viewModel::loadMore,
        onClose = onClose,
    )
}

@Composable
fun SuggestionContent(
    state: SuggestionState,
    onNameChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onSelectContext: (co.edu.unicauca.teachlog.domain.model.TeachingContext) -> Unit,
    onSelectCategory: (co.edu.unicauca.teachlog.domain.model.ActivityTaxonomyReference) -> Unit,
    onSubmit: () -> Unit,
    onOpenForm: () -> Unit,
    onOpenList: () -> Unit,
    onEdit: (ActivitySuggestion) -> Unit,
    onDelete: (ActivitySuggestion) -> Unit,
    onLoadMore: () -> Unit,
    onClose: () -> Unit,
) {
    var pendingDelete by remember { mutableStateOf<ActivitySuggestion?>(null) }
    val formScrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val descriptionFocusRequester = remember { FocusRequester() }
    if (state.mode == SuggestionMode.FORM) {
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(formScrollState)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (state.editingId == null) "Sugerir una actividad" else "Editar sugerencia",
                style = MaterialTheme.typography.headlineSmall,
            )
            if (state.editingId == null) {
                Text("Contexto académico", style = MaterialTheme.typography.titleMedium)
                state.teachingContexts.forEach { context ->
                    OutlinedButton(
                        onClick = { onSelectContext(context) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val selected = if (state.selectedTeachingContext?.id == context.id) {
                            "Seleccionado: "
                        } else ""
                        Text("$selected${context.course.name} · ${context.group.name}")
                    }
                }
                if (state.selectedTeachingContext != null) {
                    Text("Categoría", style = MaterialTheme.typography.titleMedium)
                    state.categories.forEach { category ->
                        OutlinedButton(
                            onClick = { onSelectCategory(category) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val selected = if (state.selectedCategory?.id == category.id) {
                                "Seleccionada: "
                            } else ""
                            Text("$selected${category.name}")
                        }
                    }
                }
            }
            OutlinedTextField(
                value = state.name,
                onValueChange = onNameChange,
                label = { Text("Nombre") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(
                    onNext = { descriptionFocusRequester.requestFocus() },
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.description,
                onValueChange = onDescriptionChange,
                label = { Text("Descripción opcional") },
                minLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }),
                modifier = Modifier.fillMaxWidth().focusRequester(descriptionFocusRequester),
            )
            Button(
                onClick = onSubmit,
                enabled = state.name.isNotBlank() && !state.isSaving &&
                    (state.editingId != null ||
                        (state.selectedTeachingContext != null && state.selectedCategory != null)),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (state.isSaving) "Enviando…" else "Enviar sugerencia") }
            OutlinedButton(onClick = onOpenList, modifier = Modifier.fillMaxWidth()) {
                Text("Mis sugerencias")
            }
            TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Volver") }
            state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    } else {
        LazyColumn(
            Modifier.fillMaxSize().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text("Mis sugerencias", style = MaterialTheme.typography.headlineSmall) }
            state.message?.let { item { Text(it) } }
            items(state.suggestions, key = { it.id }) { suggestion ->
                SuggestionCard(suggestion, onEdit) { pendingDelete = suggestion }
            }
            if (state.hasMore) {
                item {
                    Button(
                        onClick = onLoadMore,
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (state.isLoading) "Cargando…" else "Cargar más") }
                }
            }
            item { OutlinedButton(onClick = onOpenForm, modifier = Modifier.fillMaxWidth()) { Text("Nueva sugerencia") } }
            item { TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Volver") } }
        }
    }
    pendingDelete?.let { suggestion ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Eliminar sugerencia") },
            text = { Text("La sugerencia pendiente se eliminará definitivamente.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    onDelete(suggestion)
                }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun SuggestionCard(
    suggestion: ActivitySuggestion,
    onEdit: (ActivitySuggestion) -> Unit,
    onDelete: (ActivitySuggestion) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(suggestion.proposedName, style = MaterialTheme.typography.titleMedium)
            suggestion.proposedDescription?.let { Text(it) }
            Text("Categoría: ${suggestion.category.name}")
            Text(statusLabel(suggestion.status))
            suggestion.reviewComment?.let { Text("Comentario: $it") }
            if (suggestion.status == ActivitySuggestionStatus.PENDING) {
                TextButton(onClick = { onEdit(suggestion) }) { Text("Editar") }
                TextButton(onClick = { onDelete(suggestion) }) { Text("Eliminar") }
            }
        }
    }
}

private fun statusLabel(status: ActivitySuggestionStatus): String = when (status) {
    ActivitySuggestionStatus.PENDING -> "Pendiente de revisión"
    ActivitySuggestionStatus.APPROVED -> "Aprobada"
    ActivitySuggestionStatus.REJECTED -> "Rechazada"
    ActivitySuggestionStatus.CANCELLED -> "Cancelada"
}
