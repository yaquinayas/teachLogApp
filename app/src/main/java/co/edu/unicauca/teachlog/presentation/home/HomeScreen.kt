package co.edu.unicauca.teachlog.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import co.edu.unicauca.teachlog.domain.model.SessionState
import co.edu.unicauca.teachlog.presentation.activityselector.ActivitySelectorSheet

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onRegisterPastActivity: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            state.isInitializing -> CircularProgressIndicator()
            state.activeSession != null -> {
                val session = requireNotNull(state.activeSession)
                Text(
                    text = if (session.state == SessionState.PAUSED) "Sesión pausada" else "Sesión en curso",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(Modifier.height(12.dp))
                Text(session.segments.lastOrNull()?.activity?.name ?: "Actividad")
                Text("Inicio: ${session.startedAt}")
            }
            else -> {
                Text("Registro de actividades", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = viewModel::openActivitySelector,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Iniciar sesión")
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onRegisterPastActivity,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Registrar actividad pasada")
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
            onConfirm = viewModel::startSession,
        )
    }
}
