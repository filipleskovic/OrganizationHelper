package com.filip.kalendar.data

import java.time.LocalDate

/**
 * Raspoređuje remindere po danima (ključ je ISO datum). Rođendan je u bazi jedan zapis, a prikazuje
 * se svake godine od unesenog datuma nadalje; 29. 2. u neprijestupnoj godini pada na 28. 2.
 */
fun occurrences(reminders: List<Reminder>, from: LocalDate, to: LocalDate): Map<String, List<Reminder>> =
    reminders.flatMap { reminder ->
        val first = LocalDate.parse(reminder.date)
        val dates = if (reminder.kind == ReminderKind.RODJENDAN.name) {
            (maxOf(from.year, first.year)..to.year).map { first.plusYears((it - first.year).toLong()) }
        } else {
            listOf(first)
        }
        dates.filter { it in from..to }.map { "$it" to reminder }
    }.groupBy({ it.first }, { it.second })
