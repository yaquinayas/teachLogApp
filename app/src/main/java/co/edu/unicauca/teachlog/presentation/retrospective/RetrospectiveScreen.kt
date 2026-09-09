package co.edu.unicauca.teachlog.presentation.retrospective

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import co.edu.unicauca.teachlog.R

@Composable
fun RetrospectiveScreen(
    viewModel: RetrospectiveViewModel,
    onClose: () -> Unit,
    onSaved: () -> Unit,
    onSuggestActivity: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    var showDiscardConfirmation by remember { mutableStateOf(false) }
    when (state.step) {
        RetrospectiveStep.SETUP -> RetrospectiveSetup(
            state = state,
            onSelectContext = viewModel::selectTeachingContext,
            onDateChange = viewModel::updateDate,
            onContinue = viewModel::continueToActivities,
            onClose = onClose,
            onDiscard = { showDiscardConfirmation = true },
        )
        RetrospectiveStep.ACTIVITIES -> RetrospectiveActivities(
            state = state,
            onStartChange = viewModel::updateStart,
            onSelectActivity = viewModel::openSelector,
            onDurationChange = viewModel::updateDuration,
            onAdd = viewModel::addActivity,
            onRemoveCurrent = viewModel::removeCurrentActivity,
            onSave = { viewModel.save(onSaved) },
            onBack = viewModel::backToSetup,
            onDiscard = { showDiscardConfirmation = true },
        )
    }

    if (state.isSelectorOpen) {
        ActivityDialog(
            state = state,
            onDismiss = viewModel::closeSelector,
            onSearch = viewModel::updateSearch,
            onSelect = viewModel::selectActivity,
            onSuggestActivity = {
                viewModel.closeSelector()
                onSuggestActivity()
            },
        )
    }
    if (showDiscardConfirmation) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirmation = false },
            title = { Text("Descartar registro") },
            text = { Text("Se perderán los datos ingresados en este registro pasado.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirmation = false
                        viewModel.discard(onClose)
                    },
                ) { Text("Descartar") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirmation = false }) { Text("Cancelar") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetrospectiveSetup(
    state: RetrospectiveState,
    onSelectContext: (co.edu.unicauca.teachlog.domain.model.TeachingContext) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onContinue: () -> Unit,
    onClose: () -> Unit,
    onDiscard: () -> Unit = {},
) {
    BackHandler(onBack = onClose)
    var showDatePicker by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Registrar actividad pasada", style = MaterialTheme.typography.headlineSmall) }
        item { Text("1.Selecciona contexto", style = MaterialTheme.typography.titleMedium) }
        if (state.isRefreshingContexts) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Text("Actualizando contextos…")
                }
            }
        }
        if (state.isLoadingContexts) {
            item { Text("Cargando contextos…") }
        } else {
            items(state.teachingContexts, key = { it.id }) { context ->
                val isSelected = state.selectedTeachingContext?.id == context.id
                OutlinedButton(
                    onClick = { onSelectContext(context) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { selected = isSelected },
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        contentColor = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                    ),
                ) {
                    val prefix = if (isSelected) {
                        " > "
                    } else {
                        ""
                    }
                    Text("$prefix${context.course.name} · ${context.group.name} · ${context.period.label}")
                }
            }
        }
        item { Text("Selecciona fecha", style = MaterialTheme.typography.titleMedium) }
        item {
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("${state.date}") }
        }
        item {
            Button(
                onClick = onContinue,
                enabled = state.selectedTeachingContext != null,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Continuar") }
        }
        item { TextButton(onClick = onDiscard, modifier = Modifier.fillMaxWidth()) { Text("Descartar") } }
        item { TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") } }
        state.message?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
    }
    if (showDatePicker) {
        CalendarDateDialog(
            initialDate = state.date,
            onDismiss = { showDatePicker = false },
            onConfirm = { date ->
                showDatePicker = false
                onDateChange(date)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarDateDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val maximumDate = LocalDate.now()
    val selectableDates = remember(maximumDate) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                isRetrospectiveDateSelectable(utcTimeMillis, maximumDate)

            override fun isSelectableYear(year: Int): Boolean = year <= maximumDate.year
        }
    }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC)
            .toInstant().toEpochMilli(),
        selectableDates = selectableDates,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val selected = pickerState.selectedDateMillis?.let { millis ->
                        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                    } ?: initialDate
                    onConfirm(selected)
                },
            ) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    ) {
        DatePicker(state = pickerState)
    }
}

internal fun isRetrospectiveDateSelectable(
    utcTimeMillis: Long,
    maximumDate: LocalDate,
): Boolean = utcTimeMillis <= maximumDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

@Composable
internal fun RetrospectiveActivities(
    state: RetrospectiveState,
    onStartChange: (LocalTime) -> Unit,
    onSelectActivity: () -> Unit,
    onDurationChange: (String) -> Unit,
    onAdd: () -> Unit,
    onRemoveCurrent: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onDiscard: () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val listState = rememberLazyListState()
    LazyColumn(
        Modifier.fillMaxSize().imePadding().padding(24.dp),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Registrar actividad pasada", style = MaterialTheme.typography.headlineSmall) }
        item { Text("2. Actividades", style = MaterialTheme.typography.titleMedium) }
        itemsIndexed(state.entries, key = { _, entry -> entry.id }) { index, entry ->
            val isCurrent = index == state.entries.lastIndex
            ActivityEntryCard(
                index = index,
                entry = entry,
                isCurrent = isCurrent,
                canEditStart = isCurrent && index == 0,
                onStartChange = onStartChange,
                onSelectActivity = onSelectActivity,
                onDurationChange = onDurationChange,
                canRemove = isCurrent && state.entries.size > 1,
                onRemove = onRemoveCurrent,
            )
        }
        state.entries.lastOrNull()?.endedAt()?.let { end ->
            item { Text("Hora final del bloque: ${formatDateTime(end)}") }
        }
        item {
            OutlinedButton(
                onClick = onAdd,
                enabled = state.entries.lastOrNull()?.canAddAnotherActivity() == true,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Agregar otra actividad")
            }
        }
        item {
            Button(
                onClick = onSave,
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.isSaving) CircularProgressIndicator() else Text("Guardar registro")
            }
        }
        item { TextButton(onClick = onDiscard, modifier = Modifier.fillMaxWidth()) { Text("Descartar") } }
        item { TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Volver") } }
        state.message?.let { message ->
            item { Text(message, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityEntryCard(
    index: Int,
    entry: RetrospectiveActivityEntry,
    isCurrent: Boolean,
    canEditStart: Boolean,
    onStartChange: (LocalTime) -> Unit,
    onSelectActivity: () -> Unit,
    onDurationChange: (String) -> Unit,
    canRemove: Boolean,
    onRemove: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Actividad ${index + 1}", style = MaterialTheme.typography.titleMedium)
                when {
                    canRemove -> IconButton(onClick = onRemove) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = "Eliminar actividad actual",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                    !isCurrent -> Text("Bloqueada", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (canEditStart) {
                var showTimePicker by remember { mutableStateOf(false) }
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Hora inicial: ${entry.startedAt.toLocalTime().format(TIME_12_FORMAT)}")
                }
                if (showTimePicker) {
                    ClockTimeDialog(
                        initialTime = entry.startedAt.toLocalTime(),
                        onDismiss = { showTimePicker = false },
                        onConfirm = { time ->
                            showTimePicker = false
                            onStartChange(time)
                        },
                    )
                }
            } else {
                Text("Hora inicial: ${formatDateTime(entry.startedAt)}")
            }
            if (isCurrent) {
                OutlinedButton(onClick = onSelectActivity, modifier = Modifier.fillMaxWidth()) {
                    Text(entry.activity?.name ?: "Seleccionar actividad")
                }
                OutlinedTextField(
                    value = entry.durationMinutes,
                    onValueChange = onDurationChange,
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
                Text("Actividad: ${entry.activity?.name.orEmpty()}")
                Text("Duración: ${entry.durationMinutes} min")
            }
            entry.endedAt()?.let { Text("Hora final: ${formatDateTime(it)}") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClockTimeDialog(
    initialTime: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val pickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = false,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Seleccionar hora inicial") },
        text = { TimePicker(state = pickerState) },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(LocalTime.of(pickerState.hour, pickerState.minute)) },
            ) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
internal fun ActivityDialog(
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
                if (state.isRefreshingActivities) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Text("Actualizando actividades…")
                    }
                }
                if (state.isLoadingActivities && state.activities.isEmpty()) {
                    Text("Cargando actividades…")
                }
                if (state.activities.isNotEmpty()) {
                    LazyColumn {
                        items(state.activities, key = { it.id }) { activity ->
                            Text(
                                activity.name,
                                Modifier.fillMaxWidth().clickable { onSelect(activity) }.padding(12.dp),
                            )
                        }
                    }
                }
                TextButton(onClick = onSuggestActivity) { Text("Sugerir una actividad") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
    )
}

private val TIME_12_FORMAT = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)
private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd hh:mm a", Locale.US)
private fun formatDateTime(value: LocalDateTime): String = value.format(DATE_TIME_FORMAT)
