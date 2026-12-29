package com.filip.kalendar.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Kategorija aktivnosti; [name] se sprema u bazu, pa se postojeći nazivi ne smiju mijenjati. */
enum class Category(val label: String, val color: Long, val onColor: Long) {
    POSAO("Posao", 0xFFD64545, 0xFFFFFFFF),
    TRENING("Trening", 0xFFF08A24, 0xFF2B1600),
    OBITELJ("Obitelj", 0xFFF4C430, 0xFF2B2100),
    PRIJATELJI("Prijatelji", 0xFF3FA66B, 0xFF04210F);

    companion object {
        fun of(name: String) = entries.find { it.name == name } ?: POSAO
    }
}

enum class ReminderKind(val label: String, val color: Long, val onColor: Long) {
    RODJENDAN("Rođendan", 0xFF2EC4B6, 0xFF00201D),
    VAZNO("Važno", 0xFF8B1A1A, 0xFFFFFFFF),
    OSTALO("Ostalo", 0xFF1E3A8A, 0xFFFFFFFF);

    companion object {
        fun of(name: String) = entries.find { it.name == name } ?: OSTALO
    }
}

/**
 * Zajedničko za sve što se sinkronizira. Brisanje je oznaka ([deleted]), a ne uklanjanje retka,
 * jer bi inače drugi uređaj obrisani zapis vratio natrag.
 */
interface Record {
    val id: String
    val updatedAt: Long
    val deleted: Boolean
}

@Serializable
@Entity(tableName = "activities", indices = [Index("date")])
data class Activity(
    @PrimaryKey override val id: String,
    val name: String,
    /** ISO datum (yyyy-MM-dd): leksikografski poredak = kronološki. */
    val date: String,
    /** Minute od ponoći; [endMin] može biti 1440 (24:00). */
    val startMin: Int,
    val endMin: Int,
    val category: String,
    override val updatedAt: Long = 0,
    override val deleted: Boolean = false,
) : Record

@Serializable
@Entity(tableName = "reminders", indices = [Index("date")])
data class Reminder(
    @PrimaryKey override val id: String,
    val name: String,
    val description: String,
    val date: String,
    val kind: String,
    override val updatedAt: Long = 0,
    override val deleted: Boolean = false,
) : Record
