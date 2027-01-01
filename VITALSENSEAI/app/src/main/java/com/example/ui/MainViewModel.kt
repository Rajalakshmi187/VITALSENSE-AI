package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.VitalSenseContainer
import com.example.alerts.AlertEvent
import com.example.data.preferences.AppPrefsState
import com.example.domain.model.AlertLimits
import com.example.domain.model.AppLanguage
import com.example.domain.model.BadgeEvaluator
import com.example.domain.model.DataSource
import com.example.domain.model.DemoScenario
import com.example.domain.model.Goal
import com.example.domain.model.HealthConnectUiState
import com.example.domain.model.HealthReading
import com.example.domain.model.PredictionResult
import com.example.domain.model.Reminder
import com.example.domain.model.StoredPrediction
import com.example.domain.model.StreaksAndBadges
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserProfile
import com.example.domain.model.WeeklySummary
import com.example.healthconnect.HealthConnectSyncResult
import com.example.reminders.ReminderScheduler
import com.example.reports.ReportExporter
import com.example.widget.VitalSenseWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"

data class AuthUserState(
    val uid: String? = null,
    val displayName: String? = null,
    val email: String? = null
) {
    val isSignedIn: Boolean get() = !uid.isNullOrBlank()
}

sealed interface CloudSyncStatus {
    data object Idle : CloudSyncStatus
    data object Syncing : CloudSyncStatus
    data class Synced(val message: String) : CloudSyncStatus
    data class Error(val message: String) : CloudSyncStatus
}

data class MainUiState(
    val isLoading: Boolean = true,
    val prefs: AppPrefsState = AppPrefsState(),
    val profile: UserProfile = UserProfile(),
    val goal: Goal = Goal(),
    val latestReading: HealthReading? = null,
    val recentReadings: List<HealthReading> = emptyList(),
    val allReadings: List<HealthReading> = emptyList(),
    val recentPredictions: List<StoredPrediction> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
    val streaksAndBadges: StreaksAndBadges = StreaksAndBadges(0, 0, 0, emptyList()),
    val weeklySummary: WeeklySummary = WeeklySummary(
        avgHeartRate = null,
        minHeartRate = null,
        maxHeartRate = null,
        avgSystolic = null,
        avgDiastolic = null,
        avgSteps = null,
        avgSleepHours = null,
        readingCount = 0
    ),
    val prediction: PredictionResult? = null,
    val activeAlert: AlertEvent? = null,
    val secondsToNextTick: Int = 5,
    val authUser: AuthUserState = AuthUserState(),
    val syncStatus: CloudSyncStatus = CloudSyncStatus.Idle,
    val healthConnect: HealthConnectUiState = HealthConnectUiState(),
    val exportStatusMessage: String? = null
)

class MainViewModel(
    private val container: VitalSenseContainer
) : ViewModel() {

    private val _isBootstrapped = MutableStateFlow(false)
    private val _secondsToNextTick = MutableStateFlow(5)
    private val _activeAlert = MutableStateFlow<AlertEvent?>(null)
    private val _authUser = MutableStateFlow(currentAuthSnapshot())
    private val _syncStatus = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.Idle)
    private val _healthConnect = MutableStateFlow(HealthConnectUiState())
    private val _exportStatusMessage = MutableStateFlow<String?>(null)

    private var cloudObserverJob: Job? = null
    private var lastObservedUid: String? = null

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val user = auth.currentUser
        val nextState = AuthUserState(
            uid = user?.uid,
            displayName = user?.displayName,
            email = user?.email
        )
        _authUser.value = nextState
        if (nextState.uid != lastObservedUid) {
            lastObservedUid = nextState.uid
            if (nextState.isSignedIn) {
                attachCloudListenerAndSync()
            } else {
                detachCloudListeners()
                _syncStatus.value = CloudSyncStatus.Idle
            }
        }
    }

    private val dataFlow = combine(
        container.preferences.prefsFlow,
        container.profileRepository.profileFlow,
        container.profileRepository.goalFlow,
        container.healthRepository.allReadingsFlow,
        container.healthRepository.recentPredictionsFlow
    ) { prefs, profile, goal, allReadings, predictions ->
        Tuple5(prefs, profile ?: UserProfile(), goal, allReadings, predictions)
    }

    private val metaFlow = combine(
        _secondsToNextTick,
        _activeAlert,
        _authUser,
        _syncStatus,
        container.reminderRepository.remindersFlow
    ) { countdown, alert, authUser, syncStatus, reminders ->
        Tuple5(countdown, alert, authUser, syncStatus, reminders)
    }

    private val extrasFlow = combine(
        _healthConnect,
        _exportStatusMessage
    ) { hc, exportMsg -> hc to exportMsg }

    val uiState: StateFlow<MainUiState> = combine(
        _isBootstrapped,
        dataFlow,
        metaFlow,
        extrasFlow
    ) { bootstrapped, tuple, meta, extras ->
        val (prefs, profile, goal, allReadings, predictions) = tuple
        val (countdown, activeAlert, authUser, syncStatus, reminders) = meta
        val (hcState, exportMsg) = extras

        val sevenDaysAgo = System.currentTimeMillis() - (7L * 24L * 60L * 60L * 1000L)
        val lastSevenDays = allReadings.filter { it.timestamp >= sevenDaysAgo }
        val summary = container.healthRepository.computeWeeklySummary(lastSevenDays)
        val latest = allReadings.firstOrNull()
        val prediction = container.riskPredictor.predict(
            profile = profile,
            latestReading = latest,
            sevenDayAvgHeartRate = summary.avgHeartRate
        )
        val badges = BadgeEvaluator.evaluate(
            readings = allReadings,
            goal = goal,
            hasCloudAccount = authUser.isSignedIn
        )

        MainUiState(
            isLoading = !bootstrapped,
            prefs = prefs,
            profile = profile,
            goal = goal,
            latestReading = latest,
            recentReadings = allReadings.take(15),
            allReadings = allReadings,
            recentPredictions = predictions,
            reminders = reminders,
            streaksAndBadges = badges,
            weeklySummary = summary,
            prediction = prediction,
            activeAlert = activeAlert,
            secondsToNextTick = countdown,
            authUser = authUser,
            syncStatus = syncStatus,
            healthConnect = hcState,
            exportStatusMessage = exportMsg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    init {
        runCatching {
            Firebase.auth.addAuthStateListener(authStateListener)
        }.onFailure {
            Log.w(TAG, "FirebaseAuth listener skipped: ${it.message}")
        }

        viewModelScope.launch {
            refreshHealthConnectStatus()
            container.healthRepository.seedDemoHistoryIfEmpty()
            val prefs = container.preferences.prefsFlow.first()
            if (prefs.demoModeEnabled) {
                val existingLatest = container.healthRepository.latestReadingFlow.first()
                if (existingLatest == null ||
                    System.currentTimeMillis() - existingLatest.timestamp > 120_000L
                ) {
                    val reading = container.healthRepository.emitDemoReading(prefs.demoScenario, existingLatest)
                    processReadingSideEffects(reading, persistPrediction = true, allowCloudUpload = false)
                }
            }
            val latest = container.healthRepository.latestReadingFlow.first()
            updateHomeWidget(latest)
            _isBootstrapped.value = true
            startDemoTicker()
        }
    }

    override fun onCleared() {
        detachCloudListeners()
        runCatching { Firebase.auth.removeAuthStateListener(authStateListener) }
        super.onCleared()
    }

    fun detachCloudListeners() {
        cloudObserverJob?.cancel()
        cloudObserverJob = null
    }

    fun requiredHealthConnectPermissions(): Set<String> =
        container.healthConnectManager.requiredPermissions

    fun refreshHealthConnectStatus() {
        viewModelScope.launch {
            val availability = container.healthConnectManager.checkAvailability()
            val granted = container.healthConnectManager.hasAllPermissions()
            _healthConnect.update {
                it.copy(
                    availability = availability,
                    permissionsGranted = granted
                )
            }
        }
    }

    fun onHealthConnectPermissionsResult(granted: Set<String>) {
        val allGranted = granted.containsAll(container.healthConnectManager.requiredPermissions)
        _healthConnect.update {
            it.copy(
                permissionsGranted = allGranted,
                statusMessage = if (allGranted) {
                    "Health Connect connected. Tap Sync Now to read vitals."
                } else {
                    "Permission denied. You can still log manually or use Demo Mode."
                }
            )
        }
        if (allGranted) {
            syncFromHealthConnect()
        }
    }

    fun syncFromHealthConnect() {
        viewModelScope.launch {
            _healthConnect.update { it.copy(isSyncing = true, statusMessage = "Reading Health Connect...") }
            when (val result = container.healthConnectManager.readLatestVitals()) {
                is HealthConnectSyncResult.Success -> {
                    val saved = container.healthRepository.insertReading(result.reading)
                    if (container.firestoreSyncRepository.currentUserId != null) {
                        container.firestoreSyncRepository.uploadReading(saved)
                    }
                    processReadingSideEffects(saved, persistPrediction = true, allowCloudUpload = true)
                    _healthConnect.update {
                        it.copy(
                            isSyncing = false,
                            permissionsGranted = true,
                            statusMessage = "Imported latest reading from Health Connect."
                        )
                    }
                }
                HealthConnectSyncResult.NoDataFound -> {
                    _healthConnect.update {
                        it.copy(
                            isSyncing = false,
                            statusMessage = "No recent heart rate, BP, steps, or sleep records found."
                        )
                    }
                }
                HealthConnectSyncResult.PermissionsMissing -> {
                    _healthConnect.update {
                        it.copy(
                            isSyncing = false,
                            permissionsGranted = false,
                            statusMessage = "Grant Health Connect read permissions to sync."
                        )
                    }
                }
                is HealthConnectSyncResult.Unavailable -> {
                    _healthConnect.update {
                        it.copy(isSyncing = false, statusMessage = result.message)
                    }
                }
                is HealthConnectSyncResult.Error -> {
                    _healthConnect.update {
                        it.copy(isSyncing = false, statusMessage = result.message)
                    }
                }
            }
        }
    }

    fun saveReminder(reminder: Reminder) {
        viewModelScope.launch {
            val saved = container.reminderRepository.saveReminder(reminder)
            ReminderScheduler.schedule(container.appContext, saved)
        }
    }

    fun toggleReminder(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            container.reminderRepository.setEnabled(id, enabled)
            val updated = container.reminderRepository.getReminderById(id)
            if (updated != null && enabled) {
                ReminderScheduler.schedule(container.appContext, updated)
            } else {
                ReminderScheduler.cancel(container.appContext, id)
            }
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            ReminderScheduler.cancel(container.appContext, id)
            container.reminderRepository.deleteReminder(id)
        }
    }

    fun sendTestReminder(reminder: Reminder) {
        ReminderScheduler.showNotification(container.appContext, reminder)
    }

    fun exportWeeklyPdf() {
        val current = uiState.value
        val result = ReportExporter.generateAndShareWeeklyPdf(
            context = container.appContext,
            profile = current.profile,
            summary = current.weeklySummary,
            readings = current.allReadings,
            prediction = current.prediction
        )
        _exportStatusMessage.value = result.getOrElse { "PDF export failed: ${it.localizedMessage}" }
    }

    fun exportReadingsCsv() {
        val current = uiState.value
        val result = ReportExporter.exportAndShareCsv(
            context = container.appContext,
            readings = current.allReadings
        )
        _exportStatusMessage.value = result.getOrElse { "CSV export failed: ${it.localizedMessage}" }
    }

    fun clearExportMessage() {
        _exportStatusMessage.value = null
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            container.preferences.setLanguage(language)
        }
    }

    fun setPreferredDataSource(source: DataSource) {
        viewModelScope.launch {
            container.preferences.setPreferredDataSource(source)
            if (source == DataSource.DEMO) {
                val prefs = container.preferences.prefsFlow.first()
                val latest = container.healthRepository.latestReadingFlow.first()
                val reading = container.healthRepository.emitDemoReading(prefs.demoScenario, latest)
                processReadingSideEffects(reading, persistPrediction = true, allowCloudUpload = false)
            }
        }
    }

    private fun currentAuthSnapshot(): AuthUserState = runCatching {
        val u = Firebase.auth.currentUser
        AuthUserState(uid = u?.uid, displayName = u?.displayName, email = u?.email)
    }.getOrDefault(AuthUserState())

    private fun attachCloudListenerAndSync() {
        detachCloudListeners()
        val uid = container.firestoreSyncRepository.currentUserId ?: return

        cloudObserverJob = viewModelScope.launch {
            container.firestoreSyncRepository.observeCloudReadings()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (container.firestoreSyncRepository.currentUserId == uid) {
                        val root = firestoreError ?: error
                        Log.e(TAG, "Cloud readings listener error", root)
                        _syncStatus.value = CloudSyncStatus.Error(
                            root.localizedMessage ?: "Cloud sync listener interrupted."
                        )
                    }
                }
                .collect { cloudReadings ->
                    container.healthRepository.mergeCloudReadings(cloudReadings)
                }
        }

        syncNow()
    }

    fun syncNow() {
        if (container.firestoreSyncRepository.currentUserId == null) {
            _syncStatus.value = CloudSyncStatus.Error("Sign in with Google to sync your data.")
            return
        }
        viewModelScope.launch {
            _syncStatus.value = CloudSyncStatus.Syncing
            try {
                val pullResult = container.firestoreSyncRepository.pullUserDataOnce()
                pullResult.onSuccess { bundle ->
                    val localProfile = container.profileRepository.profileFlow.first()
                    if ((localProfile == null || !localProfile.isCompleted) && bundle.profile != null) {
                        container.profileRepository.saveProfile(bundle.profile)
                        if (bundle.goal != null) {
                            container.profileRepository.saveGoal(bundle.goal)
                        }
                    }
                    container.healthRepository.mergeCloudReadings(bundle.readings)
                }.onFailure { err ->
                    _syncStatus.value = CloudSyncStatus.Error(
                        err.localizedMessage ?: "Unable to fetch cloud backup."
                    )
                    return@launch
                }

                val profile = container.profileRepository.profileFlow.first()
                val goal = container.profileRepository.goalFlow.first()
                if (profile != null && profile.isCompleted) {
                    container.firestoreSyncRepository.syncProfileAndGoal(profile, goal)
                        .onFailure { err ->
                            _syncStatus.value = CloudSyncStatus.Error(
                                err.localizedMessage ?: "Failed to sync profile."
                            )
                            return@launch
                        }
                }

                val nonDemoReadings = container.healthRepository.getNonDemoReadings()
                var uploadedCount = 0
                for (reading in nonDemoReadings) {
                    if (reading.source == DataSource.DEMO) continue
                    val res = container.firestoreSyncRepository.uploadReading(reading)
                    if (res.isSuccess) uploadedCount++
                }

                _syncStatus.value = CloudSyncStatus.Synced(
                    "Synced · $uploadedCount non-demo entries backed up (Demo stays local)"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _syncStatus.value = CloudSyncStatus.Error(e.localizedMessage ?: "Sync failed.")
            }
        }
    }

    fun deleteAccountAndAllData(onComplete: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _syncStatus.value = CloudSyncStatus.Syncing
            detachCloudListeners()
            try {
                if (container.firestoreSyncRepository.currentUserId != null) {
                    val cloudDel = container.firestoreSyncRepository.deleteAllCloudUserData()
                    if (cloudDel.isFailure) {
                        val msg = cloudDel.exceptionOrNull()?.localizedMessage
                            ?: "Could not delete cloud data."
                        _syncStatus.value = CloudSyncStatus.Error(msg)
                        onComplete(false, msg)
                        return@launch
                    }
                }

                container.profileRepository.clearProfile()
                container.profileRepository.clearGoal()
                container.healthRepository.clearAllReadingsAndPredictions()
                container.clearAllLocalReminders()
                container.alertTracker.reset()
                _activeAlert.value = null
                container.preferences.setGuestSessionStarted(false)

                if (container.preferences.prefsFlow.first().demoModeEnabled) {
                    container.healthRepository.seedDemoHistoryIfEmpty()
                }
                _syncStatus.value = CloudSyncStatus.Idle
                onComplete(true, "Account and health records deleted.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Failed to delete all data."
                _syncStatus.value = CloudSyncStatus.Error(msg)
                onComplete(false, msg)
            }
        }
    }

    private fun startDemoTicker() {
        viewModelScope.launch {
            while (true) {
                val prefs = container.preferences.prefsFlow.first()
                if (prefs.demoModeEnabled && !prefs.demoPaused) {
                    for (sec in 5 downTo 1) {
                        _secondsToNextTick.value = sec
                        delay(1_000L)
                        val refreshed = container.preferences.prefsFlow.first()
                        if (!refreshed.demoModeEnabled || refreshed.demoPaused) break
                    }
                    val currentPrefs = container.preferences.prefsFlow.first()
                    if (currentPrefs.demoModeEnabled && !currentPrefs.demoPaused) {
                        val latest = container.healthRepository.latestReadingFlow.first()
                        val reading = container.healthRepository.emitDemoReading(
                            scenario = currentPrefs.demoScenario,
                            previous = latest
                        )
                        processReadingSideEffects(
                            reading = reading,
                            persistPrediction = false,
                            allowCloudUpload = false
                        )
                    }
                } else {
                    _secondsToNextTick.value = 5
                    delay(800L)
                }
            }
        }
    }

    private suspend fun updateHomeWidget(reading: HealthReading?) {
        runCatching {
            val profile = container.profileRepository.profileFlow.first() ?: UserProfile()
            val pred = container.riskPredictor.predict(profile, reading, null)
            VitalSenseWidgetProvider.updateWidgetCache(
                context = container.appContext,
                latestReading = reading,
                riskLevel = pred?.riskLevel
            )
        }
    }

    private suspend fun processReadingSideEffects(
        reading: HealthReading,
        persistPrediction: Boolean,
        allowCloudUpload: Boolean
    ) {
        updateHomeWidget(reading)
        val prefs = container.preferences.prefsFlow.first()
        val alert = container.alertTracker.evaluate(reading, prefs.alertLimits)
        if (alert != null) {
            _activeAlert.value = alert
            container.alertNotifier.postAlert(alert)
        } else if (!reading.isHypertensiveCrisis &&
            container.alertTracker.consecutiveAbnormalBp == 0 &&
            container.alertTracker.consecutiveAbnormalHr == 0
        ) {
            _activeAlert.value = null
        }

        if (persistPrediction) {
            val profile = container.profileRepository.profileFlow.first() ?: UserProfile()
            val sevenDaysAgo = System.currentTimeMillis() - (7L * 24L * 60L * 60L * 1000L)
            val weekReadings = container.healthRepository.allReadingsFlow.first()
                .filter { it.timestamp >= sevenDaysAgo }
            val avgHr = weekReadings.mapNotNull { it.heartRate }.takeIf { it.isNotEmpty() }?.average()
            val prediction = container.riskPredictor.predict(profile, reading, avgHr)
            container.healthRepository.savePrediction(prediction)

            if (allowCloudUpload && container.firestoreSyncRepository.currentUserId != null) {
                container.firestoreSyncRepository.uploadPrediction(prediction)
            }
        }
    }

    fun addManualReading(
        heartRate: Int?,
        systolic: Int?,
        diastolic: Int?,
        steps: Int?,
        sleepHours: Double?
    ) {
        viewModelScope.launch {
            val saved = container.healthRepository.insertReading(
                HealthReading(
                    timestamp = System.currentTimeMillis(),
                    heartRate = heartRate,
                    systolic = systolic,
                    diastolic = diastolic,
                    steps = steps,
                    sleepHours = sleepHours,
                    source = DataSource.MANUAL
                )
            )
            if (container.firestoreSyncRepository.currentUserId != null) {
                container.firestoreSyncRepository.uploadReading(saved).onFailure { err ->
                    _syncStatus.value = CloudSyncStatus.Error(
                        err.localizedMessage ?: "Saved locally; cloud backup failed."
                    )
                }
            }
            processReadingSideEffects(saved, persistPrediction = true, allowCloudUpload = true)
        }
    }

    fun updateReading(reading: HealthReading) {
        viewModelScope.launch {
            container.healthRepository.updateReading(reading)
            if (reading.source != DataSource.DEMO && container.firestoreSyncRepository.currentUserId != null) {
                container.firestoreSyncRepository.uploadReading(reading).onFailure { err ->
                    _syncStatus.value = CloudSyncStatus.Error(
                        err.localizedMessage ?: "Updated locally; cloud sync failed."
                    )
                }
            }
            processReadingSideEffects(
                reading = reading,
                persistPrediction = true,
                allowCloudUpload = reading.source != DataSource.DEMO
            )
        }
    }

    fun deleteReading(id: Long) {
        viewModelScope.launch {
            val existing = container.healthRepository.getReadingById(id)
            container.healthRepository.deleteReading(id)
            if (existing != null &&
                existing.source != DataSource.DEMO &&
                container.firestoreSyncRepository.currentUserId != null
            ) {
                container.firestoreSyncRepository.deleteReading(existing).onFailure { err ->
                    _syncStatus.value = CloudSyncStatus.Error(
                        err.localizedMessage ?: "Deleted locally; cloud removal failed."
                    )
                }
            }
            val latest = container.healthRepository.latestReadingFlow.first()
            updateHomeWidget(latest)
        }
    }

    fun dismissAlert() {
        _activeAlert.value = null
    }

    fun hasNotificationPermission(): Boolean = container.alertNotifier.hasNotificationPermission()

    fun completeOnboarding(acceptedDisclaimer: Boolean) {
        viewModelScope.launch {
            container.preferences.setOnboardingCompleted(acceptedDisclaimer)
        }
    }

    fun continueAsGuest() {
        viewModelScope.launch {
            container.preferences.setGuestSessionStarted(true)
        }
    }

    fun saveProfile(profile: UserProfile, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val completed = profile.copy(isCompleted = true)
            container.profileRepository.saveProfile(completed)
            container.preferences.setGuestSessionStarted(true)
            if (container.firestoreSyncRepository.currentUserId != null) {
                val goal = container.profileRepository.goalFlow.first()
                container.firestoreSyncRepository.syncProfileAndGoal(completed, goal)
                    .onSuccess {
                        _syncStatus.value = CloudSyncStatus.Synced("Profile synced to cloud")
                    }
                    .onFailure { err ->
                        _syncStatus.value = CloudSyncStatus.Error(
                            err.localizedMessage ?: "Profile saved locally; sync failed."
                        )
                    }
            }
            onSaved()
        }
    }

    fun updateGoal(goal: Goal) {
        viewModelScope.launch {
            container.profileRepository.saveGoal(goal)
            if (container.firestoreSyncRepository.currentUserId != null) {
                val profile = container.profileRepository.profileFlow.first()
                if (profile != null && profile.isCompleted) {
                    container.firestoreSyncRepository.syncProfileAndGoal(profile, goal)
                }
            }
        }
    }

    fun updateAlertLimits(limits: AlertLimits) {
        viewModelScope.launch {
            container.preferences.setAlertLimits(limits)
        }
    }

    fun setDemoModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferences.setDemoModeEnabled(enabled)
            if (enabled) {
                val prefs = container.preferences.prefsFlow.first()
                val latest = container.healthRepository.latestReadingFlow.first()
                val reading = container.healthRepository.emitDemoReading(prefs.demoScenario, latest)
                processReadingSideEffects(reading, persistPrediction = true, allowCloudUpload = false)
            }
        }
    }

    fun toggleDemoPaused() {
        viewModelScope.launch {
            val current = container.preferences.prefsFlow.first()
            container.preferences.setDemoPaused(!current.demoPaused)
        }
    }

    fun setDemoScenario(scenario: DemoScenario) {
        viewModelScope.launch {
            container.preferences.setDemoScenario(scenario)
            val latest = container.healthRepository.latestReadingFlow.first()
            val reading = container.healthRepository.emitDemoReading(scenario, latest)
            processReadingSideEffects(reading, persistPrediction = true, allowCloudUpload = false)
            _secondsToNextTick.value = 5
        }
    }

    fun regenerateDemoHistory() {
        viewModelScope.launch {
            container.alertTracker.reset()
            _activeAlert.value = null
            container.healthRepository.regenerateDemoHistory()
            val prefs = container.preferences.prefsFlow.first()
            if (prefs.demoModeEnabled) {
                val latest = container.healthRepository.latestReadingFlow.first()
                val reading = container.healthRepository.emitDemoReading(prefs.demoScenario, latest)
                processReadingSideEffects(reading, persistPrediction = true, allowCloudUpload = false)
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            container.preferences.setThemeMode(mode)
        }
    }

    fun cycleQuickTheme() {
        viewModelScope.launch {
            val current = container.preferences.prefsFlow.first().themeMode
            val next = when (current) {
                ThemeMode.SYSTEM -> ThemeMode.DARK
                ThemeMode.DARK -> ThemeMode.LIGHT
                ThemeMode.LIGHT -> ThemeMode.DARK
            }
            container.preferences.setThemeMode(next)
        }
    }

    private data class Tuple5<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E
    )

    class Factory(private val container: VitalSenseContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
