package com.example.domain.predictor

import com.example.domain.model.HealthReading
import com.example.domain.model.PredictionResult
import com.example.domain.model.RiskFactor
import com.example.domain.model.RiskLevel
import com.example.domain.model.UserProfile
import kotlin.math.roundToInt

/**
 * Abstraction for risk prediction so a TensorFlow Lite model can be swapped in later
 * without changing ViewModels or UI layers.
 */
interface RiskPredictor {
    fun predict(
        profile: UserProfile,
        latestReading: HealthReading?,
        sevenDayAvgHeartRate: Double?
    ): PredictionResult
}

/**
 * Transparent rule-based health risk & stress estimator.
 * Blood pressure is weighted most heavily as requested.
 * Output is always labeled: "Rule-based estimate, not a diagnosis".
 */
class RuleBasedRiskPredictor : RiskPredictor {

    override fun predict(
        profile: UserProfile,
        latestReading: HealthReading?,
        sevenDayAvgHeartRate: Double?
    ): PredictionResult {
        val now = latestReading?.timestamp ?: System.currentTimeMillis()
        val factors = mutableListOf<RiskFactor>()
        var score = 0

        if (latestReading != null) {
            val sys = latestReading.systolic
            val dia = latestReading.diastolic
            if (sys != null && dia != null) {
                when {
                    sys > 180 || dia > 120 -> {
                        score += 45
                        factors.add(
                            RiskFactor(
                                title = "Critical Blood Pressure ($sys/$dia mmHg)",
                                detail = "Above 180/120 mmHg threshold (heavily weighted).",
                                points = 45,
                                suggestion = "Rest quietly and recheck after a few minutes. Seek immediate medical care if you notice chest pain, breathlessness, weakness, or vision change."
                            )
                        )
                    }
                    sys >= 140 || dia >= 90 -> {
                        score += 32
                        factors.add(
                            RiskFactor(
                                title = "Elevated Blood Pressure ($sys/$dia mmHg)",
                                detail = "At or above 140/90 mmHg (heavily weighted).",
                                points = 32,
                                suggestion = "Sit calmly for 5 minutes, recheck your reading, reduce sodium intake, and share persistent elevations with your doctor."
                            )
                        )
                    }
                }
            }

            val hr = latestReading.heartRate
            if (hr != null) {
                when {
                    hr > 100 -> {
                        score += 18
                        factors.add(
                            RiskFactor(
                                title = "High Resting Heart Rate ($hr bpm)",
                                detail = "Above 100 bpm.",
                                points = 18,
                                suggestion = "Pause, hydrate, and try slow deep breathing for 2 minutes. Avoid excess caffeine."
                            )
                        )
                    }
                    hr < 50 -> {
                        score += 14
                        factors.add(
                            RiskFactor(
                                title = "Low Resting Heart Rate ($hr bpm)",
                                detail = "Below 50 bpm.",
                                points = 14,
                                suggestion = "If you feel dizzy or fatigued, check in with a healthcare professional."
                            )
                        )
                    }
                }
            }

            val sleep = latestReading.sleepHours
            if (sleep != null && sleep < 6.0) {
                score += 14
                factors.add(
                    RiskFactor(
                        title = "Short Sleep (${formatOneDecimal(sleep)} hrs)",
                        detail = "Under 6 hours of sleep.",
                        points = 14,
                        suggestion = "Aim for 7–8 hours tonight with a consistent wind-down routine and reduced screen time."
                    )
                )
            }

            val steps = latestReading.steps
            if (steps != null && steps < 4000) {
                score += 10
                factors.add(
                    RiskFactor(
                        title = "Low Daily Steps ($steps)",
                        detail = "Under 4,000 steps recorded.",
                        points = 10,
                        suggestion = "Take a brisk 15-minute walk to boost circulation and meet your daily activity target."
                    )
                )
            }
        }

        val bmi = profile.bmi
        if (bmi != null && bmi >= 30.0) {
            score += 14
            factors.add(
                RiskFactor(
                    title = "BMI in Obese Range (${formatOneDecimal(bmi)})",
                    detail = "BMI of 30.0 or higher.",
                    points = 14,
                    suggestion = "Focus on gradual sustainable activity and balanced meals with guidance from a clinician."
                )
            )
        }

        if (profile.age > 55) {
            score += 10
            factors.add(
                RiskFactor(
                    title = "Age Factor (${profile.age} yrs)",
                    detail = "Age above 55 adds baseline cardiovascular awareness.",
                    points = 10,
                    suggestion = "Keep regular routine check-ups and track blood pressure trends consistently."
                )
            )
        }

        val clampedScore = score.coerceIn(0, 100)
        val riskLevel = when {
            clampedScore >= 45 -> RiskLevel.HIGH
            clampedScore >= 20 -> RiskLevel.MODERATE
            else -> RiskLevel.LOW
        }

        // Stress score (0–100) derived from raised HR vs user's 7-day average and short sleep
        val stressScore = computeStressScore(latestReading, sevenDayAvgHeartRate)

        return PredictionResult(
            timestamp = now,
            riskLevel = riskLevel,
            riskScore = clampedScore,
            stressScore = stressScore,
            factors = factors.sortedByDescending { it.points }
        )
    }

    private fun computeStressScore(
        reading: HealthReading?,
        sevenDayAvgHr: Double?
    ): Int {
        if (reading == null) return 0
        var stress = 22.0

        val hr = reading.heartRate
        if (hr != null) {
            val baseline = sevenDayAvgHr ?: 70.0
            val hrDelta = hr - baseline
            if (hrDelta > 0) {
                stress += hrDelta * 2.2
            } else {
                stress += hrDelta * 0.5
            }
            if (hr > 95) {
                stress += (hr - 95) * 0.8
            }
        }

        val sleep = reading.sleepHours
        if (sleep != null && sleep < 7.0) {
            stress += (7.0 - sleep) * 9.5
        }

        return stress.roundToInt().coerceIn(0, 100)
    }

    private fun formatOneDecimal(value: Double): String =
        ((value * 10.0).roundToInt() / 10.0).toString()
}
