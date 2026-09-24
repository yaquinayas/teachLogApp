package co.edu.unicauca.teachlog.data.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import co.edu.unicauca.teachlog.R
import co.edu.unicauca.teachlog.core.auth.JwtClaimsReader
import co.edu.unicauca.teachlog.core.datastore.ReminderDataStore
import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import co.edu.unicauca.teachlog.data.local.DatabaseFactory
import co.edu.unicauca.teachlog.presentation.MainActivity
import java.time.LocalDate
import java.time.ZoneId

class DailyReminderWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val teacherId = inputData.getString(KEY_TEACHER_ID) ?: return Result.success()
        val settings = ReminderDataStore(applicationContext).get(teacherId)
        if (!settings.enabled) return Result.success()

        val currentTeacher = TokenDataStore(applicationContext).getTokenOnce()
            ?.let(JwtClaimsReader()::subject)
        if (currentTeacher != teacherId) return Result.success()

        val zone = ZoneId.systemDefault()
        val start = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        if (DatabaseFactory.create(applicationContext).sessionDao()
                .countOverlappingDay(teacherId, start, end) == 0
        ) {
            showNotification()
        }
        WorkManagerDailyReminderScheduler(applicationContext)
            .schedule(teacherId, settings.hour, settings.minute)
        return Result.success()
    }

    private fun showNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val reminderVibrationPattern = longArrayOf(0, 250, 150, 250)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Recordatorios de registro",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Avisos diarios cuando no existen actividades registradas"
            enableVibration(true)
            vibrationPattern = reminderVibrationPattern
            enableLights(true)
            lightColor = Color.GREEN
            setSound(
                soundUri,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
        }
        manager.createNotificationChannel(channel)
        val intent = Intent(applicationContext, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_RETROSPECTIVE, true)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pendingIntent = PendingIntent.getActivity(
            applicationContext, NOTIFICATION_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_nav_history)
                .setContentTitle("Registro diario pendiente")
                .setContentText(NOTIFICATION_TEXT)
                .setStyle(NotificationCompat.BigTextStyle().bigText(NOTIFICATION_TEXT))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setSound(soundUri)
                .setVibrate(reminderVibrationPattern)
                .setLights(Color.GREEN, 1_000, 1_000)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .build(),
        )
    }

    companion object {
        const val KEY_TEACHER_ID = "teacher_id"
        private const val CHANNEL_ID = "daily_activity_reminders_v2"
        private const val NOTIFICATION_ID = 2001
        private const val NOTIFICATION_TEXT =
            "¿Realizaste actividades docentes hoy? Registra el tiempo que te falte."
    }
}
