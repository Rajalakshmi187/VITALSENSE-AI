package com.example.healthconnect

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.domain.model.DataSource
import com.example.domain.model.HealthConnectAvailability
import com.example.domain.model.HealthReading
import com.example.domain.model.VitalValidation
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

private const val TAG = "HealthConnectManager"
private const val HEALTH_CONNECT_PACKAGE = "com.google.android.apps.healthdata"

sealed interface HealthConnectSyncResult {
    data class Success(val reading: HealthReading) : HealthConnectSyncResult
    data object NoDataFound : HealthConnectSyncResult
    data object PermissionsMissing : HealthConnectSyncResult
    data class Unavailable(val message: String) : HealthConnectSyncResult
    data class Error(val message: String) : HealthConnectSyncResult
}

/**
 * Safe wrapper over Jetpack Health Connect reading only the four VitalSense parameters:
 * Heart Rate, Blood Pressure, aggregated Steps, and Sleep Session duration.
 * Never invents missing values — omitted metrics remain null ("No data").
 */
class HealthConnectManager(private val context: Context) {

    val requiredPermissions: Set<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            setOf(
                HealthPermission.getReadPermission(HeartRateRecord::class),
                HealthPermission.getReadPermission(BloodPressureRecord::class),
                HealthPermission.getReadPermission(StepsRecord::class),
                HealthPermission.getReadPermission(SleepSessionRecord::class)
            )
        } else {
            emptySet()
        }

    fun checkAvailability(): HealthConnectAvailability {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectAvailability.API_TOO_OLD
        }
        return when (HealthConnectClient.getSdkStatus(context, HEALTH_CONNECT_PACKAGE)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    suspend fun hasAllPermissions(): Boolean {
        if (checkAvailability() != HealthConnectAvailability.AVAILABLE) return false
        return try {
            val client = HealthConnectClient.getOrCreate(context)
            client.permissionController.getGrantedPermissions().containsAll(requiredPermissions)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query Health Connect permissions: ${e.message}")
            false
        }
    }

    fun createInstallIntent(): Intent {
        val uri = Uri.parse("market://details?id=$HEALTH_CONNECT_PACKAGE&url=healthconnect%3A%2F%2Fonboarding")
        return Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.android.vending")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    suspend fun readLatestVitals(): HealthConnectSyncResult {
        when (checkAvailability()) {
            HealthConnectAvailability.API_TOO_OLD ->
                return HealthConnectSyncResult.Unavailable("Health Connect requires Android 8.0 or newer.")
            HealthConnectAvailability.UPDATE_REQUIRED ->
                return HealthConnectSyncResult.Unavailable("Health Connect needs an update from the Play Store.")
            HealthConnectAvailability.UNAVAILABLE ->
                return HealthConnectSyncResult.Unavailable("Health Connect is unavailable on this device.")
            HealthConnectAvailability.AVAILABLE -> Unit
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectSyncResult.Unavailable("Health Connect requires Android 8.0 or newer.")
        }

        return try {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.containsAll(requiredPermissions)) {
                return HealthConnectSyncResult.PermissionsMissing
            }

            val now = Instant.now()
            val twentyFourHoursAgo = now.minus(Duration.ofHours(24))
            val startOfDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()

            val hrResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(twentyFourHoursAgo, now)
                )
            )
            val latestHr = hrResponse.records
                .flatMap { it.samples }
                .maxByOrNull { it.time }
                ?.beatsPerMinute
                ?.toInt()
                ?.takeIf { VitalValidation.isValidHeartRate(it) }

            val bpResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = BloodPressureRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(twentyFourHoursAgo, now)
                )
            )
            val latestBp = bpResponse.records.maxByOrNull { it.time }
            val systolic = latestBp?.systolic?.inMillimetersOfMercury?.roundToInt()
            val diastolic = latestBp?.diastolic?.inMillimetersOfMercury?.roundToInt()
            val validBp = systolic != null && diastolic != null &&
                VitalValidation.isValidBloodPressure(systolic, diastolic)

            val stepsAgg = client.aggregate(
                AggregateRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startOfDay, now)
                )
            )
            val todaySteps = stepsAgg[StepsRecord.COUNT_TOTAL]
                ?.toInt()
                ?.takeIf { it > 0 && VitalValidation.isValidSteps(it) }

            val sleepResponse = client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(now.minus(Duration.ofHours(36)), now)
                )
            )
            val totalSleepMinutes = sleepResponse.records.sumOf {
                Duration.between(it.startTime, it.endTime).toMinutes().coerceAtLeast(0L)
            }
            val sleepHours = if (totalSleepMinutes > 0L) {
                ((totalSleepMinutes / 60.0) * 10.0).roundToInt() / 10.0
            } else null

            val validSleep = sleepHours?.takeIf { VitalValidation.isValidSleep(it) }

            if (latestHr == null && !validBp && todaySteps == null && validSleep == null) {
                return HealthConnectSyncResult.NoDataFound
            }

            HealthConnectSyncResult.Success(
                HealthReading(
                    timestamp = System.currentTimeMillis(),
                    heartRate = latestHr,
                    systolic = if (validBp) systolic else null,
                    diastolic = if (validBp) diastolic else null,
                    steps = todaySteps,
                    sleepHours = validSleep,
                    source = DataSource.HEALTH_CONNECT
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Health Connect read failed", e)
            HealthConnectSyncResult.Error(e.localizedMessage ?: "Failed to read Health Connect data.")
        }
    }
}
