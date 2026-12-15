package com.familyhub.app.ui.today

import com.familyhub.app.data.FamilyEvent
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** The seven days of the week [today] is in, starting on [firstDay] (Monday in most countries). */
fun weekOf(today: LocalDate, firstDay: DayOfWeek): List<LocalDate> {
    val start = today.with(TemporalAdjusters.previousOrSame(firstDay))
    return (0L until 7L).map { start.plusDays(it) }
}

/** Every day that has something on it, counting each day of a multi-day trip. */
fun busyDays(events: List<FamilyEvent>, zone: ZoneId): Set<LocalDate> = buildSet {
    events.forEach { e ->
        val first = Instant.ofEpochMilli(e.startMillis).atZone(zone).toLocalDate()
        val last = Instant.ofEpochMilli(e.lastMillis).atZone(zone).toLocalDate()
        var day = first
        // Capped so a mistyped end date can't make a huge loop.
        while (!day.isAfter(last) && size < 400) {
            add(day)
            day = day.plusDays(1)
        }
    }
}

private val QUOTES = listOf(
    "Teamwork makes the dream work.",
    "Small jobs add up to big stars.",
    "Together we've got this!",
    "Every little job counts.",
    "Be kind, be brave, be you.",
    "A happy home starts with a helping hand.",
    "Little by little, we do big things.",
)

/** A cheerful line for the day; the same all day, a new one tomorrow. */
fun dailyQuote(date: LocalDate): String = QUOTES[Math.floorMod(date.toEpochDay(), QUOTES.size.toLong()).toInt()]
