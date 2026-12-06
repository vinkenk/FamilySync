package com.familyhub.app.ui.shared

import com.familyhub.app.data.FamilyEvent
import com.familyhub.app.data.SharedEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Local dates a shared event covers, first to last day. */
fun SharedEvent.days(zone: ZoneId = ZoneId.systemDefault()): List<LocalDate> {
    val first = Instant.ofEpochMilli(startMillis).atZone(zone).toLocalDate()
    val last = Instant.ofEpochMilli(maxOf(endMillis, startMillis)).atZone(zone).toLocalDate()
    return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.take(366).toList()
}

/** "Fri 12 Jul – Sun 14 Jul", or a single date. */
fun SharedEvent.dateRange(zone: ZoneId = ZoneId.systemDefault()): String {
    val fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    val d = days(zone)
    return if (d.size <= 1) d.first().format(fmt) else "${d.first().format(fmt)} – ${d.last().format(fmt)}"
}

/** As a plain event, for reminders. */
fun SharedEvent.asFamilyEvent(): FamilyEvent = FamilyEvent(
    id = "shared-$id",
    title = "$emoji $title",
    notes = notes,
    startMillis = startMillis,
    allDay = allDay,
    createdBy = "",
    createdByName = createdByName,
    emoji = emoji,
)
