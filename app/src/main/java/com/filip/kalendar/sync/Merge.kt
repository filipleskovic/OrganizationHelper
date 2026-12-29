package com.filip.kalendar.sync

import com.filip.kalendar.data.Activity
import com.filip.kalendar.data.Record
import com.filip.kalendar.data.Reminder
import kotlinx.serialization.Serializable

/** Cijeli sadržaj datoteke na Google Driveu. */
@Serializable
data class Snapshot(
    val version: Int = VERSION,
    val activities: List<Activity> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
) {
    companion object {
        const val VERSION = 1
    }
}

/**
 * Spajanje po zapisu: pobjeđuje novija izmjena. Komutativno je i idempotentno, pa svi uređaji
 * završe u istom stanju bez obzira na redoslijed sinkronizacije.
 */
fun merge(a: Snapshot, b: Snapshot) = Snapshot(
    activities = mergeRecords(a.activities, b.activities),
    reminders = mergeRecords(a.reminders, b.reminders),
)

private fun <T : Record> mergeRecords(a: List<T>, b: List<T>): List<T> =
    (a + b).groupBy { it.id }.values
        .map { versions ->
            versions.maxWith(compareBy<T> { it.updatedAt }.thenBy { it.deleted }.thenBy { it.toString() })
        }
        .sortedBy { it.id }
