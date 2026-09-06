package co.edu.unicauca.teachlog.presentation.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.SessionSyncState
import co.edu.unicauca.teachlog.domain.model.classification
import co.edu.unicauca.teachlog.presentation.activityselector.ActivitySelectorSheet
import co.edu.unicauca.teachlog.presentation.home.HomeState
import co.edu.unicauca.teachlog.presentation.home.SelectorPurpose
import co.edu.unicauca.teachlog.presentation.sessioneditor.SessionEditorScreen
import co.edu.unicauca.teachlog.presentation.sessioneditor.SessionEditorMode
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onSuggestActivity: () -> Unit = {},
) {
    LaunchedEffect(viewModel) { viewModel.onVisible() }
    val state by viewModel.state.collectAsState()
    when {
        state.editorDraft != null -> SessionEditorScreen(
            draft = requireNotNull(state.editorDraft),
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
            mode = SessionEditorMode.FIXED_DISTRIBUTION,
            periodDistribution = state.periodDistribution,
            onOpenDistribution = viewModel::openPeriodDistribution,
            onCancelDistribution = viewModel::cancelPeriodDistribution,
            onUpdateDistributionDuration = viewModel::updateDistributionDuration,
            onAddDistributionActivity = viewModel::addDistributionActivity,
            onRemoveDistributionActivity = viewModel::removeLastDistributionActivity,
            onSelectDistributionActivity = viewModel::selectDistributionActivity,
            onConfirmDistribution = viewModel::confirmPeriodDistribution,
        )
        state.selectedSession != null -> SessionDetailContent(
            session = requireNotNull(state.selectedSession),
            syncState = state.syncStates[requireNotNull(state.selectedSession).id],
            isLoading = state.isSavingEditor,
            message = state.message,
            onEdit = viewModel::openEditor,
            onClose = viewModel::closeDetail,
        )
        else -> HistoryContent(state, viewModel::retry, viewModel::loadMore, viewModel::openDetail)
    }
    if (state.isSelectorOpen) {
        ActivitySelectorSheet(
            state = HomeState(
                isInitializing = false,
                isSelectorOpen = true,
                selectorPurpose = SelectorPurpose.ASSIGN_EDITOR_PERIOD,
                search = state.search,
                activities = state.activities,
                selectedActivity = state.selectedActivity,
                isLoadingActivities = state.isLoadingActivities,
                canLoadMore = state.canLoadMoreActivities,
                isSavingEditor = state.isSavingEditor,
            ),
            onDismiss = viewModel::closeActivitySelector,
            onSearchChange = viewModel::updateSearch,
            onSelect = viewModel::selectActivity,
            onLoadMore = viewModel::loadMoreActivities,
            onConfirm = viewModel::confirmActivitySelection,
            onSuggestActivity = {
                viewModel.closeActivitySelector()
                onSuggestActivity()
            },
        )
    }
}

@Composable
fun HistoryContent(
    state: HistoryState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenSession: (java.util.UUID) -> Unit = {},
) {
    when {
        state.isLoading -> Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { CircularProgressIndicator() }

        state.message != null && state.sessions.isEmpty() -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(state.message)
            Button(onClick = onRetry) { Text("Reintentar") }
        }

        state.sessions.isEmpty() -> Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { Text("Aún no hay sesiones registradas") }

        else -> {
            val grouped = state.sessions.groupBy { session ->
                session.startedAt.atZone(ZoneId.systemDefault()).toLocalDate()
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Historial", style = MaterialTheme.typography.headlineSmall)
                        if (state.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                    }
                }
                grouped.forEach { (date, sessions) ->
                    item(key = "date-$date") {
                        Text(dateLabel(date), style = MaterialTheme.typography.titleMedium)
                    }
                    items(sessions, key = { it.id }) { session ->
                        SessionHistoryCard(
                            session,
                            state.syncStates[session.id],
                            onClick = { onOpenSession(session.id) },
                        )
                    }
                }
                if (state.hasMore) {
                    item {
                        Button(
                            onClick = onLoadMore,
                            enabled = !state.isLoadingMore,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(if (state.isLoadingMore) "Cargando…" else "Cargar más") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionHistoryCard(
    session: ActivitySession,
    syncState: SessionSyncState?,
    onClick: () -> Unit,
) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "${formatTime(session.startedAt)} – " +
                    (session.endedAt?.let(::formatTime) ?: "En curso"),
                style = MaterialTheme.typography.titleMedium,
            )
            session.endedAt?.let { end ->
                Text("Duración: ${formatDuration(Duration.between(session.startedAt, end))}")
                val unclassified = session.classification().unclassifiedIntervals
                    .fold(Duration.ZERO) { total, interval -> total.plus(interval.duration) }
                if (!unclassified.isZero) {
                    Text("Sin clasificar: ${formatDuration(unclassified)}")
                }
            }
            val names = session.segments.mapNotNull { it.activity.name }.distinct()
            Text(if (names.isEmpty()) "Sin actividad" else names.take(2).joinToString())
            syncState?.let { Text(syncLabel(it), style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
fun SessionDetailContent(
    session: ActivitySession,
    syncState: SessionSyncState?,
    isLoading: Boolean,
    message: String?,
    onEdit: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val classification = session.endedAt?.let { session.classification() }
    LazyColumn(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Detalle de sesión", style = MaterialTheme.typography.headlineSmall) }
        item {
            Text("${formatTime(session.startedAt)} – ${session.endedAt?.let(::formatTime) ?: "En curso"}")
            session.teachingContext?.let { context ->
                Text("Curso: ${context.course.name}")
                Text("Grupo: ${context.group.name}")
                Text("Periodo: ${context.period.label}")
            }
            session.endedAt?.let { Text("Duración: ${formatDuration(Duration.between(session.startedAt, it))}") }
            classification?.let { value ->
                val unclassified = value.unclassifiedIntervals.fold(Duration.ZERO) { total, interval ->
                    total.plus(interval.duration)
                }
                Text("Tiempo activo: ${formatDuration(value.activeDuration)}")
                Text("Tiempo sin clasificar: ${formatDuration(unclassified)}")
            }
            syncState?.let { Text(syncLabel(it)) }
        }
        items(session.segments, key = { it.id }) { segment ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(segment.activity.name ?: "Actividad")
                    Text("${formatTime(segment.startedAt)} – ${segment.endedAt?.let(::formatTime) ?: "En curso"}")
                }
            }
        }
        items(session.pauses, key = { "pause-${it.startedAt}" }) { pause ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Pausa")
                    Text("${formatTime(pause.startedAt)} – ${pause.endedAt?.let(::formatTime) ?: "En curso"}")
                }
            }
        }
        classification?.let { value ->
            items(value.unclassifiedIntervals, key = { "unclassified-${it.startedAt}" }) { interval ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Sin clasificar")
                        Text("${formatTime(interval.startedAt)} – ${formatTime(interval.endedAt)}")
                    }
                }
            }
        }
        item {
            Button(
                onClick = onEdit,
                enabled = session.endedAt != null && !isLoading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (classification?.unclassifiedIntervals?.isNotEmpty() == true) "Completar" else "Editar")
            }
        }
        item { Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Volver") } }
        message?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
    }
}

private val TIME_FORMAT = DateTimeFormatter.ofPattern("hh:mm a", Locale.US)
private val DATE_FORMAT = DateTimeFormatter.ofPattern("EEEE, d MMMM")
private fun formatTime(value: java.time.Instant) =
    TIME_FORMAT.format(value.atZone(ZoneId.systemDefault()))
private fun dateLabel(value: LocalDate): String = value.format(DATE_FORMAT)
private fun formatDuration(value: Duration): String =
    "${value.toHours()} h ${value.toMinutes() % 60} min"
private fun syncLabel(value: SessionSyncState): String = when (value) {
    SessionSyncState.PENDING, SessionSyncState.SYNCING -> "Pendiente de sincronizar"
    SessionSyncState.SYNCED -> "Sincronizado"
    SessionSyncState.ERROR -> "Requiere revisión"
}
