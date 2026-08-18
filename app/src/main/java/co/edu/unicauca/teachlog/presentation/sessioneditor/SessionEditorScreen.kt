package co.edu.unicauca.teachlog.presentation.sessioneditor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.DraftValidationError
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionEditorScreen(
    draft: SessionEditDraft,
    errors: Set<DraftValidationError>,
    message: String? = null,
    isSaving: Boolean,
    onSelectActivity: (UUID) -> Unit,
    onSplit: (UUID) -> Unit,
    onUpdatePeriod: (UUID, Instant, Instant) -> Unit,
    onUpdateSessionRange: (Instant, Instant) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    var timeEditTarget by remember { mutableStateOf<TimeEditTarget?>(null) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Distribución del tiempo", style = MaterialTheme.typography.headlineSmall)
            Text("${formatEditorTime(draft.startedAt)} – ${formatEditorTime(draft.endedAt)}")
            OutlinedButton(
                onClick = { timeEditTarget = TimeEditTarget.SessionStart(draft.startedAt) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Cambiar inicio de sesión") }
            OutlinedButton(
                onClick = { timeEditTarget = TimeEditTarget.SessionEnd(draft.endedAt) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Cambiar fin de sesión") }
        }

        items(draft.periods, key = { it.id }) { period ->
            PeriodCard(
                period = period,
                onSelectActivity = onSelectActivity,
                onSplit = onSplit,
                onEditStart = {
                    timeEditTarget = TimeEditTarget.PeriodStart(period.id, period.startedAt)
                },
                onEditEnd = {
                    timeEditTarget = TimeEditTarget.PeriodEnd(period.id, period.endedAt)
                },
            )
        }

        if (draft.pauses.isNotEmpty()) {
            item { Text("Pausas", style = MaterialTheme.typography.titleMedium) }
            items(draft.pauses, key = { it.startedAt }) { pause ->
                Card(Modifier.fillMaxWidth()) {
                    Text(
                        "${formatEditorTime(pause.startedAt)} – " +
                            pause.endedAt?.let(::formatEditorTime).orEmpty() + " · Pausa",
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }

        if (errors.isNotEmpty()) {
            item {
                Text(
                    validationMessage(errors),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        message?.let { value ->
            item { Text(value, color = MaterialTheme.colorScheme.error) }
        }

        item {
            Button(
                onClick = onSave,
                enabled = errors.isEmpty() && !isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (isSaving) "Guardando…" else "Guardar cambios") }
        }
        item {
            OutlinedButton(
                onClick = onClose,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Volver al resumen") }
        }
    }

    timeEditTarget?.let { target ->
        TimeSelectionDialog(
            target = target,
            onDismiss = { timeEditTarget = null },
            onConfirm = { changedInstant ->
                when (target) {
                    is TimeEditTarget.SessionStart ->
                        onUpdateSessionRange(changedInstant, draft.endedAt)
                    is TimeEditTarget.SessionEnd ->
                        onUpdateSessionRange(draft.startedAt, changedInstant)
                    is TimeEditTarget.PeriodStart -> {
                        val period = draft.periods.single { it.id == target.periodId }
                        onUpdatePeriod(period.id, changedInstant, period.endedAt)
                    }
                    is TimeEditTarget.PeriodEnd -> {
                        val period = draft.periods.single { it.id == target.periodId }
                        onUpdatePeriod(period.id, period.startedAt, changedInstant)
                    }
                }
                timeEditTarget = null
            },
        )
    }
}

@Composable
private fun PeriodCard(
    period: DraftActivityPeriod,
    onSelectActivity: (UUID) -> Unit,
    onSplit: (UUID) -> Unit,
    onEditStart: () -> Unit,
    onEditEnd: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("${formatEditorTime(period.startedAt)} – ${formatEditorTime(period.endedAt)}")
            Text(period.activity?.name ?: "Sin clasificar", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = onEditStart, modifier = Modifier.fillMaxWidth()) {
                Text("Cambiar inicio")
            }
            OutlinedButton(onClick = onEditEnd, modifier = Modifier.fillMaxWidth()) {
                Text("Cambiar fin")
            }
            OutlinedButton(
                onClick = { onSelectActivity(period.id) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                    Text("Cambiar actividad")
            }
            OutlinedButton(
                onClick = { onSplit(period.id) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                    Text("Dividir en dos")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeSelectionDialog(
    target: TimeEditTarget,
    onDismiss: () -> Unit,
    onConfirm: (Instant) -> Unit,
) {
    val zoned = target.original.atZone(ZoneId.systemDefault())
    val pickerState = rememberTimePickerState(
        initialHour = zoned.hour,
        initialMinute = zoned.minute,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Seleccionar hora") },
        text = { TimePicker(state = pickerState) },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        replaceLocalTime(
                            original = target.original,
                            hour = pickerState.hour,
                            minute = pickerState.minute,
                        )
                    )
                }
            ) { Text("Aplicar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

private sealed interface TimeEditTarget {
    val original: Instant

    data class SessionStart(override val original: Instant) : TimeEditTarget
    data class SessionEnd(override val original: Instant) : TimeEditTarget
    data class PeriodStart(val periodId: UUID, override val original: Instant) : TimeEditTarget
    data class PeriodEnd(val periodId: UUID, override val original: Instant) : TimeEditTarget
}

private val editorTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private fun formatEditorTime(instant: Instant): String =
    editorTimeFormatter.format(instant.atZone(ZoneId.systemDefault()))

private fun validationMessage(errors: Set<DraftValidationError>): String = when {
    DraftValidationError.UNCLASSIFIED_PERIOD in errors ||
        DraftValidationError.UNCLASSIFIED_TIME in errors ->
        "Clasifica todo el tiempo activo antes de guardar."
    DraftValidationError.PERIOD_OVERLAP in errors ||
        DraftValidationError.PERIOD_OVERLAPS_PAUSE in errors ->
        "Hay periodos que se superponen. Revisa la distribución."
    else -> "Revisa los horarios antes de guardar."
}
