package com.familyhub.app.voice

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What the app says back after hearing someone. */
object VoiceReplies {
    private val dayFormat = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US)

    /** Repeats what it understood, so kids can hear if it got it right. */
    fun heard(command: VoiceCommand, today: LocalDate): String = when (command) {
        is VoiceCommand.Event -> "Okay! ${command.title}, ${whenSaid(command, today)}. Tap save and I'll log it."
        is VoiceCommand.Shopping -> "Okay! Add ${joinItems(command.items)} to the shopping list?"
        is VoiceCommand.NotUnderstood -> "Hmm, I didn't catch that. Try again!"
    }

    fun logged(cheer: String) = "Okay, I'm logging it! $cheer"

    fun addedToShopping(count: Int) = if (count == 1) "Done! I added it to the shopping list." else "Done! I added $count things to the shopping list."

    fun whenSaid(e: VoiceCommand.Event, today: LocalDate): String {
        val time = e.time?.let { " at ${spokenTime(it)}" }.orEmpty()
        val end = e.endDate
        return when {
            end != null -> "from ${day(e.date, today, on = false)} to ${day(end, today, on = false)}"
            !e.dateHeard -> "today$time"
            else -> day(e.date, today) + time
        }
    }

    private fun day(date: LocalDate, today: LocalDate, on: Boolean = true): String = when (date) {
        today -> "today"
        today.plusDays(1) -> "tomorrow"
        else -> (if (on) "on " else "") + date.format(dayFormat)
    }

    fun spokenTime(t: LocalTime): String =
        if (t == LocalTime.NOON) "noon"
        else t.format(DateTimeFormatter.ofPattern(if (t.minute == 0) "h a" else "h:mm a", Locale.US))

    private fun joinItems(items: List<String>): String = when (items.size) {
        0 -> "nothing"
        1 -> items[0].lowercase()
        else -> items.dropLast(1).joinToString(", ") { it.lowercase() } + " and " + items.last().lowercase()
    }
}
