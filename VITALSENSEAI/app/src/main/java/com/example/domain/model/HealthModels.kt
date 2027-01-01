package com.example.domain.model

import kotlin.math.roundToInt

enum class Gender(val displayLabel: String) {
    FEMALE("Female"),
    MALE("Male"),
    OTHER("Other"),
    PREFER_NOT_TO_SAY("Prefer not to say")
}

enum class ActivityLevel(val displayLabel: String, val riskAdjustment: Int) {
    SEDENTARY("Sedentary", 2),
    LIGHT("Light", 1),
    MODERATE("Moderate", 0),
    ACTIVE("Active", 0)
}

enum class DataSource(val displayLabel: String) {
    DEMO("Demo"),
    MANUAL("Manual"),
    HEALTH_CONNECT("Health Connect")
}

enum class RiskLevel(val label: String) {
    LOW("Low"),
    MODERATE("Moderate"),
    HIGH("High")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class DemoScenario(val label: String) {
    NORMAL("Normal"),
    STRESSED("Stressed"),
    HIGH_RISK("High Risk")
}

enum class MetricType(val routeKey: String, val displayLabel: String, val unit: String) {
    HEART_RATE("heart_rate", "Heart Rate", "bpm"),
    BLOOD_PRESSURE("blood_pressure", "Blood Pressure", "mmHg"),
    STEPS("steps", "Steps", "steps"),
    SLEEP("sleep", "Sleep", "hrs");

    companion object {
        fun fromRouteKey(key: String?): MetricType =
            entries.firstOrNull { it.routeKey == key } ?: HEART_RATE
    }
}

enum class TrendPeriod(val label: String, val durationMs: Long) {
    DAY("Day", 24L * 60L * 60L * 1000L),
    WEEK("Week", 7L * 24L * 60L * 60L * 1000L),
    MONTH("Month", 30L * 24L * 60L * 60L * 1000L)
}

enum class HistoryDateFilter(val label: String) {
    ALL("All"),
    TODAY("Today"),
    WEEK("7 Days"),
    MONTH("30 Days")
}

enum class BmiCategory(val label: String, val riskLevel: RiskLevel) {
    UNDERWEIGHT("Underweight", RiskLevel.MODERATE),
    NORMAL("Normal", RiskLevel.LOW),
    OVERWEIGHT("Overweight", RiskLevel.MODERATE),
    OBESE("Obese", RiskLevel.HIGH)
}

data class AlertLimits(
    val hrLow: Int = 50,
    val hrHigh: Int = 100,
    val systolicHigh: Int = 140,
    val diastolicHigh: Int = 90
)

data class UserProfile(
    val name: String = "",
    val age: Int = 0,
    val gender: Gender = Gender.PREFER_NOT_TO_SAY,
    val heightCm: Double = 0.0,
    val weightKg: Double = 0.0,
    val activityLevel: ActivityLevel = ActivityLevel.MODERATE,
    val emergencyName: String = "",
    val emergencyPhone: String = "",
    val isCompleted: Boolean = false
) {
    val bmi: Double?
        get() = if (heightCm in 50.0..250.0 && weightKg in 10.0..300.0) {
            val heightM = heightCm / 100.0
            ((weightKg / (heightM * heightM)) * 10.0).roundToInt() / 10.0
        } else null

    val bmiCategory: BmiCategory?
        get() = bmi?.let { value ->
            when {
                value < 18.5 -> BmiCategory.UNDERWEIGHT
                value < 25.0 -> BmiCategory.NORMAL
                value < 30.0 -> BmiCategory.OVERWEIGHT
                else -> BmiCategory.OBESE
            }
        }
}

data class HealthReading(
    val id: Long = 0L,
    val timestamp: Long,
    val heartRate: Int?,
    val systolic: Int?,
    val diastolic: Int?,
    val steps: Int?,
    val sleepHours: Double?,
    val source: DataSource
) {
    val isHypertensiveCrisis: Boolean
        get() = (systolic != null && systolic > 180) || (diastolic != null && diastolic > 120)

    val bloodPressureFormatted: String?
        get() = if (systolic != null && diastolic != null) "$systolic/$diastolic" else null
}

data class Goal(
    val dailySteps: Int = 8000,
    val sleepHours: Double = 8.0
)

data class RiskFactor(
    val title: String,
    val detail: String,
    val points: Int,
    val suggestion: String
)

data class PredictionResult(
    val timestamp: Long,
    val riskLevel: RiskLevel,
    val riskScore: Int,
    val stressScore: Int,
    val factors: List<RiskFactor>,
    val disclaimer: String = "Rule-based estimate, not a diagnosis"
)

data class StoredPrediction(
    val id: Long,
    val timestamp: Long,
    val riskLevel: RiskLevel,
    val riskScore: Int,
    val stressScore: Int,
    val factorsSummary: String
)

data class WeeklySummary(
    val avgHeartRate: Double?,
    val minHeartRate: Int?,
    val maxHeartRate: Int?,
    val avgSystolic: Double?,
    val avgDiastolic: Double?,
    val avgSteps: Double?,
    val avgSleepHours: Double?,
    val readingCount: Int
)

data class ReadingValidationResult(
    val heartRate: Int? = null,
    val systolic: Int? = null,
    val diastolic: Int? = null,
    val steps: Int? = null,
    val sleepHours: Double? = null,
    val heartRateError: String? = null,
    val systolicError: String? = null,
    val diastolicError: String? = null,
    val stepsError: String? = null,
    val sleepError: String? = null,
    val formError: String? = null
) {
    val isValid: Boolean
        get() = heartRateError == null &&
            systolicError == null &&
            diastolicError == null &&
            stepsError == null &&
            sleepError == null &&
            formError == null
}

object VitalValidation {
    const val MIN_HR = 30
    const val MAX_HR = 220
    const val MIN_SYSTOLIC = 70
    const val MAX_SYSTOLIC = 250
    const val MIN_DIASTOLIC = 40
    const val MAX_DIASTOLIC = 150
    const val MIN_SLEEP = 0.0
    const val MAX_SLEEP = 16.0
    const val MIN_STEPS = 0
    const val MAX_STEPS = 100_000

    fun isValidHeartRate(hr: Int): Boolean = hr in MIN_HR..MAX_HR

    fun isValidBloodPressure(systolic: Int, diastolic: Int): Boolean =
        systolic in MIN_SYSTOLIC..MAX_SYSTOLIC &&
            diastolic in MIN_DIASTOLIC..MAX_DIASTOLIC &&
            diastolic < systolic

    fun isValidSleep(hours: Double): Boolean = hours in MIN_SLEEP..MAX_SLEEP

    fun isValidSteps(steps: Int): Boolean = steps in MIN_STEPS..MAX_STEPS

    fun isValidPhone(phone: String): Boolean {
        val digits = phone.filter { it.isDigit() }
        return phone.isBlank() || digits.length in 7..15
    }

    /**
     * Validates raw text inputs for manual reading entry/editing.
     * Blank fields become null (displayed as "No data") — missing values are never invented.
     */
    fun validateReadingInput(
        heartRateText: String,
        systolicText: String,
        diastolicText: String,
        stepsText: String,
        sleepText: String
    ): ReadingValidationResult {
        val hrRaw = heartRateText.trim()
        val sysRaw = systolicText.trim()
        val diaRaw = diastolicText.trim()
        val stepsRaw = stepsText.trim()
        val sleepRaw = sleepText.trim()

        var hrVal: Int? = null
        var hrErr: String? = null
        if (hrRaw.isNotEmpty()) {
            val parsed = hrRaw.toIntOrNull()
            if (parsed == null || !isValidHeartRate(parsed)) {
                hrErr = "Enter heart rate between $MIN_HR and $MAX_HR bpm."
            } else {
                hrVal = parsed
            }
        }

        var sysVal: Int? = null
        var sysErr: String? = null
        var diaVal: Int? = null
        var diaErr: String? = null

        val hasSys = sysRaw.isNotEmpty()
        val hasDia = diaRaw.isNotEmpty()
        if (hasSys && !hasDia) {
            diaErr = "Enter diastolic BP as well."
        } else if (!hasSys && hasDia) {
            sysErr = "Enter systolic BP as well."
        }

        if (hasSys) {
            val parsed = sysRaw.toIntOrNull()
            if (parsed == null || parsed !in MIN_SYSTOLIC..MAX_SYSTOLIC) {
                sysErr = "Enter systolic between $MIN_SYSTOLIC and $MAX_SYSTOLIC."
            } else {
                sysVal = parsed
            }
        }
        if (hasDia) {
            val parsed = diaRaw.toIntOrNull()
            if (parsed == null || parsed !in MIN_DIASTOLIC..MAX_DIASTOLIC) {
                diaErr = "Enter diastolic between $MIN_DIASTOLIC and $MAX_DIASTOLIC."
            } else {
                diaVal = parsed
            }
        }
        if (sysVal != null && diaVal != null && diaVal >= sysVal) {
            diaErr = "Diastolic must be below systolic."
        }

        var stepsVal: Int? = null
        var stepsErr: String? = null
        if (stepsRaw.isNotEmpty()) {
            val parsed = stepsRaw.toIntOrNull()
            if (parsed == null || !isValidSteps(parsed)) {
                stepsErr = "Enter steps between $MIN_STEPS and $MAX_STEPS."
            } else {
                stepsVal = parsed
            }
        }

        var sleepVal: Double? = null
        var sleepErr: String? = null
        if (sleepRaw.isNotEmpty()) {
            val parsed = sleepRaw.toDoubleOrNull()
            if (parsed == null || !isValidSleep(parsed)) {
                sleepErr = "Enter sleep between 0 and 16 hours."
            } else {
                sleepVal = parsed
            }
        }

        val allBlank = hrRaw.isEmpty() && !hasSys && !hasDia && stepsRaw.isEmpty() && sleepRaw.isEmpty()
        val formErr = if (allBlank) "Enter at least one health measurement." else null

        return ReadingValidationResult(
            heartRate = hrVal,
            systolic = sysVal,
            diastolic = diaVal,
            steps = stepsVal,
            sleepHours = sleepVal,
            heartRateError = hrErr,
            systolicError = sysErr,
            diastolicError = diaErr,
            stepsError = stepsErr,
            sleepError = sleepErr,
            formError = formErr
        )
    }
}
