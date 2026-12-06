package com.familyhub.app

import com.familyhub.app.data.Visibility
import com.familyhub.app.voice.VoiceCommand
import com.familyhub.app.voice.VoiceParser
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sentences kids and parents actually say. "Today" is Sunday 6 December 2026. */
class VoiceParserTest {
    private val today = LocalDate.of(2026, 12, 6)

    private fun event(said: String): VoiceCommand.Event {
        val c = VoiceParser.parse(said, today)
        assertTrue("Expected an event for \"$said\" but got $c", c is VoiceCommand.Event)
        return c as VoiceCommand.Event
    }

    @Test fun kids_way_of_logging_a_test() {
        val e = event("I have math test on March 11 log it")
        assertEquals("Math test", e.title)
        assertEquals(LocalDate.of(2027, 3, 11), e.date) // March has passed this year, so next March
        assertNull(e.time)
        assertEquals("📝", e.emoji)
    }

    @Test fun ordinals_and_please() {
        val e = event("I have a math test on March 11th, log it please")
        assertEquals("Math test", e.title)
        assertEquals(LocalDate.of(2027, 3, 11), e.date)
    }

    @Test fun next_weekday_with_time() {
        val e = event("Dentist next Tuesday at 3pm")
        assertEquals("Dentist", e.title)
        assertEquals(LocalDate.of(2026, 12, 8), e.date)
        assertEquals(LocalTime.of(15, 0), e.time)
        assertEquals("🦷", e.emoji)
    }

    @Test fun tomorrow_morning_time() {
        val e = event("Soccer practice tomorrow at 9")
        assertEquals("Soccer practice", e.title)
        assertEquals(LocalDate.of(2026, 12, 7), e.date)
        assertEquals(LocalTime.of(9, 0), e.time)
    }

    @Test fun trip_over_new_year_with_friends_away() {
        val e = event("US trip December 25 to January 2 tell our friends we're away")
        assertEquals("US trip", e.title)
        assertEquals(LocalDate.of(2026, 12, 25), e.date)
        assertEquals(LocalDate.of(2027, 1, 2), e.endDate)
        assertEquals(Visibility.AWAY, e.visibility)
        assertEquals("✈️", e.emoji)
    }

    @Test fun party_friends_can_see() {
        val e = event("Birthday party on 20 December at 2 pm, friends can see")
        assertEquals("Birthday party", e.title)
        assertEquals(LocalTime.of(14, 0), e.time)
        assertEquals(Visibility.FULL, e.visibility)
    }

    @Test fun the_nth_and_colon_times() {
        val e = event("Piano lesson on the 15th at 4:30")
        assertEquals(LocalDate.of(2026, 12, 15), e.date)
        assertEquals(LocalTime.of(16, 30), e.time)
    }

    @Test fun tonight_and_in_n_days_and_weekday_ranges() {
        assertEquals(LocalTime.of(19, 0), event("Movie night tonight at 7").time)
        assertEquals(LocalDate.of(2026, 12, 9), event("Field trip in 3 days").date)
        val camping = event("Camping Friday to Sunday")
        assertEquals(LocalDate.of(2026, 12, 11), camping.date)
        assertEquals(LocalDate.of(2026, 12, 13), camping.endDate)
    }

    @Test fun reminders_and_due_dates() {
        assertEquals("Science project", event("Don't forget science project due Monday").title)
        assertEquals("Spelling quiz", event("My spelling quiz is on Thursday").title)
        val sam = event("Remind me that Sam has a dentist appointment on Friday at 10 a.m.")
        assertEquals(LocalTime.of(10, 0), sam.time)
    }

    @Test fun shopping() {
        assertEquals(listOf("Milk", "Eggs"), (VoiceParser.parse("Add milk and eggs to the shopping list", today) as VoiceCommand.Shopping).items)
        assertEquals(listOf("Bread", "Butter", "Apples"), (VoiceParser.parse("We need bread, butter and apples", today) as VoiceCommand.Shopping).items)
    }

    @Test fun nothing_to_log() {
        assertTrue(VoiceParser.parse("log it", today) is VoiceCommand.NotUnderstood)
        assertTrue(VoiceParser.parse("   ", today) is VoiceCommand.NotUnderstood)
    }

    @Test fun no_date_said_starts_on_today() {
        val e = event("Piano practice")
        assertEquals(today, e.date)
        assertEquals(false, e.dateHeard)
    }
}
