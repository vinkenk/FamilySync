package com.familyhub.app.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class CalendarRepository {
    private val db get() = Supa.client

    private suspend fun range(fid: String, fromMillis: Long, toMillis: Long): List<FamilyEvent> =
        db.from("events").select {
            filter {
                eq("family_id", fid)
                gte("start_millis", fromMillis)
                lt("start_millis", toMillis)
            }
            order("start_millis", Order.ASCENDING)
        }.decodeList<EventRow>().map(::toEvent)

    /** Events starting in [fromMillis, toMillis), kept up to date. */
    fun observeEvents(fid: String, fromMillis: Long, toMillis: Long): Flow<List<FamilyEvent>> =
        live(Watch("events", "family_id", fid)) { range(fid, fromMillis, toMillis) }

    /** One-off read, for background work. */
    suspend fun getEvents(fid: String, fromMillis: Long, toMillis: Long): List<FamilyEvent> = range(fid, fromMillis, toMillis)

    private fun toEvent(r: EventRow) = FamilyEvent(
        id = r.id,
        title = r.title,
        notes = r.notes,
        startMillis = r.startMillis,
        allDay = r.allDay,
        createdBy = r.createdBy.orEmpty(),
        createdByName = r.createdByName,
        emoji = r.emoji.ifEmpty { "📅" },
        endMillis = r.endMillis,
        visibility = Visibility.from(r.visibility),
    )

    suspend fun addEvent(
        fid: String,
        me: UserProfile,
        title: String,
        notes: String,
        startMillis: Long,
        allDay: Boolean,
        emoji: String,
        endMillis: Long = 0,
        visibility: Visibility = Visibility.PRIVATE,
    ) = friendly {
        db.from("events").insert(buildJsonObject {
            put("family_id", fid)
            put("title", title.trim())
            put("notes", notes.trim())
            put("start_millis", startMillis)
            put("end_millis", endMillis)
            put("all_day", allDay)
            put("emoji", emoji)
            put("visibility", visibility.key)
            put("created_by", me.uid)
            put("created_by_name", me.name)
        })
    }

    suspend fun deleteEvent(fid: String, eventId: String) = friendly {
        db.from("events").delete { filter { eq("id", eventId) } }
    }
}
