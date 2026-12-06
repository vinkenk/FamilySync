package com.familyhub.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** A list together with its items, for overviews and progress bars. */
data class ListWithItems(val list: FamilyList, val items: List<ListItem>) {
    val doneCount: Int get() = items.count { it.done }
    val progress: Float get() = if (items.isEmpty()) 0f else doneCount.toFloat() / items.size
}

class ListsRepository(private val db: FirebaseFirestore) {

    private fun lists(fid: String) = db.collection("families").document(fid).collection("lists")
    private fun items(fid: String, listId: String) = lists(fid).document(listId).collection("items")

    fun observeLists(fid: String): Flow<List<FamilyList>> =
        lists(fid).orderBy("createdAt", Query.Direction.ASCENDING).observe(::toFamilyList)

    fun observeList(fid: String, listId: String): Flow<FamilyList?> = lists(fid).document(listId).observe(::toFamilyList)

    fun observeItems(fid: String, listId: String): Flow<List<ListItem>> =
        items(fid, listId).orderBy("createdAt", Query.Direction.ASCENDING).observe(::toListItem)

    /** Every list with its items. A family has few lists, so one listener per list is fine. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeAllLists(fid: String): Flow<List<ListWithItems>> =
        observeLists(fid).flatMapLatest { lists ->
            if (lists.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(lists.map { list -> observeItems(fid, list.id).map { ListWithItems(list, it) } }) { it.toList() }
            }
        }

    /** The family's first shopping list, made if there isn't one yet. */
    suspend fun shoppingListId(fid: String): String {
        val existing = lists(fid).whereEqualTo("type", ListType.SHOPPING.name).limit(1).get().await().documents.firstOrNull()
        if (existing != null) return existing.id
        return lists(fid).add(
            mapOf("name" to "Shopping", "type" to ListType.SHOPPING.name, "emoji" to "🛒", "createdAt" to System.currentTimeMillis()),
        ).await().id
    }

    suspend fun addList(fid: String, name: String, type: ListType, emoji: String) {
        lists(fid).add(
            mapOf("name" to name.trim(), "type" to type.name, "emoji" to emoji, "createdAt" to System.currentTimeMillis()),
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
                "createdBy" to me.uid,
                "createdByName" to me.name,
                "createdAt" to System.currentTimeMillis(),
            ),
        ).await()
    }

    /**
     * Ticks an item off (the person ticking it earns its stars) or back on
     * (whoever ticked it loses them again).
     */
    suspend fun setDone(fid: String, listId: String, item: ListItem, done: Boolean, me: UserProfile) {
        val members = db.collection("families").document(fid).collection("members")
        val batch = db.batch()
        batch.update(
            items(fid, listId).document(item.id),
            mapOf<String, Any?>("done" to done, "doneBy" to if (done) me.uid else null),
        )
        if (done) {
            batch.update(members.document(me.uid), "stars", FieldValue.increment(item.stars.toLong()))
        } else if (item.doneBy != null) {
            batch.update(members.document(item.doneBy), "stars", FieldValue.increment(-item.stars.toLong()))
        }
        batch.commit().await()
    }

    /** Pass null to unassign. */
    suspend fun assign(fid: String, listId: String, itemId: String, member: Member?, me: UserProfile) {
        items(fid, listId).document(itemId).update(
            mapOf<String, Any?>(
                "assigneeId" to member?.uid,
                "assigneeName" to member?.name.orEmpty(),
                "assignedBy" to me.uid,
                "assignedByName" to me.name,
            ),
        ).await()
    }

    /** Open items assigned to [uid] across all lists, as (list name, item). For background work. */
    suspend fun getOpenItemsFor(fid: String, uid: String): List<Pair<String, ListItem>> =
        lists(fid).get().await().documents.flatMap { listDoc ->
            items(fid, listDoc.id).whereEqualTo("assigneeId", uid).get().await().documents
                .map(::toListItem)
                .filter { !it.done }
                .map { listDoc.str("name") to it }
        }

    suspend fun deleteItem(fid: String, listId: String, itemId: String) {
        items(fid, listId).document(itemId).delete().await()
    }

    /** Puts a deleted item back with its original id (for Undo). */
    suspend fun restoreItem(fid: String, listId: String, item: ListItem) {
        items(fid, listId).document(item.id).set(
            mapOf(
                "text" to item.text,
                "done" to item.done,
                "createdByName" to item.createdByName,
                "createdAt" to item.createdAt,
                "assigneeId" to item.assigneeId,
                "assigneeName" to item.assigneeName,
                "stars" to item.stars,
                "doneBy" to item.doneBy,
                "restored" to true, // so the Cloud Function doesn't announce it again
            ),
        ).await()
    }

    suspend fun clearCompleted(fid: String, listId: String) {
        val done = items(fid, listId).whereEqualTo("done", true).get().await()
        if (done.isEmpty) return
        val batch = db.batch()
        done.documents.forEach { batch.delete(it.reference) }
        batch.commit().await()
    }

    private fun toFamilyList(doc: DocumentSnapshot) = FamilyList(
        id = doc.id,
        name = doc.str("name"),
        type = ListType.from(doc.getString("type")),
        createdAt = doc.long("createdAt"),
        emoji = doc.str("emoji"),
    )

    private fun toListItem(doc: DocumentSnapshot) = ListItem(
        id = doc.id,
        text = doc.str("text"),
        done = doc.bool("done"),
        createdByName = doc.str("createdByName"),
        createdAt = doc.long("createdAt"),
        assigneeId = doc.getString("assigneeId"),
        assigneeName = doc.str("assigneeName"),
        stars = (doc.getLong("stars") ?: 1L).toInt(),
        doneBy = doc.getString("doneBy"),
    )
}
