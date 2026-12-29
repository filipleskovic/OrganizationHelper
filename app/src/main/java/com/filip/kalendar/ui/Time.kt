package com.filip.kalendar.ui

import com.filip.kalendar.data.Activity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

const val DAY_END = 24 * 60
const val DEFAULT_START_HOUR = 6
const val MIN_YEAR = 2000
const val MAX_YEAR = 2099

val DAYS_SHORT = listOf("pon", "uto", "sri", "čet", "pet", "sub", "ned")
private val DAYS = listOf("ponedjeljak", "utorak", "srijeda", "četvrtak", "petak", "subota", "nedjelja")
val MONTHS = listOf(
    "Siječanj", "Veljača", "Ožujak", "Travanj", "Svibanj", "Lipanj",
    "Srpanj", "Kolovoz", "Rujan", "Listopad", "Studeni", "Prosinac",
)

fun hhmm(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)
fun shortDate(date: LocalDate) = "${date.dayOfMonth}. ${date.monthValue}."
fun longDate(date: LocalDate) =
    "${DAYS[date.dayOfWeek.value - 1]}, ${date.dayOfMonth}. ${date.monthValue}. ${date.year}."

fun mondayOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

// Stranice tjednog prikaza: 0 je tjedan u kojem je 1. 1. 2000.
private val FIRST_MONDAY = mondayOf(LocalDate.of(MIN_YEAR, 1, 1))
val WEEK_COUNT = weekIndex(LocalDate.of(MAX_YEAR, 12, 31)) + 1
fun weekIndex(date: LocalDate) = ChronoUnit.WEEKS.between(FIRST_MONDAY, mondayOf(date)).toInt()
fun weekStart(index: Int): LocalDate = FIRST_MONDAY.plusWeeks(index.toLong())

/** Svi dani mreže za mjesec: puni tjedni, uključujući rubne dane susjednih mjeseci. */
fun monthGrid(month: YearMonth): List<List<LocalDate>> {
    val first = mondayOf(month.atDay(1))
    val weeks = ChronoUnit.WEEKS.between(first, mondayOf(month.atEndOfMonth())).toInt() + 1
    return List(weeks) { w -> List(7) { d -> first.plusDays(w * 7L + d) } }
}

data class Placed(val activity: Activity, val lane: Int, val lanes: Int)

/** Aktivnosti koje se preklapaju dijele širinu dana; ostale zauzimaju cijelu. Ulaz je jedan dan. */
fun layoutDay(activities: List<Activity>): List<Placed> {
    val result = mutableListOf<Placed>()
    val cluster = mutableListOf<Pair<Activity, Int>>()
    val laneEnds = mutableListOf<Int>()

    fun flush() {
        cluster.mapTo(result) { (activity, lane) -> Placed(activity, lane, laneEnds.size) }
        cluster.clear()
        laneEnds.clear()
    }

    for (activity in activities.sortedWith(compareBy({ it.startMin }, { -it.endMin }))) {
        if (laneEnds.isNotEmpty() && laneEnds.all { it <= activity.startMin }) flush()
        var lane = laneEnds.indexOfFirst { it <= activity.startMin }
        if (lane == -1) {
            lane = laneEnds.size
            laneEnds += activity.endMin
        } else {
            laneEnds[lane] = activity.endMin
        }
        cluster += activity to lane
    }
    flush()
    return result
}
