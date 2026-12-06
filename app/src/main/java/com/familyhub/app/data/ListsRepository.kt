package com.familyhub.app.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A list together with its items, for overviews and progress bars. */
data class ListWithItems(val list: FamilyList, val items: List<ListItem>) {
    val doneCount: Int get() = items.count { it.done }
    val progress: Float get() = if (items.isEmpty()) 0f else doneCount.toFloat() / items.size
}

class ListsRepository {
    private val db get() = Supa.client

    private suspend fun lists(fid: String): List<FamilyList> =
        db.from("lists").select {
            filter { eq("family_id", fid) }
            order("created_at", Order.ASCENDING)
        }.decodeList<ListRow>().map(::toFamilyList)

    private suspend fun items(column: String, value: String): List<ItemRow> =
        db.from("list_items").select {
            filter { eq(column, value) }
            order("created_at", Order.ASCENDING)
        }.decodeList<ItemRow>()

    fun observeLists(fid: String): Flow<List<FamilyList>> = live(Watch("lists", "family_id", fid)) { lists(fid) }

    fun observeList(fid: String, listId: String): Flow<FamilyList?> = live(Watch("lists", "id", listId)) {
        db.from("lists").select { filter { eq("id", listId) } }.decodeSingleOrNull<ListRow>()?.let(::toFamilyList)
    }

    fun observeItems(fid: String, listId: String): Flow<List<ListItem>> =
        live(Watch("list_items", "list_id", listId)) { items("list_id", listId).map(::toListItem) }

    /** Every list with its items. */
    fun observeAllLists(fid: String): Flow<List<ListWithItems>> =
        live(Watch("lists", "family_id", fid), Watch("list_items", "family_id", fid)) {
            val byList = items("family_id", fid).groupBy { it.listId }
            lists(fid).map { list -> ListWithItems(list, byList[list.id].orEmpty().map(::toListItem)) }
        }

    /** The family's first shopping list, made if there isn't one yet. */
    suspend fun shoppingListId(fid: String): String = friendly {
        db.from("lists").select {
            filter {
                eq("family_id", fid)
                eq("type", ListType.SHOPPING.name)
            }
            order("created_at", Order.ASCENDING)
            limit(1)
        }.decodeList<ListRow>().firstOrNull()?.id
            ?: db.from("lists").insert(buildJsonObject {
                put("family_id", fid)
                put("name", "Shopping")
                put("type", ListType.SHOPPING.name)
                put("emoji", "🛒")
            }) { select() }.decodeSingle<IdRow>().id
    }

    suspend fun addList(fid: String, name: String, type: ListType, emoji: String) = friendly {
        db.from("lists").insert(buildJsonObject {
            put("family_id", fid)
            put("name", name.trim())
            put("type", type.name)
            put("emoji", emoji)
            put("created_at", System.currentTimeMillis())
        })
    }

    /** Deletes the list; its items go with it. */
    suspend fun deleteList(fid: String, listId: String) = friendly {
        db.from("lists").delete { filter { eq("id", listId) } }
    }

    suspend fun addItem(fid: String, listId: String, me: UserProfile, text: String) = friendly {
        db.from("list_items").insert(buildJsonObject {
            put("list_id", listId)
            put("family_id", fid)
            put("text", text.trim())
            put("created_by", me.uid)
            put("created_by_name", me.name)
            put("created_at", System.currentTimeMillis())
        })
    }

    /**
     * Ticks an item off (the person ticking it earns its stars) or back on
     * (whoever ticked it loses them again). The database does both at once.
     */
    suspend fun setDone(fid: String, listId: String, item: ListItem, done: Boolean, me: UserProfile) = friendly {
        db.postgrest.rpc("set_item_done", buildJsonObject {
            put("p_item", item.id)
            put("p_done", done)
        })
    }

    /** Pass null to unassign. */
    suspend fun assign(fid: String, listId: String, itemId: String, member: Member?, me: UserProfile) = friendly {
        db.from("list_items").update(buildJsonObject {
            if (member == null) put("assignee_id", JsonNull) else put("assignee_id", member.uid)
            put("assignee_name", member?.name.orEmpty())
            put("assigned_by", me.uid)
            put("assigned_by_name", me.name)
            put("assigned_at", System.currentTimeMillis())
        }) { filter { eq("id", itemId) } }
    }

    /** Open items assigned to [uid] across all lists, as (list name, item). For background work. */
    suspend fun getOpenItemsFor(fid: String, uid: String): List<Pair<String, ListItem>> {
        val names = lists(fid).associate { it.id to it.name }
        return db.from("list_items").select {
            filter {
                eq("family_id", fid)
                eq("assignee_id", uid)
                eq("done", false)
            }
        }.decodeList<ItemRow>().map { names[it.listId].orEmpty() to toListItem(it) }
    }

    suspend fun deleteItem(fid: String, listId: String, itemId: String) = friendly {
        db.from("list_items").delete { filter { eq("id", itemId) } }
    }

    /** Puts a deleted item back with its original id (for Undo). */
    suspend fun restoreItem(fid: String, listId: String, item: ListItem) = friendly {
        db.from("list_items").insert(buildJsonObject {
            put("id", item.id)
            put("list_id", listId)
            put("family_id", fid)
            put("text", item.text)
            put("done", item.done)
            put("created_by_name", item.createdByName)
            put("created_at", item.createdAt)
            if (item.assigneeId != null) put("assignee_id", item.assigneeId)
            put("assignee_name", item.assigneeName)
            put("stars", item.stars)
            if (item.doneBy != null) put("done_by", item.doneBy)
        })
    }

    suspend fun clearCompleted(fid: String, listId: String) = friendly {
        db.from("list_items").delete {
            filter {
                eq("list_id", listId)
                eq("done", true)
            }
        }
    }

    private fun toFamilyList(r: ListRow) = FamilyList(
        id = r.id,
        name = r.name,
        type = ListType.from(r.type),
        createdAt = r.createdAt,
        emoji = r.emoji,
    )

    private fun toListItem(r: ItemRow) = ListItem(
        id = r.id,
        text = r.text,
        done = r.done,
        createdByName = r.createdByName,
        createdAt = r.createdAt,
        assigneeId = r.assigneeId,
        assigneeName = r.assigneeName,
        stars = r.stars,
        doneBy = r.doneBy,
    )
}
