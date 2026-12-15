package com.familyhub.app

import com.familyhub.app.data.FamilyEvent
import com.familyhub.app.ui.today.busyDays
import com.familyhub.app.ui.today.dailyQuote
import com.familyhub.app.ui.today.weekOf
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekTest {
    private val zone = ZoneId.of("Europe/London")
    private fun millis(d: LocalDate, hour: Int = 9) = d.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    private fun event(start: LocalDate, end: LocalDate? = null) =
        FamilyEvent("e", "Trip", "", millis(start), allDay = true, createdBy = "u", createdByName = "Ana", endMillis = end?.let { millis(it) } ?: 0)

    @Test fun the_week_runs_from_its_first_day() {
        val tuesday = LocalDate.of(2026, 12, 15)
        val week = weekOf(tuesday, DayOfWeek.MONDAY)
        assertEquals(7, week.size)
        assertEquals(LocalDate.of(2026, 12, 14), week.first())
        assertEquals(LocalDate.of(2026, 12, 20), week.last())
        assertTrue(tuesday in week)
    }

    @Test fun weeks_can_start_on_sunday() {
        val week = weekOf(LocalDate.of(2026, 12, 15), DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 12, 13), week.first())
        // On the first day itself, the week starts that day.
        assertEquals(LocalDate.of(2026, 12, 13), weekOf(LocalDate.of(2026, 12, 13), DayOfWeek.SUNDAY).first())
    }

    @Test fun every_day_of_a_trip_is_busy() {
        val days = busyDays(listOf(event(LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 27))), zone)
        assertEquals((24..27).map { LocalDate.of(2026, 12, it) }.toSet(), days)
    }

    @Test fun a_one_day_event_marks_one_day() {
        assertEquals(setOf(LocalDate.of(2026, 12, 16)), busyDays(listOf(event(LocalDate.of(2026, 12, 16))), zone))
        assertTrue(busyDays(emptyList(), zone).isEmpty())
    }

    @Test fun the_quote_changes_each_day_but_not_during_it() {
        val day = LocalDate.of(2026, 12, 15)
        assertEquals(dailyQuote(day), dailyQuote(LocalDate.of(2026, 12, 15)))
        assertNotEquals(dailyQuote(day), dailyQuote(day.plusDays(1)))
    }
}
