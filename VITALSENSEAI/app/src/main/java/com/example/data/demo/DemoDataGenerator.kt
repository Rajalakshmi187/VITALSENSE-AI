package com.example.data.demo

import com.example.domain.model.DataSource
import com.example.domain.model.DemoScenario
import com.example.domain.model.HealthReading
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Generates realistic, strictly local demo readings tagged DataSource.DEMO.
 * Never uploaded to any cloud backend.
 */
object DemoDataGenerator {

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    /**
     * Produces 30 days of historical daily/twice-daily realistic sample readings
     * ending shortly before [nowMillis].
     */
    fun generateThirtyDayHistory(
        nowMillis: Long = System.currentTimeMillis(),
        seed: Int = 42
    ): List<HealthReading> {
        val random = Random(seed)
        val readings = mutableListOf<HealthReading>()

        for (dayOffset in 30 downTo 1) {
            val baseDayTime = nowMillis - (dayOffset * DAY_MS)
            val morningTime = baseDayTime - (6L * 60L * 60L * 1000L) + random.nextLong(-15 * 60_000L, 15 * 60_000L)
            val eveningTime = baseDayTime + random.nextLong(-20 * 60_000L, 20 * 60_000L)

            val isMildStressDay = dayOffset % 7 == 3 || dayOffset % 9 == 0
            val sleepHours = ((if (isMildStressDay) random.nextDouble(5.4, 6.4) else random.nextDouble(6.7, 8.4)) * 10.0)
                .roundToInt() / 10.0
            val dailySteps = if (isMildStressDay) random.nextInt(3800, 6200) else random.nextInt(6400, 11800)

            readings.add(
                HealthReading(
                    timestamp = morningTime,
                    heartRate = if (isMildStressDay) random.nextInt(80, 94) else random.nextInt(61, 74),
                    systolic = if (isMildStressDay) random.nextInt(126, 138) else random.nextInt(112, 124),
                    diastolic = if (isMildStressDay) random.nextInt(80, 88) else random.nextInt(70, 79),
                    steps = (dailySteps * 0.35).roundToInt(),
                    sleepHours = sleepHours,
                    source = DataSource.DEMO
                )
            )
            readings.add(
                HealthReading(
                    timestamp = eveningTime,
                    heartRate = if (isMildStressDay) random.nextInt(84, 99) else random.nextInt(66, 79),
                    systolic = if (isMildStressDay) random.nextInt(128, 141) else random.nextInt(115, 126),
                    diastolic = if (isMildStressDay) random.nextInt(82, 90) else random.nextInt(72, 81),
                    steps = dailySteps,
                    sleepHours = sleepHours,
                    source = DataSource.DEMO
                )
            )
        }
        return readings
    }

    /**
     * Produces one live reading matching the selected demo scenario.
     */
    fun generateLiveReading(
        scenario: DemoScenario,
        previous: HealthReading?,
        nowMillis: Long = System.currentTimeMillis()
    ): HealthReading {
        val prevSteps = previous?.steps ?: when (scenario) {
            DemoScenario.NORMAL -> 6840
            DemoScenario.STRESSED -> 4120
            DemoScenario.HIGH_RISK -> 2850
        }
        val stepIncrement = when (scenario) {
            DemoScenario.NORMAL -> Random.nextInt(4, 18)
            DemoScenario.STRESSED -> Random.nextInt(0, 6)
            DemoScenario.HIGH_RISK -> Random.nextInt(0, 3)
        }

        return when (scenario) {
            DemoScenario.NORMAL -> {
                val baseHr = (previous?.heartRate ?: 70).coerceIn(64, 78)
                val hr = (baseHr + Random.nextInt(-2, 3)).coerceIn(60, 82)
                val sys = (116 + Random.nextInt(-4, 6)).coerceIn(110, 125)
                val dia = (75 + Random.nextInt(-3, 5)).coerceIn(68, 81)
                HealthReading(
                    timestamp = nowMillis,
                    heartRate = hr,
                    systolic = sys,
                    diastolic = dia.coerceAtMost(sys - 25),
                    steps = (prevSteps + stepIncrement).coerceAtMost(24_000),
                    sleepHours = 7.6,
                    source = DataSource.DEMO
                )
            }

            DemoScenario.STRESSED -> {
                val baseHr = (previous?.heartRate ?: 92).coerceIn(86, 102)
                val hr = (baseHr + Random.nextInt(-2, 4)).coerceIn(86, 106)
                val sys = (138 + Random.nextInt(-4, 7)).coerceIn(132, 148)
                val dia = (89 + Random.nextInt(-3, 5)).coerceIn(85, 95)
                HealthReading(
                    timestamp = nowMillis,
                    heartRate = hr,
                    systolic = sys,
                    diastolic = dia.coerceAtMost(sys - 25),
                    steps = (prevSteps + stepIncrement).coerceAtMost(24_000),
                    sleepHours = 5.4,
                    source = DataSource.DEMO
                )
            }

            DemoScenario.HIGH_RISK -> {
                val baseHr = (previous?.heartRate ?: 112).coerceIn(104, 122)
                val hr = (baseHr + Random.nextInt(-2, 4)).coerceIn(104, 128)
                // Occasionally crosses >180/120 so user can see the emergency safety banner in action
                val sys = (174 + Random.nextInt(-4, 16)).coerceIn(158, 192)
                val dia = (106 + Random.nextInt(-4, 19)).coerceIn(96, 126)
                HealthReading(
                    timestamp = nowMillis,
                    heartRate = hr,
                    systolic = sys,
                    diastolic = dia.coerceAtMost(sys - 30),
                    steps = (prevSteps + stepIncrement).coerceAtMost(24_000),
                    sleepHours = 4.5,
                    source = DataSource.DEMO
                )
            }
        }
    }
}
