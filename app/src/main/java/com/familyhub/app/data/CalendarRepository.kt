package com.familyhub.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class CalendarRepository(private val db: FirebaseFirestore) {

    private fun events(fid: String) = db.collection("families").document(fid).collection("events")

    /** Events starting in [fromMillis, toMillis). */
    private fun range(fid: String, fromMillis: Long, toMillis: Long) =
        events(fid)
            .whereGreaterThanOrEqualTo("startMillis", fromMillis)
            .whereLessThan("startMillis", toMillis)
            .orderBy("startMillis", Query.Direction.ASCENDING)

    fun observeEvents(fid: String, fromMillis: Long, toMillis: Long): Flow<List<FamilyEvent>> =
        range(fid, fromMillis, toMillis).observe(::toEvent)

    /** One-off read, for background work. */
    suspend fun getEvents(fid: String, fromMillis: Long, toMillis: Long): List<FamilyEvent> =
        range(fid, fromMillis, toMillis).get().await().documents.map(::toEvent)

    private fun toEvent(doc: DocumentSnapshot) = FamilyEvent(
        id = doc.id,
        title = doc.str("title"),
        notes = doc.str("notes"),
        startMillis = doc.long("startMillis"),
        allDay = doc.bool("allDay"),
        createdBy = doc.str("createdBy"),
        createdByName = doc.str("createdByName"),
        emoji = doc.str("emoji").ifEmpty { "📅" },
        endMillis = doc.long("endMillis"),
        visibility = Visibility.from(doc.getString("visibility")),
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
    ) {
        events(fid).add(
            mapOf(
                "title" to title.trim(),
                "notes" to notes.trim(),
                "startMillis" to startMillis,
                "allDay" to allDay,
                "createdBy" to me.uid,
                "createdByName" to me.name,
                "emoji" to emoji,
                "endMillis" to endMillis,
                "visibility" to visibility.key,
            ),
        ).await()
    }

    suspend fun deleteEvent(fid: String, eventId: String) {
        events(fid).document(eventId).delete().await()
    }
}
