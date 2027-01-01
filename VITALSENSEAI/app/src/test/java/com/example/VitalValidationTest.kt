package com.example

import com.example.domain.model.VitalValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VitalValidationTest {

    @Test
    fun heartRateBoundaries() {
        assertTrue(VitalValidation.isValidHeartRate(30))
        assertTrue(VitalValidation.isValidHeartRate(72))
        assertTrue(VitalValidation.isValidHeartRate(220))
        assertFalse(VitalValidation.isValidHeartRate(29))
        assertFalse(VitalValidation.isValidHeartRate(221))
    }

    @Test
    fun bloodPressureBoundariesAndOrder() {
        assertTrue(VitalValidation.isValidBloodPressure(120, 80))
        assertTrue(VitalValidation.isValidBloodPressure(70, 40))
        assertTrue(VitalValidation.isValidBloodPressure(250, 150))
        assertFalse(VitalValidation.isValidBloodPressure(80, 80))
        assertFalse(VitalValidation.isValidBloodPressure(90, 100))
        assertFalse(VitalValidation.isValidBloodPressure(69, 40))
        assertFalse(VitalValidation.isValidBloodPressure(251, 90))
        assertFalse(VitalValidation.isValidBloodPressure(120, 39))
        assertFalse(VitalValidation.isValidBloodPressure(190, 151))
    }

    @Test
    fun sleepAndStepsBoundaries() {
        assertTrue(VitalValidation.isValidSleep(0.0))
        assertTrue(VitalValidation.isValidSleep(7.5))
        assertTrue(VitalValidation.isValidSleep(16.0))
        assertFalse(VitalValidation.isValidSleep(-0.5))
        assertFalse(VitalValidation.isValidSleep(16.1))

        assertTrue(VitalValidation.isValidSteps(0))
        assertTrue(VitalValidation.isValidSteps(10_000))
        assertTrue(VitalValidation.isValidSteps(100_000))
        assertFalse(VitalValidation.isValidSteps(-1))
        assertFalse(VitalValidation.isValidSteps(100_001))
    }

    @Test
    fun partialManualEntryPreservesNullWithoutInventingValues() {
        val result = VitalValidation.validateReadingInput(
            heartRateText = "74",
            systolicText = "",
            diastolicText = "",
            stepsText = "",
            sleepText = ""
        )
        assertTrue(result.isValid)
        assertEquals(74, result.heartRate)
        assertNull(result.systolic)
        assertNull(result.diastolic)
        assertNull(result.steps)
        assertNull(result.sleepHours)
    }

    @Test
    fun allBlankRejected() {
        val result = VitalValidation.validateReadingInput("", "", "", "", "")
        assertFalse(result.isValid)
        assertNotNull(result.formError)
    }

    @Test
    fun singleBloodPressureFieldRequiresPair() {
        val result = VitalValidation.validateReadingInput("", "120", "", "", "")
        assertFalse(result.isValid)
        assertNotNull(result.diastolicError)
    }
}
