package com.familyhub.app

import com.familyhub.app.data.FamilyEvent
import com.familyhub.app.data.FamilyList
import com.familyhub.app.data.FamilyRepository
import com.familyhub.app.data.FriendEvent
import com.familyhub.app.data.ListItem
import com.familyhub.app.data.ListType
import com.familyhub.app.data.ListWithItems
import com.familyhub.app.data.Role
import com.familyhub.app.data.SharedEvent
import com.familyhub.app.data.Visibility
import com.familyhub.app.data.days
import com.familyhub.app.data.forFriends
import com.familyhub.app.data.friendCopy
import com.familyhub.app.data.friendshipId
import com.familyhub.app.notifications.remindAt
import com.familyhub.app.ui.chat.isOnlyEmoji
import com.familyhub.app.ui.shared.asFamilyEvent
import com.familyhub.app.ui.shared.days
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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

    // ---- Friend families

    private fun trip(visibility: Visibility, start: Long = 1_000L, end: Long = 0L) =
        FamilyEvent(
            id = "e1", title = "Trip to the US", notes = "Flight at 6", startMillis = start, allDay = true,
            createdBy = "ana", createdByName = "Ana", emoji = "✈️", endMillis = end, visibility = visibility,
        )

    @Test fun friendship_id_is_the_same_from_both_sides() {
        assertEquals("garcia_smith", friendshipId("garcia", "smith"))
        assertEquals("garcia_smith", friendshipId("smith", "garcia"))
    }

    @Test fun away_copy_has_dates_but_no_title_or_notes() {
        val copy = trip(Visibility.AWAY).friendCopy("garcia", "Garcias")
        assertEquals(setOf("familyId", "familyName", "visibility", "startMillis", "endMillis", "allDay"), copy.keys)
        assertEquals("away", copy["visibility"])
    }

    @Test fun everything_copy_includes_the_title() {
        val copy = trip(Visibility.FULL).friendCopy("garcia", "Garcias")
        assertEquals("Trip to the US", copy["title"])
        assertEquals("Flight at 6", copy["notes"])
    }

    @Test fun trips_cover_every_day_until_their_end() {
        val utc = java.time.ZoneOffset.UTC
        val start = java.time.LocalDate.of(2026, 12, 25).atStartOfDay(utc).toInstant().toEpochMilli()
        val end = java.time.LocalDate.of(2027, 1, 2).atStartOfDay(utc).toInstant().toEpochMilli()
        val days = trip(Visibility.AWAY, start, end).days(utc)
        assertEquals(9, days.size)
        assertEquals(java.time.LocalDate.of(2027, 1, 2), days.last())
    }

    @Test fun only_shared_events_that_have_not_ended_go_to_friends() {
        val now = 10 * 24 * 3_600_000L
        val events = listOf(
            trip(Visibility.PRIVATE, start = now),
            trip(Visibility.AWAY, start = now).copy(id = "away"),
            trip(Visibility.FULL, start = 0L).copy(id = "old"),
        )
        val shown = events.forFriends(now)
        assertEquals(listOf("away"), shown.map { it.id })
    }

    @Test fun friends_see_away_not_the_title() {
        val away = FriendEvent(
            id = "x", familyId = "garcia", familyName = "Garcias", visibility = Visibility.AWAY,
            startMillis = 0, endMillis = 0, allDay = true,
        )
        assertEquals("Garcias are away", away.displayTitle)
        assertEquals("🧳", away.displayEmoji)
        val full = away.copy(visibility = Visibility.FULL, title = "Pool party", emoji = "🎉")
        assertEquals("Garcias: Pool party", full.displayTitle)
    }
}
