package com.familyhub.app.notifications

import com.familyhub.app.data.FamilyEvent
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** All-day events are reminded at this time on the day. */
val ALL_DAY_REMINDER_TIME: LocalTime = LocalTime.of(8, 0)

/** When to remind about [event]: [leadMinutes] before it, or 8:00 on the day for all-day events. */
fun remindAt(event: FamilyEvent, leadMinutes: Int, zone: ZoneId = ZoneId.systemDefault()): Long =
    if (event.allDay) {
        Instant.ofEpochMilli(event.startMillis).atZone(zone).toLocalDate()
            .atTime(ALL_DAY_REMINDER_TIME).atZone(zone).toInstant().toEpochMilli()
    } else {
        event.startMillis - leadMinutes * 60_000L
    }
