package com.example.alerts

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.model.AlertLimits
import com.example.domain.model.HealthReading

data class AlertEvent(
    val id: Long = System.currentTimeMillis(),
    val title: String,
    val message: String,
    val isCritical: Boolean
)

/**
 * Pure Kotlin tracker implementing the rule:
 * "Notify for abnormal heart rate or BP only after two readings in a row."
 * Easily unit-tested without Android framework dependencies.
 */
class ConsecutiveAlertTracker {
    var consecutiveAbnormalHr: Int = 0
        private set
    var consecutiveAbnormalBp: Int = 0
        private set

    fun evaluate(reading: HealthReading, limits: AlertLimits): AlertEvent? {
        // Check hypertensive crisis immediately
        if (reading.isHypertensiveCrisis) {
            consecutiveAbnormalBp++
            return AlertEvent(
                title = "Critical Blood Pressure (${reading.bloodPressureFormatted} mmHg)",
                message = "Reading is above 180/120 mmHg. Rest quietly, recheck after a few minutes, and seek medical help. If there is chest pain, breathlessness, weakness, or vision change, call emergency services immediately.",
                isCritical = true
            )
        }

        val hr = reading.heartRate
        if (hr != null) {
            val hrAbnormal = hr > limits.hrHigh || hr < limits.hrLow
            consecutiveAbnormalHr = if (hrAbnormal) consecutiveAbnormalHr + 1 else 0
        }

        val sys = reading.systolic
        val dia = reading.diastolic
        if (sys != null && dia != null) {
            val bpAbnormal = sys >= limits.systolicHigh || dia >= limits.diastolicHigh
            consecutiveAbnormalBp = if (bpAbnormal) consecutiveAbnormalBp + 1 else 0
        }

        if (consecutiveAbnormalBp >= 2) {
            val bpStr = reading.bloodPressureFormatted ?: "elevated"
            return AlertEvent(
                title = "Elevated Blood Pressure (2 in a row)",
                message = "Two consecutive readings reached or exceeded ${limits.systolicHigh}/${limits.diastolicHigh} mmHg (latest: $bpStr). Rest quietly for 5 minutes and recheck.",
                isCritical = false
            )
        }

        if (consecutiveAbnormalHr >= 2 && hr != null) {
            val direction = if (hr > limits.hrHigh) "above ${limits.hrHigh}" else "below ${limits.hrLow}"
            return AlertEvent(
                title = "Abnormal Heart Rate (2 in a row)",
                message = "Two consecutive heart rate readings were $direction bpm (latest: $hr bpm). Hydrate, rest, and consult a clinician if symptoms occur.",
                isCritical = false
            )
        }

        return null
    }

    fun reset() {
        consecutiveAbnormalHr = 0
        consecutiveAbnormalBp = 0
    }
}

class VitalsAlertNotifier(private val context: Context) {

    private val channelId = "vitalsense_health_alerts"

    init {
        ensureChannel()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Vital Health Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts triggered after two consecutive abnormal heart rate or blood pressure readings."
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun postAlert(event: AlertEvent) {
        if (!hasNotificationPermission()) return
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(event.title)
            .setContentText(event.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(event.message))
            .setPriority(
                if (event.isCritical) NotificationCompat.PRIORITY_MAX
                else NotificationCompat.PRIORITY_HIGH
            )
            .setAutoCancel(true)
            .build()

        runCatching {
            val notifId = if (event.isCritical) 9001 else 9002
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }
}
