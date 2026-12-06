package com.familyhub.app.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class ListsRepository(private val db: FirebaseFirestore) {

    private fun lists(fid: String) = db.collection("families").document(fid).collection("lists")
    private fun items(fid: String, listId: String) = lists(fid).document(listId).collection("items")

    fun observeLists(fid: String): Flow<List<FamilyList>> =
        lists(fid).orderBy("createdAt", Query.Direction.ASCENDING).observe(::toFamilyList)

    fun observeList(fid: String, listId: String): Flow<FamilyList?> = lists(fid).document(listId).observe(::toFamilyList)

    fun observeItems(fid: String, listId: String): Flow<List<ListItem>> =
        items(fid, listId).orderBy("createdAt", Query.Direction.ASCENDING).observe { doc ->
            ListItem(
                id = doc.id,
                text = doc.str("text"),
                done = doc.bool("done"),
                createdByName = doc.str("createdByName"),
                createdAt = doc.long("createdAt"),
            )
        }

    suspend fun addList(fid: String, name: String, type: ListType) {
        lists(fid).add(
            mapOf("name" to name.trim(), "type" to type.name, "createdAt" to System.currentTimeMillis()),
        ).await()
    }

    /** Deletes the list and every item in it (Firestore does not cascade). */
    suspend fun deleteList(fid: String, listId: String) {
        val batch = db.batch()
        items(fid, listId).get().await().documents.forEach { batch.delete(it.reference) }
        batch.delete(lists(fid).document(listId))
        batch.commit().await()
    }

    suspend fun addItem(fid: String, listId: String, me: UserProfile, text: String) {
        items(fid, listId).add(
            mapOf(
                "text" to text.trim(),
                "done" to false,
                "createdByName" to me.name,
                "createdAt" to System.currentTimeMillis(),
            ),
        ).await()
    }

    suspend fun setDone(fid: String, listId: String, itemId: String, done: Boolean) {
        items(fid, listId).document(itemId).update("done", done).await()
    }

    suspend fun deleteItem(fid: String, listId: String, itemId: String) {
        items(fid, listId).document(itemId).delete().await()
    }

    suspend fun clearCompleted(fid: String, listId: String) {
        val done = items(fid, listId).whereEqualTo("done", true).get().await()
        if (done.isEmpty) return
        val batch = db.batch()
        done.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }

    private fun toFamilyList(doc: com.google.firebase.firestore.DocumentSnapshot) = FamilyList(
        id = doc.id,
        name = doc.str("name"),
        type = ListType.from(doc.getString("type")),
        createdAt = doc.long("createdAt"),
    )
}
