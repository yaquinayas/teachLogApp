package co.edu.unicauca.teachlog.presentation.sessioneditor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import co.edu.unicauca.teachlog.R
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.DraftValidationError
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.time.Duration

enum class SessionEditorMode { FLEXIBLE, FIXED_DISTRIBUTION }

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
    onDiscard: () -> Unit = {},
    mode: SessionEditorMode = SessionEditorMode.FLEXIBLE,
    periodDistribution: PeriodDistributionState? = null,
    onOpenDistribution: (UUID) -> Unit = {},
    onCancelDistribution: () -> Unit = {},
    onUpdateDistributionDuration: (Long) -> Unit = {},
    onAddDistributionActivity: () -> Unit = {},
    onRemoveDistributionActivity: () -> Unit = {},
    onSelectDistributionActivity: () -> Unit = {},
    onConfirmDistribution: () -> Unit = {},
) {
    var showDiscardConfirmation by remember { mutableStateOf(false) }
    BackHandler {
        if (!isSaving) onClose()
    }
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
            if (mode == SessionEditorMode.FIXED_DISTRIBUTION) {
                Text("Inicio y fin de sesión fijos")
                Text("Tiempo activo: ${formatDuration(activeDuration(draft))}")
            } else {
                OutlinedButton(
                    onClick = { timeEditTarget = TimeEditTarget.SessionStart(draft.startedAt) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Cambiar inicio de sesión") }
                OutlinedButton(
                    onClick = { timeEditTarget = TimeEditTarget.SessionEnd(draft.endedAt) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Cambiar fin de sesión") }
            }
        }

        items(draft.periods, key = { it.id }) { period ->
            if (mode == SessionEditorMode.FIXED_DISTRIBUTION) {
                HistoricalPeriodCard(period, onOpenDistribution)
            } else {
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
        item {
            TextButton(
                onClick = { showDiscardConfirmation = true },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Descartar cambios") }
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
    periodDistribution?.let { distribution ->
        PeriodDistributionSheet(
            state = distribution,
            message = message,
            onDismiss = onCancelDistribution,
            onUpdateDuration = onUpdateDistributionDuration,
            onAddActivity = onAddDistributionActivity,
            onRemoveLast = onRemoveDistributionActivity,
            onSelectActivity = onSelectDistributionActivity,
            onConfirm = onConfirmDistribution,
        )
    }
    if (showDiscardConfirmation) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirmation = false },
            title = { Text("Descartar cambios") },
            text = { Text("Se perderán los cambios realizados. La sesión original se conservará.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirmation = false
                        onDiscard()
                    },
                ) { Text("Descartar") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirmation = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun HistoricalPeriodCard(
    period: DraftActivityPeriod,
    onOpenDistribution: (UUID) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("${formatEditorTime(period.startedAt)} – ${formatEditorTime(period.endedAt)}")
            Text(period.activity?.name ?: "Sin clasificar", style = MaterialTheme.typography.titleMedium)
            Text("Duración: ${formatDuration(Duration.between(period.startedAt, period.endedAt))}")
            Button(
                onClick = { onOpenDistribution(period.id) },
                enabled = period.activity != null &&
                    Duration.between(period.startedAt, period.endedAt) >= MIN_DISTRIBUTABLE_DURATION,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Distribuir este periodo") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodDistributionSheet(
    state: PeriodDistributionState,
    message: String?,
    onDismiss: () -> Unit,
    onUpdateDuration: (Long) -> Unit,
    onAddActivity: () -> Unit,
    onRemoveLast: () -> Unit,
    onSelectActivity: () -> Unit,
    onConfirm: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .imePadding(),
            state = listState,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text("Distribuir periodo", style = MaterialTheme.typography.headlineSmall) }
            item {
                Text(
                    "Periodo fijo: ${formatEditorTime(state.originalStartedAt)} – " +
                        formatEditorTime(state.originalEndedAt)
                )
                Text("Tiempo restante: ${formatDuration(state.remaining)}")
            }
            items(state.entries, key = { it.id }) { entry ->
                val isLast = entry.id == state.entries.last().id
                DistributionEntryCard(
                    entry = entry,
                    isLast = isLast,
                    canRemove = isLast && !entry.isOriginal && state.entries.size > 1,
                    onRemove = onRemoveLast,
                    onUpdateDuration = onUpdateDuration,
                    onSelectActivity = onSelectActivity,
                )
            }
            if (state.canAdd) {
                item {
                    Button(onClick = onAddActivity, modifier = Modifier.fillMaxWidth()) {
                        Text("Agregar actividad")
                    }
                }
            }
            message?.let { value ->
                item { Text(value, color = MaterialTheme.colorScheme.error) }
            }
            item {
                Button(
                    onClick = onConfirm,
                    enabled = state.canConfirm,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Confirmar distribución") }
            }
            item {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancelar")
                }
            }
        }
    }
}

@Composable
private fun DistributionEntryCard(
    entry: PeriodDistributionEntry,
    isLast: Boolean,
    canRemove: Boolean,
    onRemove: () -> Unit,
    onUpdateDuration: (Long) -> Unit,
    onSelectActivity: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(entry.activity?.name ?: "Actividad sin seleccionar")
                when {
                    canRemove -> IconButton(onClick = onRemove) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Eliminar actividad actual",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                    !isLast -> Text("Bloqueada", style = MaterialTheme.typography.labelMedium)
                }
            }
            Text("Inicio fijo: ${formatEditorTime(entry.startedAt)}")
            Text("Fin: ${formatEditorTime(entry.endedAt)}")
            if (isLast) {
                if (!entry.isOriginal) {
                    OutlinedButton(onClick = onSelectActivity, modifier = Modifier.fillMaxWidth()) {
                        Text(entry.activity?.name ?: "Seleccionar actividad")
                    }
                }
                var durationText by rememberSaveable(entry.id, entry.endedAt) {
                    mutableStateOf(Duration.between(entry.startedAt, entry.endedAt).toMinutes().toString())
                }
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { value ->
                        if (value.all(Char::isDigit)) {
                            durationText = value
                            value.toLongOrNull()?.takeIf { it > 0 }?.let(onUpdateDuration)
                        }
                    },
                    label = { Text("Duración (minutos)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text("Duración: ${formatDuration(Duration.between(entry.startedAt, entry.endedAt))}")
            }
        }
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
                enabled = Duration.between(period.startedAt, period.endedAt) >=
                    MIN_DISTRIBUTABLE_DURATION,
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
        is24Hour = false,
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

private val editorTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)

private fun formatEditorTime(instant: Instant): String =
    editorTimeFormatter.format(instant.atZone(ZoneId.systemDefault()))

private fun activeDuration(draft: SessionEditDraft): Duration {
    val total = Duration.between(draft.startedAt, draft.endedAt)
    val paused = draft.pauses.fold(Duration.ZERO) { accumulated, pause ->
        val end = pause.endedAt
        if (end == null) accumulated else accumulated.plus(Duration.between(pause.startedAt, end))
    }
    return total.minus(paused)
}

private fun formatDuration(duration: Duration): String =
    "${duration.toHours()} h ${duration.toMinutes() % 60} min"

private fun validationMessage(errors: Set<DraftValidationError>): String = when {
    DraftValidationError.UNCLASSIFIED_PERIOD in errors ||
        DraftValidationError.UNCLASSIFIED_TIME in errors ->
        "Clasifica todo el tiempo activo antes de guardar."
    DraftValidationError.PERIOD_OVERLAP in errors ||
        DraftValidationError.PERIOD_OVERLAPS_PAUSE in errors ->
        "Hay periodos que se superponen. Revisa la distribución."
    else -> "Revisa los horarios antes de guardar."
}
