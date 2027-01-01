package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.domain.model.HealthReading
import com.example.domain.model.RiskLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val PREFS_NAME = "vitalsense_widget_cache"
private const val KEY_HR = "latest_hr"
private const val KEY_STEPS = "latest_steps"
private const val KEY_RISK = "latest_risk"
private const val KEY_UPDATED = "latest_updated"

class VitalSenseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateWidgetCache(
            context: Context,
            latestReading: HealthReading?,
            riskLevel: RiskLevel?
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val timeLabel = latestReading?.let {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it.timestamp))
            } ?: ""
            prefs.edit()
                .putString(KEY_HR, latestReading?.heartRate?.let { "$it bpm" } ?: "No data")
                .putString(
                    KEY_STEPS,
                    latestReading?.steps?.let { String.format(Locale.getDefault(), "%,d", it) } ?: "No data"
                )
                .putString(KEY_RISK, riskLevel?.label ?: "Low")
                .putString(KEY_UPDATED, if (timeLabel.isNotEmpty()) "Updated $timeLabel" else "Tap to open")
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, VitalSenseWidgetProvider::class.java))
            ids.forEach { id -> updateSingleWidget(context, manager, id) }
        }

        private fun updateSingleWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val hrText = prefs.getString(KEY_HR, "No data") ?: "No data"
            val stepsText = prefs.getString(KEY_STEPS, "No data") ?: "No data"
            val riskText = prefs.getString(KEY_RISK, "Low") ?: "Low"
            val updatedText = prefs.getString(KEY_UPDATED, "Tap to open VitalSense AI") ?: "Tap to open"

            val riskColor = when (riskText) {
                "High" -> Color.parseColor("#B91C1C")
                "Moderate" -> Color.parseColor("#B45309")
                else -> Color.parseColor("#15803D")
            }

            val views = RemoteViews(context.packageName, R.layout.widget_vitalsense).apply {
                setTextViewText(R.id.widget_hr_value, hrText)
                setTextViewText(R.id.widget_steps_value, stepsText)
                setTextViewText(R.id.widget_risk_label, riskText)
                setTextColor(R.id.widget_risk_label, riskColor)
                setTextViewText(R.id.widget_updated, updatedText)

                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }
            manager.updateAppWidget(widgetId, views)
        }
    }
}
