package com.familyhub.app

import com.familyhub.app.data.FamilyEvent
import com.familyhub.app.data.FamilyList
import com.familyhub.app.data.FamilyRepository
import com.familyhub.app.data.ListItem
import com.familyhub.app.data.ListType
import com.familyhub.app.data.ListWithItems
import com.familyhub.app.data.Role
import com.familyhub.app.data.SharedEvent
import com.familyhub.app.notifications.remindAt
import com.familyhub.app.ui.chat.isOnlyEmoji
import com.familyhub.app.ui.shared.asFamilyEvent
import com.familyhub.app.ui.shared.days
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class LogicTest {
    private val zone = ZoneId.of("Europe/London")
    private fun millis(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0) =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    private fun event(start: Long, allDay: Boolean) =
        FamilyEvent("e", "Swim", "", start, allDay, "u", "Ana")

    private fun item(done: Boolean) = ListItem("i", "Milk", done, "Ana", 0)

    // ---------------------------------------------------------------- Lists and stars

    @Test fun progress_counts_done_items() {
        val lw = ListWithItems(FamilyList("l", "Groceries", ListType.SHOPPING, 0), listOf(item(true), item(false), item(true), item(false)))
        assertEquals(2, lw.doneCount)
        assertEquals(0.5f, lw.progress, 0.0001f)
    }

    @Test fun empty_list_has_zero_progress() {
        val lw = ListWithItems(FamilyList("l", "Empty", ListType.TODO, 0), emptyList())
        assertEquals(0f, lw.progress, 0f)
    }

    @Test fun items_earn_one_star_by_default() {
        assertEquals(1, item(false).stars)
    }

    @Test fun list_emoji_falls_back_to_its_type() {
        assertEquals("🛒", FamilyList("l", "Food", ListType.SHOPPING, 0).displayEmoji)
        assertEquals("✅", FamilyList("l", "Jobs", ListType.TODO, 0).displayEmoji)
        assertEquals("🧹", FamilyList("l", "Jobs", ListType.TODO, 0, emoji = "🧹").displayEmoji)
    }

    @Test fun unknown_values_get_safe_defaults() {
        assertEquals(Role.OTHER, Role.from("ASTRONAUT"))
        assertEquals(Role.CHILD, Role.from("CHILD"))
        assertEquals(ListType.TODO, ListType.from(null))
    }

    // ---------------------------------------------------------------- Invite codes

    @Test fun invite_codes_are_six_easy_to_read_characters() {
        repeat(200) {
            val code = FamilyRepository.newInviteCode()
            assertEquals(6, code.length)
            assertTrue(code, code.none { it in "01OIL" })
            assertTrue(code, code.all { it.isUpperCase() || it.isDigit() })
        }
    }

    // ---------------------------------------------------------------- Reminders

    @Test fun timed_events_are_reminded_before_they_start() {
        val start = millis(2026, 7, 10, 15, 0)
        assertEquals(millis(2026, 7, 10, 14, 0), remindAt(event(start, false), 60, zone))
        assertEquals(millis(2026, 7, 9, 15, 0), remindAt(event(start, false), 1440, zone))
    }

    @Test fun all_day_events_are_reminded_at_eight_that_morning() {
        val start = millis(2026, 7, 10)
        assertEquals(millis(2026, 7, 10, 8, 0), remindAt(event(start, true), 60, zone))
    }

    // ---------------------------------------------------------------- Shared plans

    private fun plan(start: Long, end: Long) = SharedEvent(
        "s", "Staycation", "🏖️", "", start, end, true, "STAY99",
        listOf("a", "b"), mapOf("a" to "Garcias", "b" to "Smiths"), "a", "Ana",
    )

    @Test fun multi_day_plans_cover_every_day() {
        val days = plan(millis(2026, 7, 10), millis(2026, 7, 12)).days(zone)
        assertEquals(listOf(LocalDate.of(2026, 7, 10), LocalDate.of(2026, 7, 11), LocalDate.of(2026, 7, 12)), days)
    }

    @Test fun plan_ending_before_it_starts_is_one_day() {
        val days = plan(millis(2026, 7, 10), millis(2026, 7, 1)).days(zone)
        assertEquals(listOf(LocalDate.of(2026, 7, 10)), days)
    }

    @Test fun plans_become_events_for_reminders() {
        val e = plan(millis(2026, 7, 10), millis(2026, 7, 12)).asFamilyEvent()
        assertEquals("shared-s", e.id)
        assertEquals("🏖️ Staycation", e.title)
        assertTrue(e.allDay)
    }

    // ---------------------------------------------------------------- Chat

    @Test fun emoji_only_messages_are_detected() {
        assertTrue(isOnlyEmoji("🎉"))
        assertTrue(isOnlyEmoji(" ❤️😂 "))
        assertFalse(isOnlyEmoji("Dinner 🍕"))
        assertFalse(isOnlyEmoji("ok"))
        assertFalse(isOnlyEmoji("!"))
        assertFalse(isOnlyEmoji(""))
    }

    @Test fun app_locks_again_only_after_a_minute_away() {
        val away = 1_000_000L
        assertFalse(com.familyhub.app.security.AppLock.shouldRelock(away, away + 30_000))
        assertTrue(com.familyhub.app.security.AppLock.shouldRelock(away, away + 60_000))
        assertTrue(com.familyhub.app.security.AppLock.shouldRelock(away, away + 3_600_000))
    }
}
