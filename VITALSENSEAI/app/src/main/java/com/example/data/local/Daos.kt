package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("DELETE FROM user_profile")
    suspend fun clearProfile()
}

@Dao
interface HealthReadingDao {
    @Query("SELECT * FROM health_readings ORDER BY timestamp DESC")
    fun observeAllReadings(): Flow<List<HealthReadingEntity>>

    @Query("SELECT * FROM health_readings ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentReadings(limit: Int): Flow<List<HealthReadingEntity>>

    @Query("SELECT * FROM health_readings ORDER BY timestamp DESC LIMIT 1")
    fun observeLatestReading(): Flow<HealthReadingEntity?>

    @Query("SELECT * FROM health_readings WHERE timestamp >= :sinceTimestamp ORDER BY timestamp DESC")
    fun observeReadingsSince(sinceTimestamp: Long): Flow<List<HealthReadingEntity>>

    @Query("SELECT * FROM health_readings WHERE id = :id LIMIT 1")
    suspend fun getReadingById(id: Long): HealthReadingEntity?

    @Query("SELECT * FROM health_readings WHERE source != 'DEMO' ORDER BY timestamp DESC")
    suspend fun getNonDemoReadings(): List<HealthReadingEntity>

    @Query("SELECT * FROM health_readings WHERE timestamp = :timestamp AND source = :source LIMIT 1")
    suspend fun findByTimestampAndSource(timestamp: Long, source: String): HealthReadingEntity?

    @Query("SELECT COUNT(*) FROM health_readings")
    suspend fun countAll(): Int

    @Query("SELECT COUNT(*) FROM health_readings WHERE source = 'DEMO'")
    suspend fun countDemoReadings(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReading(reading: HealthReadingEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReadings(readings: List<HealthReadingEntity>)

    @androidx.room.Update
    suspend fun updateReading(reading: HealthReadingEntity)

    @Query("DELETE FROM health_readings WHERE id = :id")
    suspend fun deleteReadingById(id: Long)

    @Query("DELETE FROM health_readings WHERE source = 'DEMO'")
    suspend fun deleteAllDemoReadings()

    @Query("DELETE FROM health_readings")
    suspend fun clearAll()
}

@Dao
interface PredictionDao {
    @Query("SELECT * FROM predictions ORDER BY timestamp DESC LIMIT 20")
    fun observeRecentPredictions(): Flow<List<PredictionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrediction(prediction: PredictionEntity)

    @Query("DELETE FROM predictions")
    suspend fun clearAll()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals WHERE id = 1 LIMIT 1")
    fun observeGoal(): Flow<GoalEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: GoalEntity)

    @Query("DELETE FROM goals")
    suspend fun clearAll()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY time ASC")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE enabled = 1")
    suspend fun getEnabledReminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getReminderById(id: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: ReminderEntity): Long

    @Query("UPDATE reminders SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM reminders")
    suspend fun clearAll()
}
