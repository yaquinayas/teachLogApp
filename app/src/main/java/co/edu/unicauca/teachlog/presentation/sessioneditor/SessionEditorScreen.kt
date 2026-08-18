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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.DraftValidationError
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

@Composable
fun SessionEditorScreen(
    draft: SessionEditDraft,
    errors: Set<DraftValidationError>,
    isSaving: Boolean,
    onSelectActivity: (UUID) -> Unit,
    onSplit: (UUID) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Distribución del tiempo", style = MaterialTheme.typography.headlineSmall)
            Text("${formatEditorTime(draft.startedAt)} – ${formatEditorTime(draft.endedAt)}")
        }

        items(draft.periods, key = { it.id }) { period ->
            PeriodCard(period, onSelectActivity, onSplit)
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
}

@Composable
private fun PeriodCard(
    period: DraftActivityPeriod,
    onSelectActivity: (UUID) -> Unit,
    onSplit: (UUID) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("${formatEditorTime(period.startedAt)} – ${formatEditorTime(period.endedAt)}")
            Text(period.activity?.name ?: "Sin clasificar", style = MaterialTheme.typography.titleMedium)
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
