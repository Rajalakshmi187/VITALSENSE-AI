package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        HealthReadingEntity::class,
        PredictionEntity::class,
        ReminderEntity::class,
        GoalEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class VitalSenseDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun healthReadingDao(): HealthReadingDao
    abstract fun predictionDao(): PredictionDao
    abstract fun goalDao(): GoalDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        @Volatile
        private var INSTANCE: VitalSenseDatabase? = null

        fun getInstance(context: Context): VitalSenseDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VitalSenseDatabase::class.java,
                    "vitalsense_local.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
