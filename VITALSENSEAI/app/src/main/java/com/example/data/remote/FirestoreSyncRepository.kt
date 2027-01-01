package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.domain.model.ActivityLevel
import com.example.domain.model.DataSource
import com.example.domain.model.Gender
import com.example.domain.model.Goal
import com.example.domain.model.HealthReading
import com.example.domain.model.PredictionResult
import com.example.domain.model.RiskLevel
import com.example.domain.model.UserProfile
import com.example.domain.model.VitalValidation
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val age: Long = 0L,
    val gender: String = Gender.PREFER_NOT_TO_SAY.name,
    val heightCm: Double = 0.0,
    val weightKg: Double = 0.0,
    val activityLevel: String = ActivityLevel.MODERATE.name,
    val emergencyName: String? = null,
    val emergencyPhone: String? = null,
    val dailyStepsGoal: Long = 8000L,
    val sleepHoursGoal: Double = 8.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toProfile(): UserProfile = UserProfile(
        name = name,
        age = age.toInt(),
        gender = enumValues<Gender>().firstOrNull { it.name == gender } ?: Gender.PREFER_NOT_TO_SAY,
        heightCm = heightCm,
        weightKg = weightKg,
        activityLevel = enumValues<ActivityLevel>().firstOrNull { it.name == activityLevel }
            ?: ActivityLevel.MODERATE,
        emergencyName = emergencyName.orEmpty(),
        emergencyPhone = emergencyPhone.orEmpty(),
        isCompleted = name.isNotBlank() && age in 1L..120L && heightCm in 50.0..250.0 && weightKg in 10.0..300.0
    )

    fun toGoal(): Goal = Goal(
        dailySteps = dailyStepsGoal.toInt().coerceIn(500, 100_000),
        sleepHours = sleepHoursGoal.coerceIn(3.0, 14.0)
    )
}

@Keep
@IgnoreExtraProperties
data class HealthReadingDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localTimestampMs: Long = 0L,
    val heartRate: Long? = null,
    val systolic: Long? = null,
    val diastolic: Long? = null,
    val steps: Long? = null,
    val sleepHours: Double? = null,
    val source: String = DataSource.MANUAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): HealthReading? {
        val parsedSource = enumValues<DataSource>().firstOrNull { it.name == source } ?: return null
        // Defensive guard: never hydrate DEMO records from cloud.
        if (parsedSource == DataSource.DEMO) return null
        return HealthReading(
            id = 0L,
            timestamp = localTimestampMs,
            heartRate = heartRate?.toInt(),
            systolic = systolic?.toInt(),
            diastolic = diastolic?.toInt(),
            steps = steps?.toInt(),
            sleepHours = sleepHours,
            source = parsedSource
        )
    }
}

@Keep
@IgnoreExtraProperties
data class PredictionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val riskLevel: String = RiskLevel.LOW.name,
    val riskScore: Long = 0L,
    val stressScore: Long = 0L,
    val factorsSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CloudPullBundle(
    val profile: UserProfile?,
    val goal: Goal?,
    val readings: List<HealthReading>
)

/**
 * Owner-scoped Cloud Firestore sync repository using the single named database
 * configured in R.string.firestore_database_id. DEMO readings are strictly never uploaded.
 */
class FirestoreSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    val currentUserId: String?
        get() = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    private fun requireUserId(): String =
        currentUserId ?: throw IllegalStateException("User must be signed in with Google to access Firestore.")

    private fun readingDocId(reading: HealthReading): String =
        "r_${reading.timestamp}_${reading.id}"

    private fun predictionDocId(timestamp: Long): String =
        "p_$timestamp"

    fun observeCloudReadings(): Flow<List<HealthReading>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/readings"
        emitAll(
            db.collection("users").document(uid).collection("readings")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HealthReadingDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).mapNotNull { it.toDomain() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncProfileAndGoal(profile: UserProfile, goal: Goal): Result<Unit> {
        val uid = currentUserId ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid)
        val docPath = docRef.path

        val trimmedName = profile.name.trim().take(80)
        if (trimmedName.isEmpty() || profile.age !in 1..120 ||
            profile.heightCm !in 50.0..250.0 || profile.weightKg !in 10.0..300.0
        ) {
            return Result.failure(IllegalArgumentException("Complete a valid profile before cloud sync."))
        }

        val clampedSteps = goal.dailySteps.coerceIn(500, 100_000)
        val clampedSleep = goal.sleepHours.coerceIn(3.0, 14.0)
        val emergencyName = profile.emergencyName.trim().take(80).takeIf { it.isNotEmpty() }
        val emergencyPhone = profile.emergencyPhone.trim().take(24).takeIf { it.isNotEmpty() }

        return try {
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updatePayload = mutableMapOf<String, Any>(
                    "name" to trimmedName,
                    "age" to profile.age,
                    "gender" to profile.gender.name,
                    "heightCm" to profile.heightCm,
                    "weightKg" to profile.weightKg,
                    "activityLevel" to profile.activityLevel.name,
                    "dailyStepsGoal" to clampedSteps,
                    "sleepHoursGoal" to clampedSleep,
                    "emergencyName" to (emergencyName ?: FieldValue.delete()),
                    "emergencyPhone" to (emergencyPhone ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "name" to trimmedName,
                    "age" to profile.age,
                    "gender" to profile.gender.name,
                    "heightCm" to profile.heightCm,
                    "weightKg" to profile.weightKg,
                    "activityLevel" to profile.activityLevel.name,
                    "emergencyName" to emergencyName,
                    "emergencyPhone" to emergencyPhone,
                    "dailyStepsGoal" to clampedSteps,
                    "sleepHoursGoal" to clampedSleep,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun uploadReading(reading: HealthReading): Result<Unit> {
        // Hard privacy invariant: DEMO data must never be uploaded to Firestore.
        if (reading.source == DataSource.DEMO) {
            return Result.success(Unit)
        }
        val uid = currentUserId ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isValidReadingForRules(reading)) {
            return Result.failure(IllegalArgumentException("Reading failed cloud validation bounds."))
        }

        val docId = readingDocId(reading)
        val docRef = db.collection("users").document(uid).collection("readings").document(docId)
        val docPath = docRef.path

        return try {
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updatePayload = mutableMapOf<String, Any>(
                    "localTimestampMs" to reading.timestamp,
                    "source" to reading.source.name,
                    "heartRate" to (reading.heartRate ?: FieldValue.delete()),
                    "systolic" to (reading.systolic ?: FieldValue.delete()),
                    "diastolic" to (reading.diastolic ?: FieldValue.delete()),
                    "steps" to (reading.steps ?: FieldValue.delete()),
                    "sleepHours" to (reading.sleepHours ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "localTimestampMs" to reading.timestamp,
                    "source" to reading.source.name,
                    "heartRate" to reading.heartRate,
                    "systolic" to reading.systolic,
                    "diastolic" to reading.diastolic,
                    "steps" to reading.steps,
                    "sleepHours" to reading.sleepHours,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReading(reading: HealthReading): Result<Unit> {
        if (reading.source == DataSource.DEMO) return Result.success(Unit)
        val uid = currentUserId ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("users").document(uid)
            .collection("readings")
            .document(readingDocId(reading))
        val docPath = docRef.path

        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun uploadPrediction(result: PredictionResult): Result<Unit> {
        val uid = currentUserId ?: return Result.failure(IllegalStateException("Not signed in"))
        val summary = if (result.factors.isEmpty()) {
            "No elevated risk factors"
        } else {
            result.factors.joinToString(" · ") { "${it.title} (+${it.points})" }
        }.take(600)

        val docRef = db.collection("users").document(uid)
            .collection("predictions")
            .document(predictionDocId(result.timestamp))
        val docPath = docRef.path

        return try {
            val payload = mapOf(
                "userId" to uid,
                "riskLevel" to result.riskLevel.name,
                "riskScore" to result.riskScore.coerceIn(0, 100),
                "stressScore" to result.stressScore.coerceIn(0, 100),
                "factorsSummary" to summary,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun pullUserDataOnce(): Result<CloudPullBundle> {
        val uid = currentUserId ?: return Result.failure(IllegalStateException("Not signed in"))
        val userRef = db.collection("users").document(uid)
        val readingsRef = userRef.collection("readings")

        return try {
            val profileSnap = userRef.get().await()
            val profileDoc = if (profileSnap.exists()) {
                profileSnap.toObject(
                    UserProfileDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null

            val readingsSnap = readingsRef.get().await()
            val readings = readingsSnap.toObjects(
                HealthReadingDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).mapNotNull { it.toDomain() }

            Result.success(
                CloudPullBundle(
                    profile = profileDoc?.toProfile(),
                    goal = profileDoc?.toGoal(),
                    readings = readings
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllCloudUserData(): Result<Unit> {
        val uid = currentUserId ?: return Result.failure(IllegalStateException("Not signed in"))
        val userRef = db.collection("users").document(uid)

        return try {
            val readingsSnap = userRef.collection("readings").get().await()
            readingsSnap.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            val predictionsSnap = userRef.collection("predictions").get().await()
            predictionsSnap.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }

            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, userRef.path)
            Result.failure(e)
        }
    }

    private fun isValidReadingForRules(reading: HealthReading): Boolean {
        if (reading.timestamp <= 0L) return false
        if (reading.source == DataSource.DEMO) return false
        if (reading.heartRate != null && !VitalValidation.isValidHeartRate(reading.heartRate)) return false
        if (reading.systolic != null && reading.systolic !in VitalValidation.MIN_SYSTOLIC..VitalValidation.MAX_SYSTOLIC) return false
        if (reading.diastolic != null && reading.diastolic !in VitalValidation.MIN_DIASTOLIC..VitalValidation.MAX_DIASTOLIC) return false
        if (reading.systolic != null && reading.diastolic != null && reading.diastolic >= reading.systolic) return false
        if (reading.steps != null && !VitalValidation.isValidSteps(reading.steps)) return false
        if (reading.sleepHours != null && !VitalValidation.isValidSleep(reading.sleepHours)) return false
        return true
    }
}
