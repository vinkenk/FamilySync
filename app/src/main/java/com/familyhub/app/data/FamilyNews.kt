package com.familyhub.app.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import java.time.Instant

/** What other people in the family did since [sinceMillis], for on-phone alerts. */
data class FamilyNews(
    val messages: List<Message>,
    val events: List<FamilyEvent>,
    /** (list name, item) added by someone else. */
    val listItems: List<Pair<String, ListItem>>,
    /** Jobs someone else gave me, with who gave them. */
    val assignedToMe: List<Pair<ListItem, String>>,
) {
    val isEmpty get() = messages.isEmpty() && events.isEmpty() && listItems.isEmpty() && assignedToMe.isEmpty()
}

suspend fun familyNewsSince(fid: String, uid: String, sinceMillis: Long): FamilyNews {
    val db = Supa.client
    val messages = db.from("messages").select {
        filter {
            eq("family_id", fid)
            gt("sent_at", sinceMillis)
            neq("sender_id", uid)
        }
        order("sent_at", Order.ASCENDING)
        limit(50)
    }.decodeList<MessageRow>().map { Message(it.id, it.text, it.senderId.orEmpty(), it.senderName, it.sentAt) }

    val events = db.from("events").select {
        filter {
            eq("family_id", fid)
            gt("created_at", Instant.ofEpochMilli(sinceMillis).toString())
            neq("created_by", uid)
        }
        order("start_millis", Order.ASCENDING)
        limit(20)
    }.decodeList<EventRow>().map {
        FamilyEvent(it.id, it.title, it.notes, it.startMillis, it.allDay, it.createdBy.orEmpty(), it.createdByName, it.emoji, it.endMillis)
    }

    val listNames = db.from("lists").select { filter { eq("family_id", fid) } }.decodeList<ListRow>().associate { it.id to it.name }
    fun item(r: ItemRow) = ListItem(r.id, r.text, r.done, r.createdByName, r.createdAt, r.assigneeId, r.assigneeName, r.stars, r.doneBy)

    val added = db.from("list_items").select {
        filter {
            eq("family_id", fid)
            gt("created_at", sinceMillis)
            neq("created_by", uid)
        }
        limit(50)
    }.decodeList<ItemRow>().map { listNames[it.listId].orEmpty() to item(it) }

    val assigned = db.from("list_items").select {
        filter {
            eq("assignee_id", uid)
            gt("assigned_at", sinceMillis)
            neq("assigned_by", uid)
            eq("done", false)
        }
        limit(20)
    }.decodeList<ItemRow>().map { item(it) to it.assignedByName }

    return FamilyNews(messages, events, added, assigned)
}
