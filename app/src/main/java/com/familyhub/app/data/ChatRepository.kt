package com.familyhub.app.data

import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class ChatRepository {
    private val db get() = Supa.client

    /** The latest messages, newest first. */
    fun observeMessages(fid: String, limit: Long = 200): Flow<List<Message>> = live(Watch("messages", "family_id", fid)) {
        db.from("messages").select {
            filter { eq("family_id", fid) }
            order("sent_at", Order.DESCENDING)
            limit(limit)
        }.decodeList<MessageRow>().map {
            Message(
                id = it.id,
                text = it.text,
                senderId = it.senderId.orEmpty(),
                senderName = it.senderName,
                sentAt = it.sentAt,
                reactions = it.reactions.filterValues { uids -> uids.isNotEmpty() },
            )
        }
    }

    suspend fun send(fid: String, me: UserProfile, text: String) = friendly {
        db.from("messages").insert(buildJsonObject {
            put("family_id", fid)
            put("text", text.trim())
            put("sender_id", me.uid)
            put("sender_name", me.name)
            put("sent_at", System.currentTimeMillis())
        })
    }

    /** Adds or removes the signed-in person's [emoji] reaction on a message. */
    suspend fun setReaction(fid: String, messageId: String, emoji: String, uid: String, reacted: Boolean) = friendly {
        db.postgrest.rpc("toggle_reaction", buildJsonObject {
            put("p_message", messageId)
            put("p_emoji", emoji)
            put("p_on", reacted)
        })
    }

    suspend fun delete(fid: String, messageId: String) = friendly {
        db.from("messages").delete { filter { eq("id", messageId) } }
    }
}
