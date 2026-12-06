package com.familyhub.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Friendship doc id: both family ids, sorted, joined by "_" (the rules check this). */
fun friendshipId(a: String, b: String): String = if (a < b) "${a}_$b" else "${b}_$a"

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

/**
 * The copy of an event that friend families can read. "Away" copies carry
 * only the dates, never the title, notes or picture.
 */
fun FamilyEvent.friendCopy(familyId: String, familyName: String): Map<String, Any> = buildMap {
    put("familyId", familyId)
    put("familyName", familyName)
    put("visibility", visibility.key)
    put("startMillis", startMillis)
    put("endMillis", lastMillis)
    put("allDay", allDay)
    if (visibility == Visibility.FULL) {
        put("title", title)
        put("notes", notes)
        put("emoji", emoji)
    }
}

/** Events worth showing friends: shared ones that haven't ended yet. */
fun List<FamilyEvent>.forFriends(nowMillis: Long): List<FamilyEvent> =
    filter { it.visibility != Visibility.PRIVATE && it.lastMillis >= nowMillis - 24 * 3_600_000L }
