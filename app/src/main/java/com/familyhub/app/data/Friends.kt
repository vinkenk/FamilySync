package com.familyhub.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Every calendar day an event covers, from its start to its last day. */
fun FamilyEvent.days(zone: ZoneId = ZoneId.systemDefault()): List<LocalDate> =
    daysBetween(startMillis, lastMillis, zone)

fun FriendEvent.days(zone: ZoneId = ZoneId.systemDefault()): List<LocalDate> =
    daysBetween(startMillis, maxOf(startMillis, endMillis), zone)

private fun daysBetween(start: Long, end: Long, zone: ZoneId): List<LocalDate> {
    val first = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
    val last = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
    return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.take(366).toList()
}
