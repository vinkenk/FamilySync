package com.familyhub.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Plans shared between families (staycations, parties, trips).
 *
 * sharedEvents/{id}            the event, with familyIds of every family taking part
 *   attendees/{uid}            who's going, set by members of each person's own family
 *   items/{itemId}             shared packing / to-do list
 *   messages/{messageId}       chat for all the families
 * sharedEventInvites/{code}    eventId, so another family can join with the code
 *
 * The security rules only let families listed in familyIds see any of it.
 */
class SharedEventsRepository(private val db: FirebaseFirestore) {

    private val events get() = db.collection("sharedEvents")
    private fun event(id: String) = events.document(id)
    private fun invites() = db.collection("sharedEventInvites")

    /** Every shared event [fid] takes part in, soonest first. */
    fun observeForFamily(fid: String): Flow<List<SharedEvent>> =
        events.whereArrayContains("familyIds", fid).observe(::toEvent).map { list -> list.sortedBy { it.startMillis } }

    fun observe(id: String): Flow<SharedEvent?> = event(id).observe(::toEvent)

    /** One-off read, for background reminders. */
    suspend fun getForFamily(fid: String): List<SharedEvent> =
        events.whereArrayContains("familyIds", fid).get().await().documents.mapNotNull(::toEvent)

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
    ): String {
        val ref = events.document()
        val code = FamilyRepository.newInviteCode()
        db.batch()
            .set(
                ref,
                mapOf(
                    "title" to title.trim(),
                    "emoji" to emoji,
                    "notes" to notes.trim(),
                    "startMillis" to startMillis,
                    "endMillis" to maxOf(endMillis, startMillis),
                    "allDay" to allDay,
                    "inviteCode" to code,
                    "familyIds" to listOf(family.id),
                    "families" to mapOf(family.id to family.name),
                    "createdByFamily" to family.id,
                    "createdBy" to me.uid,
                    "createdByName" to me.name,
                    "createdAt" to System.currentTimeMillis(),
                ),
            )
            .set(invites().document(code), mapOf("eventId" to ref.id))
            .commit()
            .await()
        return ref.id
    }

    /** Adds [family] to the event with this invite code. Throws [IllegalArgumentException] for a wrong code. */
    suspend fun join(code: String, family: Family): String {
        val normalized = code.trim().uppercase()
        val eventId = invites().document(normalized).get().await().getString("eventId")
            ?: throw IllegalArgumentException("No shared event found for code $normalized")
        event(eventId).update(
            mapOf(
                "familyIds" to FieldValue.arrayUnion(family.id),
                "families.${family.id}" to family.name,
                "joinCode" to normalized,
            ),
        ).await()
        return eventId
    }

    /** Takes [fid] out of the event; it disappears from that family's calendar. */
    suspend fun leave(id: String, fid: String) {
        event(id).update(
            mapOf(
                "familyIds" to FieldValue.arrayRemove(fid),
                "families.$fid" to FieldValue.delete(),
            ),
        ).await()
    }

    /** Only the family that created the event can delete it (for everyone). */
    suspend fun delete(shared: SharedEvent) {
        db.batch()
            .delete(invites().document(shared.inviteCode))
            .delete(event(shared.id))
            .commit()
            .await()
    }

    // ------------------------------------------------------------ Who's going

    fun observeAttendees(id: String): Flow<List<Attendee>> =
        event(id).collection("attendees").observe { doc ->
            Attendee(
                uid = doc.id,
                familyId = doc.str("familyId"),
                familyName = doc.str("familyName"),
                name = doc.str("name"),
                emoji = doc.str("emoji"),
                colorIndex = doc.long("colorIndex").toInt(),
                going = doc.bool("going"),
            )
        }

    /** Members of a family set going / not going for anyone in their own family. */
    suspend fun setGoing(id: String, family: Family, member: Member, going: Boolean) {
        event(id).collection("attendees").document(member.uid).set(
            mapOf(
                "familyId" to family.id,
                "familyName" to family.name,
                "name" to member.name,
                "emoji" to member.emoji,
                "colorIndex" to member.colorIndex,
                "going" to going,
            ),
        ).await()
    }

    // ------------------------------------------------------------ Packing list

    fun observeItems(id: String): Flow<List<SharedItem>> =
        event(id).collection("items").orderBy("createdAt", Query.Direction.ASCENDING).observe { doc ->
            SharedItem(
                id = doc.id,
                text = doc.str("text"),
                done = doc.bool("done"),
                createdByName = doc.str("createdByName"),
                familyName = doc.str("familyName"),
                createdAt = doc.long("createdAt"),
                stars = (doc.getLong("stars") ?: 1L).toInt(),
                doneBy = doc.getString("doneBy"),
                doneByFamily = doc.getString("doneByFamily"),
            )
        }

    suspend fun addItem(id: String, family: Family, me: UserProfile, text: String) {
        event(id).collection("items").add(
            mapOf(
                "text" to text.trim(),
                "done" to false,
                "createdBy" to me.uid,
                "createdByName" to me.name,
                "familyName" to family.name,
                "createdAt" to System.currentTimeMillis(),
                "stars" to 1,
            ),
        ).await()
    }

    /**
     * Ticks an item off (earning stars in your own family) or back on. A star is
     * only taken back when someone in the same family un-ticks it.
     */
    suspend fun setDone(id: String, item: SharedItem, done: Boolean, family: Family, me: UserProfile) {
        val members = db.collection("families").document(family.id).collection("members")
        val batch = db.batch()
        batch.update(
            event(id).collection("items").document(item.id),
            mapOf<String, Any?>(
                "done" to done,
                "doneBy" to if (done) me.uid else null,
                "doneByFamily" to if (done) family.id else null,
            ),
        )
        if (done) {
            batch.update(members.document(me.uid), "stars", FieldValue.increment(item.stars.toLong()))
        } else if (item.doneBy != null && item.doneByFamily == family.id) {
            batch.update(members.document(item.doneBy), "stars", FieldValue.increment(-item.stars.toLong()))
        }
        batch.commit().await()
    }

    suspend fun deleteItem(id: String, itemId: String) {
        event(id).collection("items").document(itemId).delete().await()
    }

    // ------------------------------------------------------------ Chat

    fun observeMessages(id: String): Flow<List<Message>> =
        event(id).collection("messages").orderBy("sentAt", Query.Direction.DESCENDING).limit(200).observe { doc ->
            Message(
                id = doc.id,
                text = doc.str("text"),
                senderId = doc.str("senderId"),
                senderName = doc.str("senderName"),
                sentAt = doc.long("sentAt"),
                familyName = doc.str("familyName"),
            )
        }

    suspend fun send(id: String, family: Family, me: UserProfile, text: String) {
        event(id).collection("messages").add(
            mapOf(
                "text" to text.trim(),
                "senderId" to me.uid,
                "senderName" to me.name,
                "familyName" to family.name,
                "sentAt" to System.currentTimeMillis(),
            ),
        ).await()
    }

    private fun toEvent(doc: DocumentSnapshot): SharedEvent {
        @Suppress("UNCHECKED_CAST")
        val ids = (doc.get("familyIds") as? List<*>).orEmpty().filterIsInstance<String>()
        val names = (doc.get("families") as? Map<*, *>).orEmpty()
            .mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
            .toMap()
        val start = doc.long("startMillis")
        return SharedEvent(
            id = doc.id,
            title = doc.str("title"),
            emoji = doc.str("emoji").ifEmpty { "🏖️" },
            notes = doc.str("notes"),
            startMillis = start,
            endMillis = doc.getLong("endMillis") ?: start,
            allDay = doc.bool("allDay"),
            inviteCode = doc.str("inviteCode"),
            familyIds = ids,
            familyNames = names,
            createdByFamily = doc.str("createdByFamily"),
            createdByName = doc.str("createdByName"),
        )
    }
}
