package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.ActivityLevel
import com.example.domain.model.DataSource
import com.example.domain.model.Gender
import com.example.domain.model.Goal
import com.example.domain.model.HealthReading
import com.example.domain.model.UserProfile

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val name: String,
    val age: Int,
    val gender: String,
    val heightCm: Double,
    val weightKg: Double,
    val activityLevel: String,
    val emergencyName: String,
    val emergencyPhone: String,
    val isCompleted: Boolean,
    val updatedAt: Long
) {
    fun toDomain(): UserProfile = UserProfile(
        name = name,
        age = age,
        gender = runCatching { Gender.valueOf(gender) }.getOrDefault(Gender.PREFER_NOT_TO_SAY),
        heightCm = heightCm,
        weightKg = weightKg,
        activityLevel = runCatching { ActivityLevel.valueOf(activityLevel) }
            .getOrDefault(ActivityLevel.MODERATE),
        emergencyName = emergencyName,
        emergencyPhone = emergencyPhone,
        isCompleted = isCompleted
    )

    companion object {
        const val SINGLETON_ID = 1

        fun fromDomain(profile: UserProfile): UserProfileEntity = UserProfileEntity(
            id = SINGLETON_ID,
            name = profile.name.trim(),
            age = profile.age,
            gender = profile.gender.name,
            heightCm = profile.heightCm,
            weightKg = profile.weightKg,
            activityLevel = profile.activityLevel.name,
            emergencyName = profile.emergencyName.trim(),
            emergencyPhone = profile.emergencyPhone.trim(),
            isCompleted = profile.isCompleted,
            updatedAt = System.currentTimeMillis()
        )
    }
}

@Entity(tableName = "health_readings")
data class HealthReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long,
    val heartRate: Int?,
    val systolic: Int?,
    val diastolic: Int?,
    val steps: Int?,
    val sleepHours: Double?,
    val source: String
) {
    fun toDomain(): HealthReading = HealthReading(
        id = id,
        timestamp = timestamp,
        heartRate = heartRate,
        systolic = systolic,
        diastolic = diastolic,
        steps = steps,
        sleepHours = sleepHours,
        source = runCatching { DataSource.valueOf(source) }.getOrDefault(DataSource.DEMO)
    )

    companion object {
        fun fromDomain(reading: HealthReading): HealthReadingEntity = HealthReadingEntity(
            id = reading.id,
            timestamp = reading.timestamp,
            heartRate = reading.heartRate,
            systolic = reading.systolic,
            diastolic = reading.diastolic,
            steps = reading.steps,
            sleepHours = reading.sleepHours,
            source = reading.source.name
        )
    }
}

@Entity(tableName = "predictions")
data class PredictionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long,
    val riskLevel: String,
    val riskScore: Int,
    val stressScore: Int,
    val factorsSummary: String
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String,
    val title: String,
    val time: String,
    val repeatDays: String,
    val enabled: Boolean
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val dailySteps: Int = 8000,
    val sleepHours: Double = 8.0
) {
    fun toDomain(): Goal = Goal(dailySteps = dailySteps, sleepHours = sleepHours)

    companion object {
        const val SINGLETON_ID = 1

        fun fromDomain(goal: Goal): GoalEntity = GoalEntity(
            id = SINGLETON_ID,
            dailySteps = goal.dailySteps,
            sleepHours = goal.sleepHours
        )
    }
}
