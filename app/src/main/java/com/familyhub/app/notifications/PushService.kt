package com.familyhub.app.notifications

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Receives family alerts from the Cloud Functions (functions/index.js). They send
 * data-only messages, so the app decides how to show them (channel, lock-screen privacy).
 */
class PushService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        scope.launch { runCatching { PushTokens.save(token) } }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val prefs = NotificationPrefs(this)
        val allowed = when (data["type"]) {
            "message" -> prefs.pushMessages
            "event" -> prefs.pushEvents
            "list" -> prefs.pushLists
            "assigned" -> prefs.pushAssigned
            else -> true
        }
        if (!allowed) return
        var body = data["body"].orEmpty()
        val start = data["startMillis"]?.toLongOrNull()
        if (data["type"] == "event" && start != null) {
            body += " · " + Reminders.describe(start, data["allDay"] == "true").replace("Today, all day", "all day")
        }
        Notifier.show(
            this,
            id = (data["tag"] ?: message.messageId ?: body).hashCode(),
            channel = Notifier.CHANNEL_FAMILY,
            title = data["title"] ?: "FamilySync",
            text = body,
        )
    }
}

/** Keeps this phone's push token on users/{uid} so the Cloud Functions can reach it. */
object PushTokens {
    private val db get() = FirebaseFirestore.getInstance()

    suspend fun save(token: String, pushChoices: Map<String, Boolean>? = null) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val data = buildMap<String, Any> {
            put("fcmTokens", FieldValue.arrayUnion(token))
            if (pushChoices != null) put("notify", pushChoices)
        }
        db.collection("users").document(uid).set(data, SetOptions.merge()).await()
    }

    suspend fun register(pushChoices: Map<String, Boolean>) {
        save(FirebaseMessaging.getInstance().token.await(), pushChoices)
    }

    /** On sign-out: stop this phone getting the previous person's alerts. */
    suspend fun unregister() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val token = FirebaseMessaging.getInstance().token.await()
        db.collection("users").document(uid)
            .set(mapOf("fcmTokens" to FieldValue.arrayRemove(token)), SetOptions.merge())
            .await()
        FirebaseMessaging.getInstance().deleteToken().await()
    }

    suspend fun savePushChoices(pushChoices: Map<String, Boolean>) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        db.collection("users").document(uid).set(mapOf("notify" to pushChoices), SetOptions.merge()).await()
    }
}
