package co.edu.unicauca.teachlog.presentation.profile

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import co.edu.unicauca.teachlog.domain.model.OnboardingStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onOpenHealthConnect: () -> Unit,
    onLoggedOut: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.setReminderEnabled(true)
        else viewModel.showNotificationPermissionDenied()
    }
    ProfileContent(
        state = state,
        onOpenHealthConnect = onOpenHealthConnect,
        onReminderEnabledChange = { enabled ->
            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.setReminderEnabled(enabled)
            }
        },
        onReminderTimeChange = viewModel::setReminderTime,
        onLogout = { viewModel.logout(onLoggedOut) },
    )
}

@Composable
fun ProfileContent(
    state: ProfileState,
    onOpenHealthConnect: () -> Unit = {},
    onReminderEnabledChange: (Boolean) -> Unit = {},
    onReminderTimeChange: (Int, Int) -> Unit = { _, _ -> },
    onLogout: () -> Unit,
) {
    var showConfirmation by remember { mutableStateOf(false) }
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text("Perfil", style = MaterialTheme.typography.headlineSmall)
        if (state.isLoading) {
            CircularProgressIndicator()
        } else {
            Text("Correo", style = MaterialTheme.typography.labelLarge)
            Text(state.email ?: "No disponible")
            Text("Encuesta inicial", style = MaterialTheme.typography.labelLarge)
            Text(
                when (state.onboardingStatus) {
                    OnboardingStatus.COMPLETED -> "Completada"
                    OnboardingStatus.PENDING -> "Pendiente"
                    null -> "No disponible"
                }
            )
            Text("Sincronización de actividad", style = MaterialTheme.typography.labelLarge)
            Text(
                syncStatusText(
                    pendingCount = state.eventPendingCount,
                    errorCount = state.eventErrorCount,
                )
            )
            Text(
                state.eventLastSuccessfulSyncEpochMillis?.let {
                    "Última sincronización: ${formatSyncTime(it)}"
                } ?: "Última sincronización: no disponible",
                style = MaterialTheme.typography.bodySmall,
            )
            Text("Datos de salud", style = MaterialTheme.typography.labelLarge)
            Text(
                syncStatusText(
                    pendingCount = state.healthPendingCount,
                    errorCount = state.healthBlockedCount,
                )
            )
            OutlinedButton(
                onClick = onOpenHealthConnect,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Configurar Health Connect") }
            Text("Recordatorio diario", style = MaterialTheme.typography.labelLarge)
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Recordarme si no registré actividades")
                    Text(
                        "La entrega puede retrasarse por el ahorro de batería.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(
                    checked = state.reminderEnabled,
                    onCheckedChange = onReminderEnabledChange,
                )
            }
            OutlinedButton(
                onClick = {
                    TimePickerDialog(
                        context,
                        { _, hour, minute -> onReminderTimeChange(hour, minute) },
                        state.reminderHour,
                        state.reminderMinute,
                        false,
                    ).show()
                },
                enabled = state.reminderEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Hora: ${formatReminderTime(state.reminderHour, state.reminderMinute)}")
            }
            OutlinedButton(
                onClick = { showConfirmation = true },
                enabled = !state.isLoggingOut,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (state.isLoggingOut) "Cerrando sesión…" else "Cerrar sesión") }
        }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }

    if (showConfirmation) {
        AlertDialog(
            onDismissRequest = { showConfirmation = false },
            title = { Text("Cerrar sesión") },
            text = { Text("Los registros pendientes permanecerán guardados en este dispositivo.") },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmation = false
                    onLogout()
                }) { Text("Cerrar sesión") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmation = false }) { Text("Cancelar") }
            },
        )
    }
}

private fun syncStatusText(pendingCount: Int, errorCount: Int): String {
    val details = buildList {
        if (pendingCount > 0) {
            add(if (pendingCount == 1) "1 pendiente de sincronizar" else "$pendingCount pendientes de sincronizar")
        }
        if (errorCount > 0) {
            add(if (errorCount == 1) "1 requiere revisión" else "$errorCount requieren revisión")
        }
    }
    return if (details.isEmpty()) "Sin registros pendientes" else details.joinToString(" · ")
}

private fun formatSyncTime(epochMillis: Long): String =
    DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", Locale.US)
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(epochMillis))

private fun formatReminderTime(hour: Int, minute: Int): String =
    java.time.LocalTime.of(hour, minute)
        .format(DateTimeFormatter.ofPattern("hh:mm a", Locale.US))
