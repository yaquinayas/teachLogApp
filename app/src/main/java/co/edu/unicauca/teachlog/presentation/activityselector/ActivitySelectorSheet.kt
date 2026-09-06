package co.edu.unicauca.teachlog.presentation.activityselector

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.presentation.home.HomeState
import co.edu.unicauca.teachlog.presentation.home.SelectorPurpose

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivitySelectorSheet(
    state: HomeState,
    onDismiss: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelect: (ActivityDefinition) -> Unit,
    onLoadMore: () -> Unit,
    onConfirm: () -> Unit,
    onSuggestActivity: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text("Seleccionar actividad", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = state.search,
                onValueChange = onSearchChange,
                label = { Text("Buscar") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
            )

            LazyColumn(modifier = Modifier.weight(1f)) {
                if (state.search.isBlank() && state.recentActivities.isNotEmpty()) {
                    item { Text("Recientes", style = MaterialTheme.typography.titleMedium) }
                    items(state.recentActivities, key = { "recent-${it.id}" }) { activity ->
                        ActivityRow(activity, state.selectedActivity?.id == activity.id, onSelect)
                    }
                    item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }
                }

                item { Text("Todas", style = MaterialTheme.typography.titleMedium) }
                items(state.activities, key = { it.id }) { activity ->
                    ActivityRow(activity, state.selectedActivity?.id == activity.id, onSelect)
                }
                if (state.isLoadingActivities || state.isLoadingMore) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) { CircularProgressIndicator() }
                    }
                } else if (state.canLoadMore) {
                    item {
                        Button(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) {
                            Text("Cargar más")
                        }
                    }
                }
            }

            Button(
                onClick = onConfirm,
                enabled = state.selectedActivity != null && !state.isStartingSession && !state.isSavingEditor,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                if (state.isStartingSession || state.isSavingEditor) CircularProgressIndicator()
                else Text(
                    when (state.selectorPurpose) {
                        SelectorPurpose.START_SESSION -> "Iniciar con esta actividad"
                        SelectorPurpose.RESUME_WITH_ANOTHER_ACTIVITY -> "Continuar con esta actividad"
                        SelectorPurpose.ASSIGN_EDITOR_PERIOD -> "Asignar actividad"
                    }
                )
            }
            Button(
                onClick = onSuggestActivity,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Sugerir una actividad") }
        }
    }
}

@Composable
private fun ActivityRow(
    activity: ActivityDefinition,
    selected: Boolean,
    onSelect: (ActivityDefinition) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect(activity) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = { onSelect(activity) })
        Column(Modifier.padding(start = 8.dp)) {
            Text(activity.name)
            activity.description?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
