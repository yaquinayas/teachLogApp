package co.edu.unicauca.teachlog.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.edu.unicauca.teachlog.domain.model.SessionState
import co.edu.unicauca.teachlog.domain.model.classification
import co.edu.unicauca.teachlog.presentation.activityselector.ActivitySelectorSheet
import co.edu.unicauca.teachlog.presentation.sessioneditor.SessionEditorScreen
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onRegisterPastActivity: () -> Unit = {},
    onCompleteOnboarding: () -> Unit = {},
    onSuggestActivity: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    var showRecoveryEndDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    if (state.isEditorOpen && state.editDraft != null) {
        SessionEditorScreen(
            draft = requireNotNull(state.editDraft),
            errors = state.editorErrors,
            message = state.message,
            isSaving = state.isSavingEditor,
            onSelectActivity = viewModel::selectPeriodActivity,
            onSplit = viewModel::splitPeriod,
            onUpdatePeriod = viewModel::updatePeriodTime,
            onUpdateSessionRange = viewModel::updateSessionTime,
            onSave = viewModel::submitEditor,
            onClose = viewModel::closeEditor,
            onDiscard = viewModel::discardEditorChanges,
        )
        if (state.isSelectorOpen) {
            ActivitySelectorSheet(
                state = state,
                onDismiss = viewModel::closeActivitySelector,
                onSearchChange = viewModel::updateSearch,
                onSelect = viewModel::selectActivity,
                onLoadMore = viewModel::loadMore,
                onConfirm = viewModel::confirmActivitySelection,
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            state.isInitializing -> CircularProgressIndicator()
            state.completedSession != null -> {
                val session = requireNotNull(state.completedSession)
                val classification = session.classification()
                Text("Resumen de la sesión", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(16.dp))
                Text("Inicio: ${formatTime(session.startedAt)}")
                Text("Fin: ${session.endedAt?.let(::formatTime).orEmpty()}")
                Text("Duración: ${formatDuration(activeDurationSeconds(session, session.endedAt ?: session.startedAt))}")
                Text("Tiempo activo: ${formatDuration(classification.activeDuration.seconds)}")
                Text(
                    "Tiempo sin clasificar: " +
                        formatDuration(
                            classification.unclassifiedIntervals.sumOf { it.duration.seconds }
                        )
                )
                Spacer(Modifier.height(12.dp))
                session.segments.forEach { segment ->
                    Text("${segment.activity.name ?: "Actividad"}: ${formatDuration(activeDurationSeconds(session.copy(segments = listOf(segment)), session.endedAt ?: segment.startedAt))}")
                }
                Spacer(Modifier.height(20.dp))
                OutlinedButton(
                    onClick = viewModel::openEditor,
                    enabled = !state.isSavingEditor,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Ajustar distribución")
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = viewModel::closeSummary, modifier = Modifier.fillMaxWidth()) {
                    Text("Guardar sesión")
                }
            }
            state.activeSession != null && state.isRecoveryRequired -> {
                val session = requireNotNull(state.activeSession)
                Text("Sesión pendiente de revisar", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(12.dp))
                Text("Inició el ${formatDateTime(session.startedAt)}")
                Text(session.segments.lastOrNull()?.activity?.name ?: "Actividad")
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = viewModel::continueRecoveredSession,
                    enabled = !state.isApplyingSessionAction,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Continuar sesión") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showRecoveryEndDialog = true },
                    enabled = !state.isApplyingSessionAction,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Finalizar y corregir") }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { showDiscardDialog = true },
                    enabled = !state.isApplyingSessionAction,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Descartar sesión") }
            }
            state.activeSession != null -> {
                val session = requireNotNull(state.activeSession)
                Text(
                    text = if (session.state == SessionState.PAUSED) "Sesión pausada" else "Sesión en curso",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(Modifier.height(12.dp))
                Text(session.segments.lastOrNull()?.activity?.name ?: "Actividad")
                Text("Inicio: ${formatTime(session.startedAt)}")
                Text(
                    formatDuration(
                        activeDurationSeconds(session, Instant.ofEpochMilli(state.nowEpochMillis))
                    ),
                    style = MaterialTheme.typography.displaySmall,
                )
                state.syncDisplayState?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(syncLabel(it), style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(20.dp))
                if (session.state == SessionState.PAUSED) {
                    Button(
                        onClick = viewModel::resumeSameActivity,
                        enabled = !state.isApplyingSessionAction,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Continuar con la misma actividad") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = viewModel::openActivitySelectorForResume,
                        enabled = !state.isApplyingSessionAction,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Continuar con otra actividad") }
                } else {
                    Button(
                        onClick = viewModel::pauseSession,
                        enabled = !state.isApplyingSessionAction,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Pausar") }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = viewModel::completeSession,
                    enabled = !state.isApplyingSessionAction,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Finalizar") }
            }
            else -> {
                Text("Registro de actividades", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = viewModel::openActivitySelector,
                    enabled = !state.isCheckingActiveSession && !state.isLoadingContexts,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        when {
                            state.isCheckingActiveSession -> "Verificando…"
                            state.isLoadingContexts -> "Cargando contextos…"
                            else -> "Iniciar sesión"
                        }
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onRegisterPastActivity,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Registrar actividad pasada")
                }
                if (state.pendingClassificationSessions.isNotEmpty() || state.isOnboardingPending) {
                    Spacer(Modifier.height(24.dp))
                    Text("Pendientes", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    state.pendingClassificationSessions.forEach { session ->
                        val pendingSeconds = session.classification().unclassifiedIntervals
                            .sumOf { it.duration.seconds }
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(formatDateTime(session.startedAt))
                                Text("${formatDuration(pendingSeconds)} sin clasificar")
                                TextButton(onClick = { viewModel.openPendingSession(session.id) }) {
                                    Text("Completar")
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (state.isOnboardingPending) {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Encuesta inicial pendiente")
                                TextButton(onClick = onCompleteOnboarding) {
                                    Text("Completar encuesta")
                                }
                            }
                        }
                    }
                }
            }
        }

        state.message?.let {
            Spacer(Modifier.height(16.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }
    }

    if (state.isSelectorOpen) {
        ActivitySelectorSheet(
            state = state,
            onDismiss = viewModel::closeActivitySelector,
            onSearchChange = viewModel::updateSearch,
            onSelect = viewModel::selectActivity,
            onLoadMore = viewModel::loadMore,
            onConfirm = viewModel::confirmActivitySelection,
            onSuggestActivity = {
                viewModel.closeActivitySelector()
                onSuggestActivity()
            },
        )
    }
    if (state.isContextSelectorOpen) {
        AlertDialog(
            onDismissRequest = viewModel::closeTeachingContextSelector,
            title = { Text("Seleccionar contexto académico") },
            text = {
                Column {
                    if (state.isRefreshingContexts) {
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
                    state.teachingContexts.forEach { context ->
                        TextButton(
                            onClick = { viewModel.selectTeachingContext(context) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(context.course.name)
                                Text(
                                    "${context.group.name} · ${context.period.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = viewModel::closeTeachingContextSelector) {
                    Text("Cancelar")
                }
            },
        )
    }
    if (showRecoveryEndDialog) {
        RecoveryEndDialog(
            initial = Instant.ofEpochMilli(state.nowEpochMillis),
            onDismiss = { showRecoveryEndDialog = false },
            onConfirm = { endedAt ->
                showRecoveryEndDialog = false
                viewModel.completeRecoveredSession(endedAt)
            },
        )
    }
    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Descartar sesión") },
            text = {
                Text("Esta acción eliminará el registro local si nunca fue sincronizado o enviará su cancelación al servidor.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    viewModel.discardRecoveredSession()
                }) { Text("Descartar") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Conservar") }
            },
        )
    }
}

private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)

private fun formatTime(instant: Instant): String =
    timeFormatter.format(instant.atZone(ZoneId.systemDefault()))

private val dateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", Locale.US)
private fun formatDateTime(instant: Instant): String =
    dateTimeFormatter.format(instant.atZone(ZoneId.systemDefault()))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecoveryEndDialog(
    initial: Instant,
    onDismiss: () -> Unit,
    onConfirm: (Instant) -> Unit,
) {
    val zoned = initial.atZone(ZoneId.systemDefault())
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = zoned.toLocalDate().atStartOfDay(ZoneOffset.UTC)
            .toInstant().toEpochMilli(),
    )
    val timeState = rememberTimePickerState(
        initialHour = zoned.hour,
        initialMinute = zoned.minute,
        is24Hour = false,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hora real de finalización") },
        text = {
            Column {
                DatePicker(state = dateState)
                TimePicker(state = timeState)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val selectedDate = dateState.selectedDateMillis?.let { millis ->
                    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                } ?: LocalDate.now()
                onConfirm(
                    ZonedDateTime.of(
                        selectedDate,
                        LocalTime.of(timeState.hour, timeState.minute),
                        ZoneId.systemDefault(),
                    ).toInstant()
                )
            }) { Text("Finalizar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

private fun syncLabel(state: SyncDisplayState): String = when (state) {
    SyncDisplayState.PENDING -> "Pendiente de sincronizar"
    SyncDisplayState.SYNCED -> "Sincronizado"
    SyncDisplayState.ERROR -> "Requiere revisión"
}
