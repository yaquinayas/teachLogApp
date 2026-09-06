package co.edu.unicauca.teachlog.presentation.health

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import co.edu.unicauca.teachlog.data.repository.HealthConnectRepositoryImpl
import co.edu.unicauca.teachlog.domain.model.HealthConnectAvailability
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HealthConnectScreen(
    viewModel: HealthConnectViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionsLauncher = rememberLauncherForActivityResult(
        HealthConnectRepositoryImpl.permissionContract
    ) { viewModel.onPermissionsResult() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Health Connect", style = MaterialTheme.typography.headlineSmall)
        if (state.isLoading) {
            CircularProgressIndicator()
        } else {
            Text(availabilityLabel(state.access.availability))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Sincronizar con Health Connect")
                    Text(
                        if (state.isEnabled) "Activa" else "Pausada",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(
                    checked = state.isEnabled,
                    enabled = state.access.availability == HealthConnectAvailability.AVAILABLE,
                    onCheckedChange = { enabled ->
                        viewModel.setEnabled(enabled, permissionsLauncher::launch)
                    },
                )
            }
            PermissionStatus("Frecuencia cardíaca", state.access.heartRateGranted)
            PermissionStatus("Pasos", state.access.stepsGranted)
            if (state.access.backgroundReadAvailable) {
                PermissionStatus("Lectura en segundo plano", state.access.backgroundReadGranted)
            }
            Text("Estado de sincronización", style = MaterialTheme.typography.titleMedium)
            Text(syncStatusLabel(state))
            state.syncStatus.lastSuccessfulSyncEpochMillis?.let { lastSuccess ->
                Text(
                    "Última sincronización: ${formatSyncTime(lastSuccess)}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (state.access.availability == HealthConnectAvailability.AVAILABLE) {
                OutlinedButton(
                    onClick = {
                        context.startActivity(Intent(viewModel.settingsAction()))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Administrar acceso") }
            }
            Text(
                "TeachLog lee pasos y frecuencia cardíaca para sincronizarlos con tu cuenta. " +
                    "No modifica Health Connect ni ofrece interpretación médica.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Volver") }
    }
}

private fun syncStatusLabel(state: HealthConnectState): String = when {
    !state.isEnabled -> "Pausada"
    state.isSyncRunning -> "Sincronización en curso"
    state.syncStatus.blockedCount > 0 ->
        "${state.syncStatus.blockedCount} datos pendientes requieren revisión"
    state.syncStatus.pendingCount > 0 ->
        "Pendiente de sincronizar (${state.syncStatus.pendingCount})"
    state.syncStatus.lastSuccessfulSyncEpochMillis != null -> "Sincronizado"
    else -> "Aún sin sincronizar"
}

private fun formatSyncTime(epochMillis: Long): String =
    DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", Locale.US)
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(epochMillis))

@Composable
private fun PermissionStatus(label: String, granted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label)
        Text(if (granted) "Permitido" else "Sin permiso")
    }
}

private fun availabilityLabel(availability: HealthConnectAvailability): String = when (availability) {
    HealthConnectAvailability.AVAILABLE -> "Disponible"
    HealthConnectAvailability.UPDATE_REQUIRED -> "Requiere instalación o actualización"
    HealthConnectAvailability.UNAVAILABLE -> "No compatible"
}
