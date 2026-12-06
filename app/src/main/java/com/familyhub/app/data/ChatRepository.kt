package com.familyhub.app.data

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class ChatRepository(private val db: FirebaseFirestore) {

    private fun messages(fid: String) = db.collection("families").document(fid).collection("messages")

    /** The latest messages, newest first. */
    fun observeMessages(fid: String, limit: Long = 200): Flow<List<Message>> =
        messages(fid).orderBy("sentAt", Query.Direction.DESCENDING).limit(limit).observe(::toMessage)

    suspend fun send(fid: String, me: UserProfile, text: String) {
        messages(fid).add(
            mapOf(
                "text" to text.trim(),
                "senderId" to me.uid,
                "senderName" to me.name,
                "sentAt" to System.currentTimeMillis(),
            ),
        ).await()
    }

    /** Adds or removes [uid]'s [emoji] reaction on a message. */
    suspend fun setReaction(fid: String, messageId: String, emoji: String, uid: String, reacted: Boolean) {
        val change = if (reacted) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid)
        // FieldPath, because an emoji is not a valid dotted field name.
        messages(fid).document(messageId).update(FieldPath.of("reactions", emoji), change).await()
    }

    suspend fun delete(fid: String, messageId: String) {
        messages(fid).document(messageId).delete().await()
    }

    private fun toMessage(doc: DocumentSnapshot): Message {
        val reactions = (doc.get("reactions") as? Map<*, *>).orEmpty()
            .mapNotNull { (emoji, uids) ->
                val list = (uids as? List<*>).orEmpty().filterIsInstance<String>()
                if (emoji is String && list.isNotEmpty()) emoji to list else null
            }
            .toMap()
        return Message(
            id = doc.id,
            text = doc.str("text"),
            senderId = doc.str("senderId"),
            senderName = doc.str("senderName"),
            sentAt = doc.long("sentAt"),
            reactions = reactions,
        )
    }
}
