package com.filip.kalendar

import com.filip.kalendar.data.Activity
import com.filip.kalendar.data.Reminder
import com.filip.kalendar.data.occurrences
import com.filip.kalendar.sync.DriveApi
import com.filip.kalendar.sync.Snapshot
import com.filip.kalendar.sync.merge
import com.filip.kalendar.ui.WEEK_COUNT
import com.filip.kalendar.ui.layoutDay
import com.filip.kalendar.ui.monthGrid
import com.filip.kalendar.ui.weekIndex
import com.filip.kalendar.ui.weekStart
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    private fun act(id: String, start: Int = 0, end: Int = 60, at: Long = 1, name: String = id, deleted: Boolean = false) =
        Activity(id, name, "2026-12-29", start, end, "POSAO", at, deleted)

    private fun snap(vararg a: Activity) = Snapshot(activities = a.toList())

    @Test fun `offline izmjene s oba uredjaja ostaju`() {
        assertEquals(listOf("a", "b"), merge(snap(act("a")), snap(act("b"))).activities.map { it.id })
    }

    @Test fun `novija izmjena pobjedjuje u oba smjera`() {
        val old = snap(act("a", at = 1, name = "staro"))
        val new = snap(act("a", at = 2, name = "novo"))
        assertEquals("novo", merge(old, new).activities.single().name)
        assertEquals(merge(old, new), merge(new, old))
    }

    @Test fun `isti timestamp daje isti rezultat na oba uredjaja`() {
        val x = snap(act("a", name = "x"))
        val y = snap(act("a", name = "y"))
        assertEquals(merge(x, y), merge(y, x))
    }

    @Test fun `obrisano se ne vraca, a spajanje je idempotentno`() {
        val merged = merge(snap(act("a", at = 1)), snap(act("a", at = 2, deleted = true)))
        assertTrue(merged.activities.single().deleted)
        assertEquals(merged, merge(merged, snap(act("a", at = 1))))
        assertEquals(merged, merge(merged, merged))
    }

    @Test fun `json prezivi zapis i citanje`() {
        val s = snap(act("a", name = "Rođendan \"Ane\" čćžšđ"))
        assertEquals(s, DriveApi.json.decodeFromString<Snapshot>(DriveApi.json.encodeToString(s)))
    }

    @Test fun `preklapanja dijele sirinu, a nadovezane aktivnosti ne`() {
        val placed = layoutDay(listOf(act("a", 480, 600), act("b", 540, 660), act("c", 660, 720))).associateBy { it.activity.id }
        assertEquals(0 to 2, placed.getValue("a").run { lane to lanes })
        assertEquals(1 to 2, placed.getValue("b").run { lane to lanes })
        assertEquals(0 to 1, placed.getValue("c").run { lane to lanes })
    }

    @Test fun `tjedan preko nove godine`() {
        val monday = LocalDate.of(2026, 12, 28)
        assertEquals(monday, weekStart(weekIndex(LocalDate.of(2027, 1, 3))))
        assertEquals(weekIndex(monday) + 1, weekIndex(LocalDate.of(2027, 1, 4)))
        assertEquals(0, weekIndex(LocalDate.of(2000, 1, 1)))
        assertTrue(weekStart(WEEK_COUNT - 1).plusDays(6) >= LocalDate.of(2099, 12, 31))
    }

    private fun days(kind: String, date: String, from: String, to: String) =
        occurrences(listOf(Reminder("r", "Ana", "", date, kind)), LocalDate.parse(from), LocalDate.parse(to)).keys.toList()

    @Test fun `rodjendan se ponavlja od unesene godine nadalje`() {
        assertEquals(listOf("2030-01-02"), days("RODJENDAN", "2026-01-02", "2029-12-31", "2030-01-06"))
        assertEquals(listOf("2029-12-31"), days("RODJENDAN", "2026-12-31", "2029-12-31", "2030-01-06"))
        assertEquals(emptyList<String>(), days("RODJENDAN", "2026-01-02", "2025-01-01", "2025-01-31"))
        assertEquals(emptyList<String>(), days("VAZNO", "2026-01-02", "2027-01-01", "2027-01-31"))
    }

    @Test fun `rodjendan 29 veljace`() {
        assertEquals(listOf("2027-02-28"), days("RODJENDAN", "2024-02-29", "2027-02-01", "2027-03-07"))
        assertEquals(listOf("2028-02-29"), days("RODJENDAN", "2024-02-29", "2028-02-01", "2028-03-05"))
    }

    @Test fun `mreza mjeseca`() {
        assertEquals(4, monthGrid(YearMonth.of(2027, 2)).size)
        assertEquals(6, monthGrid(YearMonth.of(2026, 8)).size)
        assertEquals(LocalDate.of(2026, 11, 30), monthGrid(YearMonth.of(2026, 12)).first().first())
    }
}
