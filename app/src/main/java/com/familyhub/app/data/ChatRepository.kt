package com.familyhub.app.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

class ChatRepository(private val db: FirebaseFirestore) {

    private fun messages(fid: String) = db.collection("families").document(fid).collection("messages")

    /** The latest messages, newest first. */
    fun observeMessages(fid: String, limit: Long = 200): Flow<List<Message>> =
        messages(fid).orderBy("sentAt", Query.Direction.DESCENDING).limit(limit).observe { doc ->
            Message(
                id = doc.id,
                text = doc.str("text"),
                senderId = doc.str("senderId"),
                senderName = doc.str("senderName"),
                sentAt = doc.long("sentAt"),
            )
        }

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

    suspend fun delete(fid: String, messageId: String) {
        messages(fid).document(messageId).delete().await()
    }
}
