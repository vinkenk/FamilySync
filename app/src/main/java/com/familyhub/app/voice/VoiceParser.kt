package com.familyhub.app.voice

import com.familyhub.app.data.Visibility
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** What someone asked for out loud. */
sealed interface VoiceCommand {
    /** "I have math test on March 11, log it" */
    data class Event(
        val title: String,
        val date: LocalDate,
        val time: LocalTime?,
        val endDate: LocalDate?,
        val emoji: String,
        val visibility: Visibility,
        /** False when no day was said, so the form starts on today. */
        val dateHeard: Boolean,
    ) : VoiceCommand

    /** "Add milk and eggs to the shopping list", "We need bread" */
    data class Shopping(val items: List<String>) : VoiceCommand

    data class NotUnderstood(val heard: String) : VoiceCommand
}

/**
 * Turns everyday English into an event or shopping items, without any
 * online service. It knows dates ("March 11", "the 15th", "next Tuesday",
 * "tomorrow", "in 3 days", "December 25 to January 2"), times ("at 3pm",
 * "4:30", "at noon", "tonight at 7") and filler kids say ("I have…",
 * "log it", "please"). Anything it gets wrong is fixed in the form after.
 */
object VoiceParser {
    private val IC = setOf(RegexOption.IGNORE_CASE)

    private val MONTHS = mapOf(
        "january" to 1, "jan" to 1, "february" to 2, "feb" to 2, "march" to 3, "mar" to 3, "april" to 4, "apr" to 4,
        "may" to 5, "june" to 6, "jun" to 6, "july" to 7, "jul" to 7, "august" to 8, "aug" to 8,
        "september" to 9, "sept" to 9, "sep" to 9, "october" to 10, "oct" to 10, "november" to 11, "nov" to 11,
        "december" to 12, "dec" to 12,
    )
    private const val MONTH =
        "(january|february|march|april|may|june|july|august|september|october|november|december|jan|feb|mar|apr|jun|jul|aug|sept|sep|oct|nov|dec)\\.?"
    private const val DAY = "(\\d{1,2})(?:st|nd|rd|th)?\\b"
    private const val YEAR = "(?:,?\\s+(\\d{4})\\b)?"

    private val WEEKDAYS = DayOfWeek.entries.associateBy { it.name.lowercase() }
    private val NUMBER_WORDS = mapOf(
        "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
    )
    private const val NUM = "(\\d{1,2}|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve)"

    private val monthDay = Regex("\\b(?:on\\s+|for\\s+)?(?:the\\s+)?$MONTH\\s+(?:the\\s+)?$DAY$YEAR", IC)
    private val dayMonth = Regex("\\b(?:on\\s+|for\\s+)?(?:the\\s+)?$DAY\\s+(?:of\\s+)?$MONTH$YEAR", IC)
    private val dayAfterTomorrow = Regex("\\b(?:on\\s+)?the\\s+day\\s+after\\s+tomorrow\\b|\\bday\\s+after\\s+tomorrow\\b", IC)
    private val tomorrow = Regex("\\b(?:for\\s+)?tomorrow(?:'s)?\\b", IC)
    private val todayWords = Regex("\\b(?:for\\s+)?(today|tonight|this\\s+evening|this\\s+afternoon)\\b", IC)
    private val inN = Regex("\\bin\\s+$NUM\\s+(days?|weeks?|months?)\\b", IC)
    private val weekday = Regex(
        "\\b(?:on\\s+|this\\s+|next\\s+|coming\\s+|this\\s+coming\\s+)?(monday|tuesday|wednesday|thursday|friday|saturday|sunday)s?\\b",
        IC,
    )
    private val theNth = Regex("\\b(?:on\\s+)?the\\s+(\\d{1,2})(?:st|nd|rd|th)\\b", IC)

    private val rangeJoin = Regex("^\\s*(?:to|until|till|til|through|thru|-|–)\\s*", IC)
    private val endMonthDay = Regex("^(?:the\\s+)?$MONTH\\s+$DAY$YEAR", IC)
    private val endDayMonth = Regex("^(?:the\\s+)?$DAY\\s+(?:of\\s+)?$MONTH$YEAR", IC)
    private val endDayOnly = Regex("^(?:the\\s+)?(\\d{1,2})(?:st|nd|rd|th)?\\b(?!\\s*(?::|am\\b|pm\\b|a\\.m|p\\.m|o'?clock))", IC)

    private val timeAmPm = Regex("(?:\\bat\\s+|@\\s*)?\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.?|p\\.m\\.?)(?=\\W|$)", IC)
    private val timeColon = Regex("(?:\\bat\\s+|@\\s*)?\\b(\\d{1,2}):(\\d{2})\\b", IC)
    private val timeAt = Regex("\\bat\\s+$NUM(?:\\s+o'?clock)?\\b", IC)
    private val timeOClock = Regex("\\b$NUM\\s+o'?clock\\b", IC)
    private val noon = Regex("\\b(?:at\\s+)?(noon|midday|lunchtime|lunch\\s+time)\\b", IC)
    private val partOfDay = Regex("\\bin\\s+the\\s+(morning|afternoon|evening)\\b", IC)

    private val shoppingAdd = Regex(
        "^(?:please\\s+)?(?:can\\s+you\\s+)?(?:add|put)\\s+(.+?)\\s+(?:to|on|in|onto|into)\\s+(?:the\\s+|our\\s+|my\\s+)?(?:shopping|grocery|groceries)(?:\\s+list)?\\b.*$",
        IC,
    )
    private val shoppingNeed = Regex(
        "^(?:please\\s+)?(?:we\\s+need(?:\\s+to\\s+(?:buy|get))?(?:\\s+(?:some|more))?|we'?re\\s+out\\s+of|we\\s+are\\s+out\\s+of|we\\s+ran\\s+out\\s+of|buy|get\\s+some)\\s+(.+)$",
        IC,
    )

    private val friendsAway = Regex("\\b(friends?|other\\s+famil(?:y|ies))\\b.*\\b(away|gone|out\\s+of\\s+town)\\b|\\b(away|gone)\\b.*\\bfriends?\\b", IC)
    private val friendsSee = Regex("\\bfriends?\\b.*\\b(see|know|share|show)\\b|\\b(share|show)\\b.*\\bfriends?\\b", IC)
    private val friendsClause = Regex(
        ",?\\s*(?:and\\s+)?(?:\\b(?:tell|show|let|share(?:\\s+it)?\\s+with|so)\\b.*\\bfriends?\\b.*|\\bfriends?\\s+can\\s+(?:see|know).*)$",
        IC,
    )

    private val fillers = listOf(
        "\\b(?:can|could|would|will)\\s+you\\b",
        "\\bplease\\b",
        "^\\s*(?:hey|ok|okay|so|um+|uh+)\\b",
        "\\b(?:log|save|add|put|write|note|mark)\\s+(?:it|that|this)(?:\\s+(?:down|in))?\\b",
        "\\b(?:on|to|in|into)\\s+(?:the|my|our)\\s+(?:calendar|schedule|planner)\\b",
        "\\bcalendar\\b",
        "\\bremind\\s+(?:me|us)(?:\\s+(?:that|about|of|to))?\\b",
        "\\bdon'?t\\s+forget(?:\\s+(?:that|about))?\\b",
        "\\bremember(?:\\s+(?:that|to))?\\b",
        "^\\s*(?:i|we)\\s*(?:'ve|\\s+have)?\\s+got\\b",
        "^\\s*(?:i|we)\\s+(?:have|had|will\\s+have|'ll\\s+have)\\b",
        "^\\s*(?:i'?m|i\\s+am|we'?re|we\\s+are)\\s+(?:going\\s+to|gonna|having)\\b",
        "^\\s*(?:i'?m|we'?re)\\s+having\\b",
        "^\\s*there(?:'s|\\s+is)(?:\\s+going\\s+to\\s+be)?\\b",
        "^\\s*(?:add|schedule|create|make|new|log|put|set\\s+up)(?:\\s+(?:a|an|new))?(?:\\s+event)?\\b",
        "^\\s*have\\b",
    ).map { Regex(it, IC) }

    private val leadingStop = setOf("the", "a", "an", "on", "at", "for", "to", "my", "our", "and", "is", "that", "of", "from", "with")
    private val trailingStop = setOf("on", "at", "for", "to", "from", "and", "is", "this", "next", "the", "of", "until", "in", "by", "with", "it", "due")

    fun parse(heard: String, today: LocalDate): VoiceCommand {
        val spoken = heard.replace('’', '\'').trim()
        if (spoken.isEmpty()) return VoiceCommand.NotUnderstood(heard)

        // Visibility for friend families, then drop that part of the sentence.
        var text = spoken
        val visibility = when {
            friendsAway.containsMatchIn(text) -> Visibility.AWAY
            friendsSee.containsMatchIn(text) -> Visibility.FULL
            else -> Visibility.PRIVATE
        }
        if (visibility != Visibility.PRIVATE) text = friendsClause.replace(text, "")

        val date = findDate(text, today)
        if (date == null) shopping(spoken)?.let { return it }
        if (date != null) text = text.cut(date.span)
        val pm = date?.evening == true || partOfDay.find(text)?.groupValues?.get(1)?.lowercase().let { it == "afternoon" || it == "evening" }
        text = partOfDay.replace(text, " ")
        val time = findTime(text, pm)
        if (time != null) text = text.cut(time.second)

        val title = cleanTitle(text)
        if (title.isEmpty()) return VoiceCommand.NotUnderstood(heard)
        return VoiceCommand.Event(
            title = title,
            date = date?.date ?: today,
            time = time?.first,
            endDate = date?.end?.takeIf { it.isAfter(date.date) },
            emoji = guessEmoji(title),
            visibility = visibility,
            dateHeard = date != null,
        )
    }

    // ---- Shopping

    private fun shopping(text: String): VoiceCommand.Shopping? {
        val match = shoppingAdd.find(text) ?: shoppingNeed.find(text) ?: return null
        val items = match.groupValues[1]
            .split(Regex(",|\\band\\b|&|\\bplus\\b|\\balso\\b", IC))
            .map { item ->
                var s = fillers.fold(item) { acc, r -> r.replace(acc, " ") }
                s = s.replace(Regex("\\b(?:some|more|a|an|the|please|for|from|at|the\\s+store)\\b", IC), " ")
                s.replace(Regex("[\\s.!?]+"), " ").trim()
            }
            .filter { it.isNotEmpty() }
            .map { it.replaceFirstChar(Char::uppercase) }
        return if (items.isEmpty()) null else VoiceCommand.Shopping(items)
    }

    // ---- Dates

    private data class FoundDate(val date: LocalDate, val end: LocalDate?, val span: IntRange, val evening: Boolean = false)

    private fun findDate(text: String, today: LocalDate): FoundDate? {
        monthDay.find(text)?.let { m ->
            val d = dateOf(today, MONTHS.getValue(m.month(1)), m.groupValues[2].toInt(), m.groupValues[3]) ?: return@let
            return withEnd(text, d, m.range, today)
        }
        dayMonth.find(text)?.let { m ->
            val d = dateOf(today, MONTHS.getValue(m.month(2)), m.groupValues[1].toInt(), m.groupValues[3]) ?: return@let
            return withEnd(text, d, m.range, today)
        }
        dayAfterTomorrow.find(text)?.let { return FoundDate(today.plusDays(2), null, it.range) }
        tomorrow.find(text)?.let { return withEnd(text, today.plusDays(1), it.range, today) }
        todayWords.find(text)?.let { m ->
            val word = m.groupValues[1].lowercase()
            return FoundDate(today, null, m.range, evening = word != "today")
        }
        inN.find(text)?.let { m ->
            val n = number(m.groupValues[1]).toLong()
            val unit = m.groupValues[2].lowercase()
            val d = when {
                unit.startsWith("week") -> today.plusWeeks(n)
                unit.startsWith("month") -> today.plusMonths(n)
                else -> today.plusDays(n)
            }
            return FoundDate(d, null, m.range)
        }
        weekday.find(text)?.let { m ->
            val target = WEEKDAYS.getValue(m.groupValues[1].lowercase())
            var ahead = (target.value - today.dayOfWeek.value + 7) % 7
            if (ahead == 0 && m.value.trim().lowercase().startsWith("next")) ahead = 7
            return withEnd(text, today.plusDays(ahead.toLong()), m.range, today)
        }
        theNth.find(text)?.let { m ->
            val day = m.groupValues[1].toInt()
            val thisMonth = runCatching { today.withDayOfMonth(day) }.getOrNull()
            val d = if (thisMonth != null && !thisMonth.isBefore(today)) thisMonth
            else runCatching { today.plusMonths(1).withDayOfMonth(day) }.getOrNull() ?: return@let
            return withEnd(text, d, m.range, today)
        }
        return null
    }

    /** "December 25 to January 2", "March 3 to 5", "Friday to Sunday". */
    private fun withEnd(text: String, start: LocalDate, span: IntRange, today: LocalDate): FoundDate {
        val rest = text.substring(span.last + 1)
        val join = rangeJoin.find(rest) ?: return FoundDate(start, null, span)
        val after = rest.substring(join.range.last + 1)
        val offset = span.last + 1 + join.range.last + 1
        fun found(end: LocalDate?, length: Int): FoundDate =
            if (end == null || !end.isAfter(start)) FoundDate(start, null, span)
            else FoundDate(start, end, span.first until offset + length)

        endMonthDay.find(after)?.let { m ->
            val end = dateOf(start, MONTHS.getValue(m.month(1)), m.groupValues[2].toInt(), m.groupValues[3])
            return found(end, m.value.length)
        }
        endDayMonth.find(after)?.let { m ->
            val end = dateOf(start, MONTHS.getValue(m.month(2)), m.groupValues[1].toInt(), m.groupValues[3])
            return found(end, m.value.length)
        }
        Regex("^(monday|tuesday|wednesday|thursday|friday|saturday|sunday)s?\\b", IC).find(after)?.let { m ->
            val target = WEEKDAYS.getValue(m.groupValues[1].lowercase())
            var ahead = (target.value - start.dayOfWeek.value + 7) % 7
            if (ahead == 0) ahead = 7
            return found(start.plusDays(ahead.toLong()), m.value.length)
        }
        endDayOnly.find(after)?.let { m ->
            val day = m.groupValues[1].toInt()
            val sameMonth = runCatching { start.withDayOfMonth(day) }.getOrNull()
            val end = if (sameMonth != null && sameMonth.isAfter(start)) sameMonth
            else runCatching { start.plusMonths(1).withDayOfMonth(day) }.getOrNull()
            return found(end, m.value.length)
        }
        return FoundDate(start, null, span)
    }

    /** A date with no year said is the next time that day comes round. */
    private fun dateOf(from: LocalDate, month: Int, day: Int, year: String): LocalDate? {
        if (year.isNotEmpty()) return runCatching { LocalDate.of(year.toInt(), month, day) }.getOrNull()
        val thisYear = runCatching { LocalDate.of(from.year, month, day) }.getOrNull() ?: return null
        return if (thisYear.isBefore(from)) runCatching { LocalDate.of(from.year + 1, month, day) }.getOrNull() else thisYear
    }

    private fun MatchResult.month(group: Int) = groupValues[group].lowercase().removeSuffix(".")

    // ---- Times

    private fun findTime(text: String, evening: Boolean): Pair<LocalTime, IntRange>? {
        timeAmPm.find(text)?.let { m ->
            var hour = m.groupValues[1].toInt() % 12
            if (m.groupValues[3].lowercase().startsWith("p")) hour += 12
            return time(hour, m.groupValues[2], m.range)
        }
        timeColon.find(text)?.let { m -> return time(guessHour(m.groupValues[1].toInt(), evening), m.groupValues[2], m.range) }
        noon.find(text)?.let { return LocalTime.NOON to it.range }
        (timeAt.find(text) ?: timeOClock.find(text))?.let { m ->
            return time(guessHour(number(m.groupValues[1]), evening), "", m.range)
        }
        return null
    }

    private fun time(hour: Int, minutes: String, span: IntRange): Pair<LocalTime, IntRange>? {
        val minute = minutes.toIntOrNull() ?: 0
        if (hour !in 0..23 || minute !in 0..59) return null
        return LocalTime.of(hour, minute) to span
    }

    /** "at 3" is almost always the afternoon; "at 9" the morning. */
    private fun guessHour(said: Int, evening: Boolean): Int = when {
        said >= 13 -> said
        said == 12 -> 12
        evening -> said + 12
        said in 1..6 -> said + 12
        else -> said
    }

    private fun number(word: String): Int = word.toIntOrNull() ?: NUMBER_WORDS[word.lowercase()] ?: 1

    // ---- Title

    private fun String.cut(span: IntRange): String = removeRange(span).let { it.substring(0, span.first) + " " + it.substring(span.first) }

    private fun cleanTitle(text: String): String {
        var t = text
        repeat(2) { t = fillers.fold(t) { acc, r -> r.replace(acc, " ") } }
        t = t.replace(Regex("[\\s,.!?;:]+"), " ").trim()
        var words = t.split(" ").filter { it.isNotBlank() }
        while (words.isNotEmpty() && words.first().lowercase() in leadingStop) words = words.drop(1)
        while (words.isNotEmpty() && words.last().lowercase() in trailingStop) words = words.dropLast(1)
        return words.joinToString(" ").replaceFirstChar(Char::uppercase)
    }

    private val emojiRules = listOf(
        "field trip|excursion" to "🚌",
        "test|exam|quiz|spelling" to "📝",
        "dentist|teeth|tooth|orthodont|braces" to "🦷",
        "doctor|check ?up|clinic|hospital|vaccin|shots?\\b" to "🩺",
        "birthday|bday" to "🎂",
        "party|celebration" to "🎉",
        "soccer|football|futsal" to "⚽",
        "basketball" to "🏀",
        "swim|pool" to "🏊",
        "piano|music|guitar|violin|drum|choir|sing" to "🎹",
        "trip|flight|fly|travel|vacation|holiday|airport|abroad|\\bUS\\b|\\bUSA\\b" to "✈️",
        "camp" to "🏕️",
        "movie|cinema|film" to "🎬",
        "pizza|dinner|lunch|restaurant|eat out" to "🍕",
        "shopping|groceries|mall|market" to "🛒",
        "art|paint|draw|craft" to "🎨",
        "homework|book|library|read|project|report|study" to "📚",
        "school|class|teacher|parent.?teacher" to "🏫",
        "vet|dog|puppy|cat|kitten|pet" to "🐶",
        "meeting|work|office|interview|call" to "💼",
    ).map { (words, emoji) -> Regex("\\b(?:$words)", IC) to emoji }

    fun guessEmoji(title: String): String = emojiRules.firstOrNull { it.first.containsMatchIn(title) }?.second ?: "📅"

}
