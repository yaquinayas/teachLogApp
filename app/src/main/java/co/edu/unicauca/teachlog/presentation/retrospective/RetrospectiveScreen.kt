package co.edu.unicauca.teachlog.presentation.retrospective

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import co.edu.unicauca.teachlog.presentation.sessioneditor.SessionEditorScreen
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun RetrospectiveScreen(
    viewModel: RetrospectiveViewModel,
    onClose: () -> Unit,
    onSuggestActivity: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val editor = state.editorDraft
    if (editor != null) {
        SessionEditorScreen(
            draft = editor,
            errors = state.editorErrors,
            message = state.message,
            isSaving = state.isSaving,
            onSelectActivity = viewModel::selectEditorPeriod,
            onSplit = viewModel::split,
            onUpdatePeriod = viewModel::updatePeriod,
            onUpdateSessionRange = viewModel::updateRange,
            onSave = { viewModel.submitEditor(onClose) },
            onClose = viewModel::closeEditor,
        )
    } else {
        RetrospectiveForm(state, viewModel, onClose)
    }

    if (state.isSelectorOpen) {
        ActivityDialog(
            state = state,
            onDismiss = viewModel::closeSelector,
            onSearch = viewModel::updateSearch,
            onSelect = viewModel::applySelectedToPendingPeriod,
            onSuggestActivity = {
                viewModel.closeSelector()
                onSuggestActivity()
            },
        )
    }
}

@Composable
private fun RetrospectiveForm(
    state: RetrospectiveState,
    viewModel: RetrospectiveViewModel,
    onClose: () -> Unit,
) {
    var dateText by remember(state.date) { mutableStateOf(state.date.toString()) }
    var startText by remember(state.startTime) { mutableStateOf(state.startTime.format(TIME_FORMAT)) }
    var endText by remember(state.endTime) { mutableStateOf(state.endTime.format(TIME_FORMAT)) }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Registrar actividad pasada", style = MaterialTheme.typography.headlineSmall)
        Text("Contexto académico", style = MaterialTheme.typography.titleMedium)
        if (state.isLoadingContexts) {
            Text("Cargando contextos…")
        } else {
            state.teachingContexts.forEach { context ->
                OutlinedButton(
                    onClick = { viewModel.selectTeachingContext(context) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val prefix = if (state.selectedTeachingContext?.id == context.id) "Seleccionado: " else ""
                    Text("$prefix${context.course.name} · ${context.group.name} · ${context.period.label}")
                }
            }
        }
        OutlinedTextField(
            value = dateText,
            onValueChange = { value ->
                dateText = value
                runCatching { LocalDate.parse(value) }.getOrNull()?.let(viewModel::updateDate)
            },
            label = { Text("Fecha (AAAA-MM-DD)") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = startText,
            onValueChange = { value ->
                startText = value
                parseTime(value)?.let(viewModel::updateStart)
            },
            label = { Text("Hora de inicio (HH:mm)") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = endText,
            onValueChange = { value ->
                endText = value
                parseTime(value)?.let(viewModel::updateEnd)
            },
            label = { Text("Hora de finalización (HH:mm)") },
            modifier = Modifier.fillMaxWidth(),
        )
        val seconds = Duration.between(state.startTime, state.endTime).seconds.let {
            if (it > 0) it else it + Duration.ofDays(1).seconds
        }
        Text("Duración calculada: ${seconds / 3600} h ${(seconds % 3600) / 60} min")
        OutlinedButton(onClick = viewModel::openSelector, modifier = Modifier.fillMaxWidth()) {
            Text(state.selectedActivity?.name ?: "Seleccionar actividad (opcional)")
        }
        Button(
            onClick = { viewModel.saveDirect(onClose) },
            enabled = !state.isSaving && state.selectedTeachingContext != null,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Guardar") }
        OutlinedButton(
            onClick = viewModel::distribute,
            enabled = state.selectedTeachingContext != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Distribuir el tiempo")
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun ActivityDialog(
    state: RetrospectiveState,
    onDismiss: () -> Unit,
    onSearch: (String) -> Unit,
    onSelect: (co.edu.unicauca.teachlog.domain.model.ActivityDefinition) -> Unit,
    onSuggestActivity: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Seleccionar actividad") },
        text = {
            Column {
                OutlinedTextField(state.search, onSearch, label = { Text("Buscar") })
                LazyColumn {
                    items(state.activities, key = { it.id }) { activity ->
                        Text(
                            activity.name,
                            Modifier.fillMaxWidth().clickable { onSelect(activity) }.padding(12.dp),
                        )
                    }
                }
                TextButton(onClick = onSuggestActivity) { Text("Sugerir una actividad") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}

private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")
private fun parseTime(value: String): LocalTime? = runCatching {
    LocalTime.parse(value, TIME_FORMAT)
}.getOrNull()
