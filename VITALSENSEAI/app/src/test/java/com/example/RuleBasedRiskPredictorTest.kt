package com.example

import com.example.alerts.ConsecutiveAlertTracker
import com.example.domain.model.AlertLimits
import com.example.domain.model.DataSource
import com.example.domain.model.HealthReading
import com.example.domain.model.RiskLevel
import com.example.domain.model.UserProfile
import com.example.domain.predictor.RuleBasedRiskPredictor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleBasedRiskPredictorTest {

    private val predictor = RuleBasedRiskPredictor()

    private fun reading(
        hr: Int? = 70,
        sys: Int? = 118,
        dia: Int? = 76,
        steps: Int? = 8500,
        sleep: Double? = 7.5
    ) = HealthReading(
        timestamp = 1_000_000L,
        heartRate = hr,
        systolic = sys,
        diastolic = dia,
        steps = steps,
        sleepHours = sleep,
        source = DataSource.MANUAL
    )

    @Test
    fun healthyProfileAndNormalVitalsProduceLowRisk() {
        val profile = UserProfile(age = 28, heightCm = 175.0, weightKg = 70.0)
        val result = predictor.predict(profile, reading(), sevenDayAvgHeartRate = 70.0)
        assertEquals(RiskLevel.LOW, result.riskLevel)
        assertEquals("Rule-based estimate, not a diagnosis", result.disclaimer)
        assertTrue(result.factors.isEmpty())
    }

    @Test
    fun bloodPressureWeightedMostHeavily() {
        val profile = UserProfile(age = 30, heightCm = 175.0, weightKg = 70.0)
        val bpOnly = predictor.predict(profile, reading(sys = 146, dia = 92), 70.0)
        val hrOnly = predictor.predict(profile, reading(hr = 112), 70.0)
        assertTrue(bpOnly.riskScore > hrOnly.riskScore)
        assertEquals(RiskLevel.MODERATE, bpOnly.riskLevel)
    }

    @Test
    fun hypertensiveCrisisAndCombinedFactorsProduceHighRisk() {
        val profile = UserProfile(age = 62, heightCm = 165.0, weightKg = 92.0) // BMI > 30
        val result = predictor.predict(
            profile,
            reading(hr = 115, sys = 186, dia = 124, steps = 2100, sleep = 4.8),
            sevenDayAvgHeartRate = 74.0
        )
        assertEquals(RiskLevel.HIGH, result.riskLevel)
        assertTrue(result.stressScore >= 60)
        assertTrue(result.factors.first().title.contains("Blood Pressure"))
    }

    @Test
    fun lowHeartRateAndShortSleepAddPoints() {
        val profile = UserProfile(age = 35, heightCm = 175.0, weightKg = 72.0)
        val result = predictor.predict(profile, reading(hr = 45, sleep = 5.0), 68.0)
        assertTrue(result.riskScore >= 20)
        assertEquals(RiskLevel.MODERATE, result.riskLevel)
    }

    @Test
    fun alertsTriggerOnlyAfterTwoConsecutiveAbnormalReadings() {
        val tracker = ConsecutiveAlertTracker()
        val limits = AlertLimits(hrLow = 50, hrHigh = 100, systolicHigh = 140, diastolicHigh = 90)

        // First abnormal HR: no alert yet
        assertNull(tracker.evaluate(reading(hr = 112), limits))
        // Second consecutive abnormal HR: fires alert
        assertNotNull(tracker.evaluate(reading(hr = 110), limits))
        // Normal HR resets counter
        assertNull(tracker.evaluate(reading(hr = 72), limits))
        assertEquals(0, tracker.consecutiveAbnormalHr)

        // First elevated BP: no alert yet
        assertNull(tracker.evaluate(reading(sys = 144, dia = 92), limits))
        // Second consecutive elevated BP: fires alert
        assertNotNull(tracker.evaluate(reading(sys = 148, dia = 94), limits))
    }

    @Test
    fun hypertensiveCrisisAlertsImmediately() {
        val tracker = ConsecutiveAlertTracker()
        val limits = AlertLimits()
        val event = tracker.evaluate(reading(sys = 185, dia = 122), limits)
        assertNotNull(event)
        assertTrue(event!!.isCritical)
    }
}
