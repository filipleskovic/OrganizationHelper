package com.filip.kalendar.data

import com.filip.kalendar.sync.AccountStore
import com.filip.kalendar.sync.SyncScheduler
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** UI čita i piše samo ovdje, uvijek u lokalnu bazu. Sinkronizacija ide u pozadini. */
class Repository(
    private val dao: KalendarDao,
    private val account: AccountStore,
    private val scheduler: SyncScheduler,
) {
    fun activities(from: LocalDate, to: LocalDate) = dao.activities("$from", "$to")
    fun reminders(from: LocalDate, to: LocalDate): Flow<Map<String, List<Reminder>>> = dao.reminders("$from", "$to").map { occurrences(it, from, to) }

    suspend fun save(activity: Activity) {
        dao.upsertActivities(listOf(activity.copy(updatedAt = nextStamp(activity))))
        changed()
    }

    suspend fun save(reminder: Reminder) {
        dao.upsertReminders(listOf(reminder.copy(updatedAt = nextStamp(reminder))))
        changed()
    }

    suspend fun delete(activity: Activity) = save(activity.copy(deleted = true))
    suspend fun delete(reminder: Reminder) = save(reminder.copy(deleted = true))

    /** Nova izmjena je uvijek "novija" od prethodne, čak i ako sat mobitela kasni. */
    private fun nextStamp(old: Record) = maxOf(System.currentTimeMillis(), old.updatedAt + 1)

    private fun changed() {
        account.markChanged()
        scheduler.request()
    }
}
