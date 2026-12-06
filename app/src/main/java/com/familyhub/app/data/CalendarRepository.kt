package com.familyhub.app.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class CalendarRepository(private val db: FirebaseFirestore) {

    private fun events(fid: String) = db.collection("families").document(fid).collection("events")

    /** Events starting in [fromMillis, toMillis). */
    fun observeEvents(fid: String, fromMillis: Long, toMillis: Long): Flow<List<FamilyEvent>> =
        events(fid)
            .whereGreaterThanOrEqualTo("startMillis", fromMillis)
            .whereLessThan("startMillis", toMillis)
            .orderBy("startMillis", Query.Direction.ASCENDING)
            .observe { doc ->
                FamilyEvent(
                    id = doc.id,
                    title = doc.str("title"),
                    notes = doc.str("notes"),
                    startMillis = doc.long("startMillis"),
                    allDay = doc.bool("allDay"),
                    createdBy = doc.str("createdBy"),
                    createdByName = doc.str("createdByName"),
                )
            }

    suspend fun addEvent(fid: String, me: UserProfile, title: String, notes: String, startMillis: Long, allDay: Boolean) {
        events(fid).add(
            mapOf(
                "title" to title.trim(),
                "notes" to notes.trim(),
                "startMillis" to startMillis,
                "allDay" to allDay,
                "createdBy" to me.uid,
                "createdByName" to me.name,
            ),
        ).await()
    }

    suspend fun deleteEvent(fid: String, eventId: String) {
        events(fid).document(eventId).delete().await()
    }
}
