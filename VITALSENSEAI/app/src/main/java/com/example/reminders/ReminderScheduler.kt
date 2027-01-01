package com.example.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.data.local.VitalSenseDatabase
import com.example.data.repository.ReminderRepository
import com.example.domain.model.Reminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val REMINDER_CHANNEL_ID = "vitalsense_reminders"
private const val KEY_REMINDER_ID = "reminder_id"

object ReminderScheduler {

    private fun uniqueWorkName(reminderId: Long) = "vitalsense_reminder_$reminderId"

    fun schedule(context: Context, reminder: Reminder) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!reminder.enabled || reminder.id <= 0L) {
            workManager.cancelUniqueWork(uniqueWorkName(reminder.id))
            return
        }
        val delayMs = computeNextTriggerDelayMs(reminder.hour, reminder.minute, reminder.repeatDays)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_REMINDER_ID to reminder.id))
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName(reminder.id),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancel(context: Context, reminderId: Long) {
        WorkManager.getInstance(context.applicationContext)
            .cancelUniqueWork(uniqueWorkName(reminderId))
    }

    suspend fun rescheduleAllFromDb(context: Context) {
        val db = VitalSenseDatabase.getInstance(context.applicationContext)
        val repo = ReminderRepository(db.reminderDao())
        repo.getEnabledReminders().forEach { reminder ->
            schedule(context, reminder)
        }
    }

    fun showNotification(context: Context, reminder: Reminder) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            reminder.id.toInt(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "${reminder.type.label} Reminder"
        val body = reminder.title.ifBlank { "Time for your scheduled ${reminder.type.label.lowercase()} check-in." }

        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        runCatching {
            val notifId = 5000 + (reminder.id.toInt().coerceAtLeast(1) % 4000)
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                "Medication & Water Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled reminders for medication, hydration, and vitals check-ins."
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    private fun computeNextTriggerDelayMs(
        hour: Int,
        minute: Int,
        repeatDays: Set<Int>
    ): Long {
        val now = Calendar.getInstance()
        val allowed = repeatDays.ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }
        for (offset in 0..7) {
            val candidate = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dayOfWeek = candidate.get(Calendar.DAY_OF_WEEK)
            if (dayOfWeek in allowed && candidate.timeInMillis > now.timeInMillis + 5_000L) {
                return candidate.timeInMillis - now.timeInMillis
            }
        }
        return TimeUnit.DAYS.toMillis(1)
    }
}

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val reminderId = inputData.getLong(KEY_REMINDER_ID, -1L)
        if (reminderId <= 0L) return Result.success()

        val db = VitalSenseDatabase.getInstance(applicationContext)
        val repo = ReminderRepository(db.reminderDao())
        val reminder = repo.getReminderById(reminderId) ?: return Result.success()
        if (!reminder.enabled) return Result.success()

        ReminderScheduler.showNotification(applicationContext, reminder)
        // Automatically enqueue the next occurrence based on repeatDays.
        ReminderScheduler.schedule(applicationContext, reminder)
        return Result.success()
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    ReminderScheduler.rescheduleAllFromDb(context.applicationContext)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
