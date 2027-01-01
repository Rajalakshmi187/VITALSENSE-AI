package com.example.data.repository

import com.example.data.local.ReminderDao
import com.example.data.local.ReminderEntity
import com.example.domain.model.Reminder
import com.example.domain.model.ReminderType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ReminderRepository(private val reminderDao: ReminderDao) {

    val remindersFlow: Flow<List<Reminder>> =
        reminderDao.observeReminders().map { list -> list.map { it.toDomain() } }

    suspend fun getEnabledReminders(): List<Reminder> =
        reminderDao.getEnabledReminders().map { it.toDomain() }

    suspend fun getReminderById(id: Long): Reminder? =
        reminderDao.getReminderById(id)?.toDomain()

    suspend fun saveReminder(reminder: Reminder): Reminder {
        val entity = reminder.toEntity()
        val id = reminderDao.upsertReminder(entity)
        return reminder.copy(id = id)
    }

    suspend fun setEnabled(id: Long, enabled: Boolean) {
        reminderDao.setEnabled(id, enabled)
    }

    suspend fun deleteReminder(id: Long) {
        reminderDao.deleteById(id)
    }

    private fun ReminderEntity.toDomain(): Reminder = Reminder(
        id = id,
        type = runCatching { ReminderType.valueOf(type) }.getOrDefault(ReminderType.WATER),
        title = title,
        time = time,
        repeatDays = repeatDays.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
            .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) },
        enabled = enabled
    )

    private fun Reminder.toEntity(): ReminderEntity = ReminderEntity(
        id = id,
        type = type.name,
        title = title.trim(),
        time = String.format("%02d:%02d", hour, minute),
        repeatDays = repeatDays.sorted().joinToString(","),
        enabled = enabled
    )
}
