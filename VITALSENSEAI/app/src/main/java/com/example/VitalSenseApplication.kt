package com.example

import android.app.Application
import android.content.Context
import com.example.alerts.ConsecutiveAlertTracker
import com.example.alerts.VitalsAlertNotifier
import com.example.data.local.VitalSenseDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.repository.HealthRepository
import com.example.data.repository.ProfileRepository
import com.example.data.repository.ReminderRepository
import com.example.domain.predictor.RiskPredictor
import com.example.domain.predictor.RuleBasedRiskPredictor
import com.example.healthconnect.HealthConnectManager

class VitalSenseContainer(application: Application) {
    val appContext: Context = application.applicationContext
    private val database: VitalSenseDatabase = VitalSenseDatabase.getInstance(application)
    val preferences: AppPreferences = AppPreferences(application)
    val profileRepository: ProfileRepository = ProfileRepository(
        userProfileDao = database.userProfileDao(),
        goalDao = database.goalDao()
    )
    val healthRepository: HealthRepository = HealthRepository(
        healthReadingDao = database.healthReadingDao(),
        predictionDao = database.predictionDao()
    )
    val reminderRepository: ReminderRepository = ReminderRepository(
        reminderDao = database.reminderDao()
    )
    val healthConnectManager: HealthConnectManager = HealthConnectManager(application)
    // Lazy so Firestore initializes only after MainActivity calls configureAppCheck(this, intent).
    val firestoreSyncRepository: FirestoreSyncRepository by lazy {
        FirestoreSyncRepository(application)
    }
    val riskPredictor: RiskPredictor = RuleBasedRiskPredictor()
    val alertTracker: ConsecutiveAlertTracker = ConsecutiveAlertTracker()
    val alertNotifier: VitalsAlertNotifier = VitalsAlertNotifier(application)

    suspend fun clearAllLocalReminders() {
        database.reminderDao().clearAll()
    }
}

class VitalSenseApplication : Application() {
    lateinit var container: VitalSenseContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = VitalSenseContainer(this)
    }
}
