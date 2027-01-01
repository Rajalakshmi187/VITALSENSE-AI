package com.example

import com.example.alerts.ConsecutiveAlertTracker
import com.example.domain.model.AlertLimits
import com.example.domain.model.BadgeEvaluator
import com.example.domain.model.DataSource
import com.example.domain.model.Goal
import com.example.domain.model.HealthReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertsAndBadgesTest {

    private val defaultLimits = AlertLimits(
        hrLow = 50,
        hrHigh = 100,
        systolicHigh = 140,
        diastolicHigh = 90
    )

    private fun sampleReading(
        timestamp: Long = 1_700_000_000_000L,
        heartRate: Int? = 72,
        systolic: Int? = 120,
        diastolic: Int? = 78,
        steps: Int? = null,
        sleepHours: Double? = null,
        source: DataSource = DataSource.MANUAL
    ) = HealthReading(
        timestamp = timestamp,
        heartRate = heartRate,
        systolic = systolic,
        diastolic = diastolic,
        steps = steps,
        sleepHours = sleepHours,
        source = source
    )

    @Test
    fun singleAbnormalReadingDoesNotAlert() {
        val tracker = ConsecutiveAlertTracker()
        val highHr = sampleReading(heartRate = 112, systolic = 120, diastolic = 78)
        assertNull(tracker.evaluate(highHr, defaultLimits))
        assertEquals(1, tracker.consecutiveAbnormalHr)
    }

    @Test
    fun twoConsecutiveAbnormalHrReadingsAlert() {
        val tracker = ConsecutiveAlertTracker()
        val highHr = sampleReading(heartRate = 115, systolic = 120, diastolic = 78)
        assertNull(tracker.evaluate(highHr, defaultLimits))
        val alert = tracker.evaluate(highHr, defaultLimits)
        assertNotNull(alert)
        assertFalse(alert!!.isCritical)
        assertTrue(alert.title.contains("Heart Rate"))
    }

    @Test
    fun normalReadingResetsConsecutiveCounter() {
        val tracker = ConsecutiveAlertTracker()
        val highHr = sampleReading(heartRate = 115, systolic = 120, diastolic = 78)
        val normalHr = sampleReading(heartRate = 72, systolic = 118, diastolic = 76)
        assertNull(tracker.evaluate(highHr, defaultLimits))
        assertNull(tracker.evaluate(normalHr, defaultLimits))
        assertEquals(0, tracker.consecutiveAbnormalHr)
        assertNull(tracker.evaluate(highHr, defaultLimits))
    }

    @Test
    fun twoConsecutiveElevatedBpReadingsAlert() {
        val tracker = ConsecutiveAlertTracker()
        val highBp = sampleReading(heartRate = 74, systolic = 145, diastolic = 92)
        assertNull(tracker.evaluate(highBp, defaultLimits))
        val alert = tracker.evaluate(highBp, defaultLimits)
        assertNotNull(alert)
        assertFalse(alert!!.isCritical)
        assertTrue(alert.title.contains("Blood Pressure"))
    }

    @Test
    fun hypertensiveCrisisAlertsImmediatelyAsCritical() {
        val tracker = ConsecutiveAlertTracker()
        val crisis = sampleReading(heartRate = 88, systolic = 185, diastolic = 122)
        val alert = tracker.evaluate(crisis, defaultLimits)
        assertNotNull(alert)
        assertTrue(alert!!.isCritical)
        assertTrue(alert.message.contains("180/120"))
    }

    @Test
    fun badgeEvaluatorComputesStreakAndEarnedBadges() {
        val now = System.currentTimeMillis()
        val dayMs = 24L * 60L * 60L * 1000L
        val readings = listOf(
            sampleReading(timestamp = now, heartRate = 70, systolic = null, diastolic = null, steps = 9500, sleepHours = 7.5, source = DataSource.MANUAL),
            sampleReading(timestamp = now - dayMs, heartRate = 72, systolic = null, diastolic = null, steps = 8200, sleepHours = 8.0, source = DataSource.HEALTH_CONNECT),
            sampleReading(timestamp = now - 2 * dayMs, heartRate = 69, systolic = null, diastolic = null, steps = 8100, sleepHours = 7.2, source = DataSource.DEMO)
        )
        val result = BadgeEvaluator.evaluate(
            readings = readings,
            goal = Goal(dailySteps = 8000, sleepHours = 7.0),
            hasCloudAccount = true
        )
        assertEquals(3, result.currentStreakDays)
        assertEquals(1, result.manualReadings)
        assertTrue(result.badges.first { it.id == "first_log" }.earned)
        assertTrue(result.badges.first { it.id == "streak_3" }.earned)
        assertFalse(result.badges.first { it.id == "streak_7" }.earned)
        assertTrue(result.badges.first { it.id == "step_hero" }.earned)
        assertTrue(result.badges.first { it.id == "sleep_champ" }.earned)
        assertTrue(result.badges.first { it.id == "cloud_sync" }.earned)
        assertTrue(result.badges.first { it.id == "hc_linked" }.earned)
    }
}
