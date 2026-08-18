package co.edu.unicauca.teachlog.presentation.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.SessionSyncState
import co.edu.unicauca.teachlog.domain.model.classification
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HistoryScreen(viewModel: HistoryViewModel) {
    val state by viewModel.state.collectAsState()
    HistoryContent(state, viewModel::retry, viewModel::loadMore)
}

@Composable
fun HistoryContent(
    state: HistoryState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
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
                    Text(
                        "Historial",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                    )
                }
                grouped.forEach { (date, sessions) ->
                    item(key = "date-$date") {
                        Text(dateLabel(date), style = MaterialTheme.typography.titleMedium)
                    }
                    items(sessions, key = { it.id }) { session ->
                        SessionHistoryCard(session, state.syncStates[session.id])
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
) {
    Card(Modifier.fillMaxWidth()) {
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

private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_FORMAT = DateTimeFormatter.ofPattern("EEEE, d MMMM")
private fun formatTime(value: java.time.Instant) =
    TIME_FORMAT.format(value.atZone(ZoneId.systemDefault()))
private fun dateLabel(value: LocalDate): String = value.format(DATE_FORMAT)
private fun formatDuration(value: Duration): String =
    "${value.toHours()} h ${value.toMinutesPart()} min"
private fun syncLabel(value: SessionSyncState): String = when (value) {
    SessionSyncState.PENDING, SessionSyncState.SYNCING -> "Pendiente de sincronizar"
    SessionSyncState.SYNCED -> "Sincronizado"
    SessionSyncState.ERROR -> "Requiere revisión"
}
