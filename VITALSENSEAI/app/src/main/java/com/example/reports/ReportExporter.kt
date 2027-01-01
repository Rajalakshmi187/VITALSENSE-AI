package com.example.reports

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.domain.model.HealthReading
import com.example.domain.model.PredictionResult
import com.example.domain.model.UserProfile
import com.example.domain.model.WeeklySummary
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {

    private fun reportsDir(context: Context): File {
        val dir = File(context.cacheDir, "reports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun generateAndShareWeeklyPdf(
        context: Context,
        profile: UserProfile,
        summary: WeeklySummary,
        readings: List<HealthReading>,
        prediction: PredictionResult?
    ): Result<String> = runCatching {
        val sevenDaysAgo = System.currentTimeMillis() - (7L * 24L * 60L * 60L * 1000L)
        val weekReadings = readings.filter { it.timestamp >= sevenDaysAgo }.sortedBy { it.timestamp }

        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 points
        val page = pdf.startPage(pageInfo)
        val c = page.canvas

        val tealPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0A6E73") }
        val softCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F1F8F8") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBE0DF")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6F3F2")
            textSize = 11f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0A4F53")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 10.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 9.5f
        }
        val metricPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 15f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        // Header Banner
        c.drawRect(0f, 0f, 595f, 88f, tealPaint)
        c.drawText("VitalSense AI — Weekly Health Report", 32f, 40f, titlePaint)
        val dateStr = SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date())
        c.drawText("Generated $dateStr · ${weekReadings.size} readings analyzed", 32f, 62f, subWhitePaint)

        // Patient Summary Box
        var y = 112f
        val profileRect = RectF(32f, y, 563f, y + 66f)
        c.drawRoundRect(profileRect, 12f, 12f, softCardPaint)
        c.drawRoundRect(profileRect, 12f, 12f, borderPaint)
        c.drawText("Profile Summary", 48f, y + 20f, headingPaint)
        val nameText = profile.name.ifBlank { "Guest User" }
        val ageText = if (profile.age > 0) "${profile.age} yrs" else "Age: No data"
        val bmiText = profile.bmi?.let { "BMI $it (${profile.bmiCategory?.label.orEmpty()})" } ?: "BMI: No data"
        c.drawText("$nameText · $ageText · ${profile.activityLevel.displayLabel} · $bmiText", 48f, y + 40f, bodyPaint)
        val emergencyText = if (profile.emergencyPhone.isNotBlank()) {
            "SOS Contact: ${profile.emergencyName.ifBlank { "Emergency" }} (${profile.emergencyPhone})"
        } else "SOS Contact: Not configured"
        c.drawText(emergencyText, 48f, y + 55f, mutedPaint)

        // 4 Summary Tiles
        y += 86f
        val tileW = (531f - 24f) / 4f
        val hrStr = summary.avgHeartRate?.let { "${it.toInt()} bpm" } ?: "No data"
        val bpStr = if (summary.avgSystolic != null && summary.avgDiastolic != null) {
            "${summary.avgSystolic.toInt()}/${summary.avgDiastolic.toInt()}"
        } else "No data"
        val stepsStr = summary.avgSteps?.let { "${it.toInt()}" } ?: "No data"
        val sleepStr = summary.avgSleepHours?.let { String.format(Locale.US, "%.1f hrs", it) } ?: "No data"
        val tiles = listOf(
            "Avg Heart Rate" to hrStr,
            "Avg BP (mmHg)" to bpStr,
            "Avg Daily Steps" to stepsStr,
            "Avg Sleep" to sleepStr
        )
        tiles.forEachIndexed { idx, (label, value) ->
            val left = 32f + idx * (tileW + 8f)
            val rect = RectF(left, y, left + tileW, y + 56f)
            c.drawRoundRect(rect, 10f, 10f, softCardPaint)
            c.drawRoundRect(rect, 10f, 10f, borderPaint)
            c.drawText(label, left + 10f, y + 20f, mutedPaint)
            c.drawText(value, left + 10f, y + 42f, metricPaint)
        }

        // Rule-based Risk Estimate Box
        y += 74f
        val riskRect = RectF(32f, y, 563f, y + 66f)
        c.drawRoundRect(riskRect, 12f, 12f, softCardPaint)
        c.drawRoundRect(riskRect, 12f, 12f, borderPaint)
        val riskTitle = prediction?.let {
            "Rule-Based Risk Estimate: ${it.riskLevel.label} (${it.riskScore}/100) · Stress ${it.stressScore}/100"
        } ?: "Rule-Based Risk Estimate: No data"
        c.drawText(riskTitle, 48f, y + 22f, headingPaint)
        val factorLine = prediction?.factors?.takeIf { it.isNotEmpty() }
            ?.joinToString(" | ") { "${it.title} (+${it.points})" }
            ?.take(95)
            ?: "No elevated risk factors detected in the latest reading."
        c.drawText(factorLine, 48f, y + 40f, bodyPaint)
        c.drawText("Rule-based estimate, not a diagnosis.", 48f, y + 56f, mutedPaint)

        // Heart Rate Line Chart
        y += 88f
        c.drawText("Heart Rate Trend (7 Days)", 32f, y, headingPaint)
        y += 10f
        drawLineChart(
            canvas = c,
            rect = RectF(32f, y, 563f, y + 120f),
            values = weekReadings.takeLast(28).mapNotNull { it.heartRate?.toFloat() },
            lineColor = Color.parseColor("#E11D48"),
            unit = "bpm",
            borderPaint = borderPaint,
            mutedPaint = mutedPaint
        )

        // Systolic Blood Pressure Line Chart
        y += 144f
        c.drawText("Systolic Blood Pressure Trend (7 Days)", 32f, y, headingPaint)
        y += 10f
        drawLineChart(
            canvas = c,
            rect = RectF(32f, y, 563f, y + 120f),
            values = weekReadings.takeLast(28).mapNotNull { it.systolic?.toFloat() },
            lineColor = Color.parseColor("#0A6E73"),
            unit = "mmHg",
            borderPaint = borderPaint,
            mutedPaint = mutedPaint
        )

        // Steps Bar Chart
        y += 144f
        c.drawText("Daily Steps Trend (7 Days)", 32f, y, headingPaint)
        y += 10f
        drawBarChart(
            canvas = c,
            rect = RectF(32f, y, 563f, y + 95f),
            values = weekReadings.takeLast(14).mapNotNull { it.steps?.toFloat() },
            barColor = Color.parseColor("#0D9488"),
            borderPaint = borderPaint,
            mutedPaint = mutedPaint
        )

        // Footer Disclaimer
        c.drawText(
            "Medical Disclaimer: VitalSense AI provides educational tracking and rule-based estimates only — not medical diagnosis.",
            32f,
            822f,
            mutedPaint
        )

        pdf.finishPage(page)

        val file = File(reportsDir(context), "VitalSense_Weekly_Report.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()

        shareFile(context, file, "application/pdf", "Share Weekly Health Report")
        "Weekly PDF report ready to share."
    }

    fun exportAndShareCsv(
        context: Context,
        readings: List<HealthReading>
    ): Result<String> = runCatching {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val csv = StringBuilder()
        csv.appendLine("timestamp_ms,date_time,source,heart_rate_bpm,systolic_mmhg,diastolic_mmhg,steps,sleep_hours")
        readings.sortedByDescending { it.timestamp }.forEach { r ->
            csv.appendLine(
                listOf(
                    r.timestamp.toString(),
                    "\"${dateFormat.format(Date(r.timestamp))}\"",
                    r.source.name,
                    r.heartRate?.toString() ?: "",
                    r.systolic?.toString() ?: "",
                    r.diastolic?.toString() ?: "",
                    r.steps?.toString() ?: "",
                    r.sleepHours?.toString() ?: ""
                ).joinToString(",")
            )
        }

        val file = File(reportsDir(context), "VitalSense_Readings.csv")
        file.writeText(csv.toString())

        shareFile(context, file, "text/csv", "Export Readings CSV")
        "Exported ${readings.size} readings to CSV."
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "VitalSense AI Health Export")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun drawLineChart(
        canvas: Canvas,
        rect: RectF,
        values: List<Float>,
        lineColor: Int,
        unit: String,
        borderPaint: Paint,
        mutedPaint: Paint
    ) {
        canvas.drawRoundRect(rect, 8f, 8f, borderPaint)
        if (values.size < 2) {
            canvas.drawText("No sufficient data in this period", rect.left + 16f, rect.centerY(), mutedPaint)
            return
        }
        val pad = 20f
        val minVal = (values.minOrNull() ?: 0f) - 5f
        val maxVal = (values.maxOrNull() ?: 100f) + 5f
        val range = (maxVal - minVal).coerceAtLeast(1f)

        val stepX = (rect.width() - pad * 2f) / (values.size - 1).coerceAtLeast(1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = rect.left + pad + i * stepX
            val ratio = (v - minVal) / range
            val py = rect.bottom - pad - ratio * (rect.height() - pad * 2f)
            if (i == 0) path.moveTo(x, py) else path.lineTo(x, py)
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawPath(path, stroke)
        canvas.drawText("${values.maxOrNull()?.toInt()} $unit", rect.left + 8f, rect.top + 13f, mutedPaint)
        canvas.drawText("${values.minOrNull()?.toInt()} $unit", rect.left + 8f, rect.bottom - 6f, mutedPaint)
    }

    private fun drawBarChart(
        canvas: Canvas,
        rect: RectF,
        values: List<Float>,
        barColor: Int,
        borderPaint: Paint,
        mutedPaint: Paint
    ) {
        canvas.drawRoundRect(rect, 8f, 8f, borderPaint)
        if (values.isEmpty()) {
            canvas.drawText("No step data in this period", rect.left + 16f, rect.centerY(), mutedPaint)
            return
        }
        val pad = 16f
        val maxVal = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
        val slotW = (rect.width() - pad * 2f) / values.size
        val barW = (slotW * 0.62f).coerceAtLeast(4f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = barColor }

        values.forEachIndexed { i, v ->
            val left = rect.left + pad + i * slotW + (slotW - barW) / 2f
            val h = ((v / maxVal) * (rect.height() - pad * 2f)).coerceAtLeast(2f)
            val barRect = RectF(left, rect.bottom - pad - h, left + barW, rect.bottom - pad)
            canvas.drawRoundRect(barRect, 3f, 3f, fill)
        }
    }
}
