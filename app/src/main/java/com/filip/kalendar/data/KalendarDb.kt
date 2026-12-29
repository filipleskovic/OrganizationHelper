package com.filip.kalendar.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface KalendarDao {
    @Query("SELECT * FROM activities WHERE deleted = 0 AND date BETWEEN :from AND :to ORDER BY date, startMin, endMin, id")
    fun activities(from: String, to: String): Flow<List<Activity>>

    /** Rođendani se vraćaju i iz ranijih godina jer se ponavljaju; vidi [occurrences]. */
    @Query(
        "SELECT * FROM reminders WHERE deleted = 0 AND date <= :to " +
            "AND (date >= :from OR kind = 'RODJENDAN') ORDER BY name, id"
    )
    fun reminders(from: String, to: String): Flow<List<Reminder>>

    @Upsert suspend fun upsertActivities(items: List<Activity>)
    @Upsert suspend fun upsertReminders(items: List<Reminder>)

    @Query("SELECT * FROM activities") suspend fun allActivities(): List<Activity>
    @Query("SELECT * FROM reminders") suspend fun allReminders(): List<Reminder>

    @Query("DELETE FROM activities") suspend fun clearActivities()
    @Query("DELETE FROM reminders") suspend fun clearReminders()
}

@Database(entities = [Activity::class, Reminder::class], version = 1)
abstract class KalendarDb : RoomDatabase() {
    abstract fun dao(): KalendarDao

    companion object {
        fun create(context: Context) =
            Room.databaseBuilder(context, KalendarDb::class.java, "kalendar.db").build()
    }
}
