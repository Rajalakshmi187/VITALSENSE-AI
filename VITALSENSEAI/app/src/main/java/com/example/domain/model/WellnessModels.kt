package com.example.domain.model

import java.util.Calendar

enum class AppLanguage(val code: String, val displayLabel: String) {
    ENGLISH("en", "English"),
    TAMIL("ta", "தமிழ்");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class ReminderType(val label: String) {
    MEDICATION("Medication"),
    WATER("Water"),
    VITALS_CHECK("Vitals Check")
}

data class Reminder(
    val id: Long = 0L,
    val type: ReminderType = ReminderType.WATER,
    val title: String = "",
    val time: String = "08:00",
    val repeatDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val enabled: Boolean = true
) {
    val hour: Int
        get() = time.substringBefore(":").toIntOrNull()?.coerceIn(0, 23) ?: 8

    val minute: Int
        get() = time.substringAfter(":", "0").toIntOrNull()?.coerceIn(0, 59) ?: 0

    val repeatSummary: String
        get() = when {
            repeatDays.size == 7 || repeatDays.isEmpty() -> "Every day"
            repeatDays == setOf(2, 3, 4, 5, 6) -> "Weekdays"
            repeatDays == setOf(1, 7) -> "Weekends"
            else -> repeatDays.sorted().joinToString(", ") { dayShortLabel(it) }
        }

    companion object {
        // Calendar day mapping: 1=Sun, 2=Mon, ..., 7=Sat
        fun dayShortLabel(calendarDay: Int): String = when (calendarDay) {
            Calendar.SUNDAY -> "Sun"
            Calendar.MONDAY -> "Mon"
            Calendar.TUESDAY -> "Tue"
            Calendar.WEDNESDAY -> "Wed"
            Calendar.THURSDAY -> "Thu"
            Calendar.FRIDAY -> "Fri"
            Calendar.SATURDAY -> "Sat"
            else -> "Day"
        }
    }
}

data class BadgeItem(
    val id: String,
    val title: String,
    val description: String,
    val earned: Boolean,
    val progressText: String
)

data class StreaksAndBadges(
    val currentStreakDays: Int,
    val totalReadings: Int,
    val manualReadings: Int,
    val badges: List<BadgeItem>
)

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE,
    API_TOO_OLD
}

data class HealthConnectUiState(
    val availability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    val permissionsGranted: Boolean = false,
    val isSyncing: Boolean = false,
    val statusMessage: String = ""
)

object BadgeEvaluator {
    fun evaluate(
        readings: List<HealthReading>,
        goal: Goal,
        hasCloudAccount: Boolean
    ): StreaksAndBadges {
        val uniqueDays = readings.map { dayKey(it.timestamp) }.toSet()
        val streak = computeCurrentStreakDays(uniqueDays)
        val manualCount = readings.count { it.source == DataSource.MANUAL }
        val healthConnectCount = readings.count { it.source == DataSource.HEALTH_CONNECT }
        val stepGoalDays = readings
            .filter { (it.steps ?: 0) >= goal.dailySteps }
            .map { dayKey(it.timestamp) }
            .distinct()
            .size
        val sleepGoalDays = readings
            .filter { (it.sleepHours ?: 0.0) >= goal.sleepHours }
            .map { dayKey(it.timestamp) }
            .distinct()
            .size

        val badges = listOf(
            BadgeItem(
                id = "first_log",
                title = "First Manual Log",
                description = "Record at least 1 manual vital reading.",
                earned = manualCount >= 1,
                progressText = "$manualCount / 1"
            ),
            BadgeItem(
                id = "streak_3",
                title = "3-Day Momentum",
                description = "Track vitals 3 days in a row.",
                earned = streak >= 3,
                progressText = "$streak / 3 days"
            ),
            BadgeItem(
                id = "streak_7",
                title = "7-Day Consistency",
                description = "Maintain a full week tracking streak.",
                earned = streak >= 7,
                progressText = "$streak / 7 days"
            ),
            BadgeItem(
                id = "step_hero",
                title = "Step Goal Hero",
                description = "Hit your daily step goal on 3 days.",
                earned = stepGoalDays >= 3,
                progressText = "$stepGoalDays / 3 days"
            ),
            BadgeItem(
                id = "sleep_champ",
                title = "Restful Sleeper",
                description = "Reach your sleep goal on 3 days.",
                earned = sleepGoalDays >= 3,
                progressText = "$sleepGoalDays / 3 days"
            ),
            BadgeItem(
                id = "cloud_sync",
                title = "Cloud Protected",
                description = "Sign in with Google for private backup.",
                earned = hasCloudAccount,
                progressText = if (hasCloudAccount) "Connected" else "Guest mode"
            ),
            BadgeItem(
                id = "hc_linked",
                title = "Connected Vitals",
                description = "Import readings from Health Connect.",
                earned = healthConnectCount >= 1,
                progressText = if (healthConnectCount >= 1) "$healthConnectCount imported" else "0 imported"
            )
        )

        return StreaksAndBadges(
            currentStreakDays = streak,
            totalReadings = readings.size,
            manualReadings = manualCount,
            badges = badges
        )
    }

    private fun computeCurrentStreakDays(days: Set<Long>): Int {
        if (days.isEmpty()) return 0
        val cal = Calendar.getInstance()
        val today = dayKey(cal.timeInMillis)
        val yesterday = dayKey(cal.timeInMillis - 24L * 60L * 60L * 1000L)
        val startOffset = when {
            today in days -> 0
            yesterday in days -> 1
            else -> return 0
        }
        var streak = 0
        for (i in startOffset..365) {
            val check = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -i)
            }
            if (dayKey(check.timeInMillis) in days) {
                streak++
            } else {
                break
            }
        }
        return streak
    }

    private fun dayKey(timestampMs: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return (cal.get(Calendar.YEAR) * 1000L) + cal.get(Calendar.DAY_OF_YEAR)
    }
}
