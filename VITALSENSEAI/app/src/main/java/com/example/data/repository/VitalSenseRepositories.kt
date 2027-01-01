package com.example.data.repository

import com.example.data.demo.DemoDataGenerator
import com.example.data.local.GoalDao
import com.example.data.local.GoalEntity
import com.example.data.local.HealthReadingDao
import com.example.data.local.HealthReadingEntity
import com.example.data.local.PredictionDao
import com.example.data.local.PredictionEntity
import com.example.data.local.UserProfileDao
import com.example.data.local.UserProfileEntity
import com.example.domain.model.DemoScenario
import com.example.domain.model.Goal
import com.example.domain.model.HealthReading
import com.example.domain.model.PredictionResult
import com.example.domain.model.RiskLevel
import com.example.domain.model.StoredPrediction
import com.example.domain.model.UserProfile
import com.example.domain.model.WeeklySummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProfileRepository(
    private val userProfileDao: UserProfileDao,
    private val goalDao: GoalDao
) {
    val profileFlow: Flow<UserProfile?> = userProfileDao.observeProfile().map { it?.toDomain() }

    val goalFlow: Flow<Goal> = goalDao.observeGoal().map { it?.toDomain() ?: Goal() }

    suspend fun saveProfile(profile: UserProfile) {
        userProfileDao.upsertProfile(UserProfileEntity.fromDomain(profile))
    }

    suspend fun saveGoal(goal: Goal) {
        goalDao.upsertGoal(GoalEntity.fromDomain(goal))
    }

    suspend fun clearProfile() {
        userProfileDao.clearProfile()
    }

    suspend fun clearGoal() {
        goalDao.clearAll()
    }
}

class HealthRepository(
    private val healthReadingDao: HealthReadingDao,
    private val predictionDao: PredictionDao
) {
    val allReadingsFlow: Flow<List<HealthReading>> =
        healthReadingDao.observeAllReadings().map { list -> list.map { it.toDomain() } }

    val latestReadingFlow: Flow<HealthReading?> =
        healthReadingDao.observeLatestReading().map { it?.toDomain() }

    val recentPredictionsFlow: Flow<List<StoredPrediction>> =
        predictionDao.observeRecentPredictions().map { list ->
            list.map {
                StoredPrediction(
                    id = it.id,
                    timestamp = it.timestamp,
                    riskLevel = runCatching { RiskLevel.valueOf(it.riskLevel) }.getOrDefault(RiskLevel.LOW),
                    riskScore = it.riskScore,
                    stressScore = it.stressScore,
                    factorsSummary = it.factorsSummary
                )
            }
        }

    fun observeRecentReadings(limit: Int = 20): Flow<List<HealthReading>> =
        healthReadingDao.observeRecentReadings(limit).map { list -> list.map { it.toDomain() } }

    fun observeLastSevenDays(): Flow<List<HealthReading>> {
        val sevenDaysAgo = System.currentTimeMillis() - (7L * 24L * 60L * 60L * 1000L)
        return healthReadingDao.observeReadingsSince(sevenDaysAgo).map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun seedDemoHistoryIfEmpty() {
        if (healthReadingDao.countAll() == 0) {
            val seedReadings = DemoDataGenerator.generateThirtyDayHistory()
            healthReadingDao.insertReadings(seedReadings.map { HealthReadingEntity.fromDomain(it) })
        }
    }

    suspend fun regenerateDemoHistory() {
        healthReadingDao.deleteAllDemoReadings()
        val freshSeed = DemoDataGenerator.generateThirtyDayHistory(
            seed = (System.currentTimeMillis() % 10_000).toInt()
        )
        healthReadingDao.insertReadings(freshSeed.map { HealthReadingEntity.fromDomain(it) })
    }

    suspend fun getReadingById(id: Long): HealthReading? =
        healthReadingDao.getReadingById(id)?.toDomain()

    suspend fun getNonDemoReadings(): List<HealthReading> =
        healthReadingDao.getNonDemoReadings().map { it.toDomain() }

    suspend fun mergeCloudReadings(cloudReadings: List<HealthReading>): Int {
        var inserted = 0
        for (reading in cloudReadings) {
            if (reading.source == com.example.domain.model.DataSource.DEMO) continue
            val existing = healthReadingDao.findByTimestampAndSource(reading.timestamp, reading.source.name)
            if (existing == null) {
                healthReadingDao.insertReading(HealthReadingEntity.fromDomain(reading.copy(id = 0L)))
                inserted++
            }
        }
        return inserted
    }

    suspend fun insertReading(reading: HealthReading): HealthReading {
        val newId = healthReadingDao.insertReading(HealthReadingEntity.fromDomain(reading))
        return reading.copy(id = newId)
    }

    suspend fun updateReading(reading: HealthReading) {
        healthReadingDao.updateReading(HealthReadingEntity.fromDomain(reading))
    }

    suspend fun deleteReading(id: Long) {
        healthReadingDao.deleteReadingById(id)
    }

    suspend fun clearAllReadingsAndPredictions() {
        healthReadingDao.clearAll()
        predictionDao.clearAll()
    }

    suspend fun savePrediction(result: PredictionResult) {
        val summary = if (result.factors.isEmpty()) {
            "No elevated risk factors"
        } else {
            result.factors.joinToString(" · ") { "${it.title} (+${it.points})" }
        }
        predictionDao.insertPrediction(
            PredictionEntity(
                timestamp = result.timestamp,
                riskLevel = result.riskLevel.name,
                riskScore = result.riskScore,
                stressScore = result.stressScore,
                factorsSummary = summary
            )
        )
    }

    suspend fun emitDemoReading(
        scenario: DemoScenario,
        previous: HealthReading?
    ): HealthReading {
        val generated = DemoDataGenerator.generateLiveReading(scenario, previous)
        val newId = healthReadingDao.insertReading(HealthReadingEntity.fromDomain(generated))
        return generated.copy(id = newId)
    }

    fun computeWeeklySummary(readings: List<HealthReading>): WeeklySummary {
        val hrs = readings.mapNotNull { it.heartRate }
        val sys = readings.mapNotNull { it.systolic }
        val dia = readings.mapNotNull { it.diastolic }
        val steps = readings.mapNotNull { it.steps }
        val sleep = readings.mapNotNull { it.sleepHours }

        return WeeklySummary(
            avgHeartRate = hrs.takeIf { it.isNotEmpty() }?.average(),
            minHeartRate = hrs.minOrNull(),
            maxHeartRate = hrs.maxOrNull(),
            avgSystolic = sys.takeIf { it.isNotEmpty() }?.average(),
            avgDiastolic = dia.takeIf { it.isNotEmpty() }?.average(),
            avgSteps = steps.takeIf { it.isNotEmpty() }?.average(),
            avgSleepHours = sleep.takeIf { it.isNotEmpty() }?.average(),
            readingCount = readings.size
        )
    }
}
