package com.familyhub.app.ui.calendar

import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.data.Visibility
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Saves an event from the form (typed or spoken) and updates friend families' copies. */
suspend fun saveNewEvent(familyId: String, familyName: String, me: UserProfile, event: NewEvent) {
    val zone = ZoneId.systemDefault()
    val start = LocalDateTime.of(event.date, event.time ?: LocalTime.MIDNIGHT).atZone(zone).toInstant().toEpochMilli()
    val end = event.endDate?.takeIf { it.isAfter(event.date) }?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: 0L
    ServiceLocator.calendarRepository.addEvent(
        familyId, me, event.title, event.notes, start,
        allDay = event.time == null, emoji = event.emoji, endMillis = end, visibility = event.visibility,
    )
    if (event.visibility != Visibility.PRIVATE) {
        runCatching { ServiceLocator.friendsRepository.syncMyEvents(familyId, familyName) }
    }
}
