package com.familyhub.app.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Plans shared between families (staycations, parties, trips). Only families
 * taking part can see a plan or anything in it; joining needs its invite code.
 */
class SharedEventsRepository {
    private val db get() = Supa.client

    private suspend fun load(eventIds: List<String>): List<SharedEvent> {
        if (eventIds.isEmpty()) return emptyList()
        val families = db.from("shared_event_families").select { filter { isIn("event_id", eventIds) } }
            .decodeList<SharedFamilyRow>().groupBy { it.eventId }
        return db.from("shared_events").select { filter { isIn("id", eventIds) } }
            .decodeList<SharedEventRow>()
            .map { r ->
                val taking = families[r.id].orEmpty()
                SharedEvent(
                    id = r.id,
                    title = r.title,
                    emoji = r.emoji.ifEmpty { "🏖️" },
                    notes = r.notes,
                    startMillis = r.startMillis,
                    endMillis = maxOf(r.endMillis, r.startMillis),
                    allDay = r.allDay,
                    inviteCode = r.inviteCode,
                    familyIds = taking.map { it.familyId },
                    familyNames = taking.associate { it.familyId to it.familyName },
                    createdByFamily = r.createdByFamily,
                    createdByName = r.createdByName,
                )
            }
            .sortedBy { it.startMillis }
    }

    private suspend fun idsFor(fid: String): List<String> =
        db.from("shared_event_families").select { filter { eq("family_id", fid) } }
            .decodeList<SharedFamilyRow>().map { it.eventId }

    /** Every shared event [fid] takes part in, soonest first. */
    fun observeForFamily(fid: String): Flow<List<SharedEvent>> =
        live(Watch("shared_event_families"), Watch("shared_events")) { load(idsFor(fid)) }

    fun observe(id: String): Flow<SharedEvent?> =
        live(Watch("shared_events", "id", id), Watch("shared_event_families", "event_id", id)) { load(listOf(id)).firstOrNull() }

    /** One-off read, for background reminders. */
    suspend fun getForFamily(fid: String): List<SharedEvent> = load(idsFor(fid))

    /** Creates a shared event for [family] and returns its id. */
    suspend fun create(
        family: Family,
        me: UserProfile,
        title: String,
        emoji: String,
        notes: String,
        startMillis: Long,
        endMillis: Long,
        allDay: Boolean,
    ): String = friendly {
        db.postgrest.rpc("create_shared_event", buildJsonObject {
            put("p_title", title.trim())
            put("p_emoji", emoji)
            put("p_notes", notes.trim())
            put("p_start", startMillis)
            put("p_end", endMillis)
            put("p_all_day", allDay)
        }).decodeAs<String>()
    }

    /** Adds [family] to the event with this invite code and returns its id. */
    suspend fun join(code: String, family: Family): String = friendly {
        db.postgrest.rpc("join_shared_event", buildJsonObject { put("p_code", code.trim().uppercase()) }).decodeAsOrNull<String>()
            ?: error("No shared plan found for code ${code.trim().uppercase()}")
    }

    /** Takes [fid] out of the event; it disappears from that family's calendar. */
    suspend fun leave(id: String, fid: String) = friendly {
        db.postgrest.rpc("leave_shared_event", buildJsonObject { put("p_event", id) })
    }

    /** Only the family that created the event can delete it (for everyone). */
    suspend fun delete(shared: SharedEvent) = friendly {
        db.from("shared_events").delete { filter { eq("id", shared.id) } }
    }

    // ------------------------------------------------------------ Who's going

    fun observeAttendees(id: String): Flow<List<Attendee>> = live(Watch("shared_attendees", "event_id", id)) {
        db.from("shared_attendees").select { filter { eq("event_id", id) } }.decodeList<AttendeeRow>().map {
            Attendee(
                uid = it.userId,
                familyId = it.familyId,
                familyName = it.familyName,
                name = it.name,
                emoji = it.emoji,
                colorIndex = it.colorIndex,
                going = it.going,
            )
        }
    }

    /** Members of a family set going / not going for anyone in their own family. */
    suspend fun setGoing(id: String, family: Family, member: Member, going: Boolean) = friendly {
        db.from("shared_attendees").upsert(buildJsonObject {
            put("event_id", id)
            put("user_id", member.uid)
            put("family_id", family.id)
            put("family_name", family.name)
            put("name", member.name)
            put("emoji", member.emoji)
            put("color_index", member.colorIndex)
            put("going", going)
        })
    }

    // ------------------------------------------------------------ Packing list

    fun observeItems(id: String): Flow<List<SharedItem>> = live(Watch("shared_items", "event_id", id)) {
        db.from("shared_items").select {
            filter { eq("event_id", id) }
            order("created_at", Order.ASCENDING)
        }.decodeList<SharedItemRow>().map {
            SharedItem(
                id = it.id,
                text = it.text,
                done = it.done,
                createdByName = it.createdByName,
                familyName = it.familyName,
                createdAt = it.createdAt,
                stars = it.stars,
                doneBy = it.doneBy,
                doneByFamily = it.doneByFamily,
            )
        }
    }

    suspend fun addItem(id: String, family: Family, me: UserProfile, text: String) = friendly {
        db.from("shared_items").insert(buildJsonObject {
            put("event_id", id)
            put("text", text.trim())
            put("created_by", me.uid)
            put("created_by_name", me.name)
            put("family_name", family.name)
            put("created_at", System.currentTimeMillis())
        })
    }

    /** Ticks an item off (earning a star in your own family) or back on. */
    suspend fun setDone(id: String, item: SharedItem, done: Boolean, family: Family, me: UserProfile) = friendly {
        db.postgrest.rpc("set_shared_item_done", buildJsonObject {
            put("p_item", item.id)
            put("p_done", done)
        })
    }

    suspend fun deleteItem(id: String, itemId: String) = friendly {
        db.from("shared_items").delete { filter { eq("id", itemId) } }
    }

    // ------------------------------------------------------------ Chat

    fun observeMessages(id: String): Flow<List<Message>> = live(Watch("shared_messages", "event_id", id)) {
        db.from("shared_messages").select {
            filter { eq("event_id", id) }
            order("sent_at", Order.DESCENDING)
            limit(200)
        }.decodeList<SharedMessageRow>().map {
            Message(
                id = it.id,
                text = it.text,
                senderId = it.senderId.orEmpty(),
                senderName = it.senderName,
                sentAt = it.sentAt,
                familyName = it.familyName,
            )
        }
    }

    suspend fun send(id: String, family: Family, me: UserProfile, text: String) = friendly {
        db.from("shared_messages").insert(buildJsonObject {
            put("event_id", id)
            put("text", text.trim())
            put("sender_id", me.uid)
            put("sender_name", me.name)
            put("family_name", family.name)
            put("sent_at", System.currentTimeMillis())
        })
    }
}
