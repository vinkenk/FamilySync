package com.familyhub.app.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.familyhub.app.data.currentFamilyId
import com.familyhub.app.data.currentUserId
import com.familyhub.app.data.familyNewsSince
import java.util.concurrent.TimeUnit

/**
 * Family alerts without a server: about every 15 minutes (Android's shortest
 * background interval) the phone checks for new messages, events, list items
 * and jobs from the rest of the family and shows a notification.
 */
object FamilyAlerts {
    private const val WORK = "family-alerts"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<FamilyAlertsWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(WORK)
}

class FamilyAlertsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        val prefs = NotificationPrefs(app)
        if (!prefs.pushMessages && !prefs.pushEvents && !prefs.pushLists && !prefs.pushAssigned) return Result.success()
        val uid = currentUserId() ?: return Result.success()
        val fid = currentFamilyId() ?: return Result.success()
        val seen = app.getSharedPreferences("alerts", Context.MODE_PRIVATE)
        val key = "since-$uid"
        val since = seen.getLong(key, 0L)
        val now = System.currentTimeMillis()
        // The first check only starts the clock, so nobody gets a pile of old news.
        if (since == 0L) {
            seen.edit().putLong(key, now).apply()
            return Result.success()
        }
        return try {
            val news = familyNewsSince(fid, uid, since)
            if (prefs.pushMessages && news.messages.isNotEmpty()) {
                val m = news.messages
                Notifier.show(
                    app, id = 2001, channel = Notifier.CHANNEL_FAMILY,
                    title = if (m.size == 1) "💬 ${m[0].senderName}" else "💬 ${m.size} new messages",
                    text = m.takeLast(4).joinToString("\n") { if (m.size == 1) it.text else "${it.senderName}: ${it.text}" },
                )
            }
            if (prefs.pushEvents) {
                news.events.forEach { e ->
                    Notifier.show(
                        app, id = e.id.hashCode(), channel = Notifier.CHANNEL_FAMILY,
                        title = "${e.emoji} New event: ${e.title}",
                        text = Reminders.describe(e.startMillis, e.allDay) + " · added by ${e.createdByName}",
                    )
                }
            }
            if (prefs.pushLists && news.listItems.isNotEmpty()) {
                val items = news.listItems
                Notifier.show(
                    app, id = 2003, channel = Notifier.CHANNEL_FAMILY,
                    title = if (items.size == 1) "🛒 Added to ${items[0].first}" else "🛒 ${items.size} things added to lists",
                    text = items.take(6).joinToString("\n") { (list, item) -> "${item.text} ($list)" },
                )
            }
            if (prefs.pushAssigned) {
                news.assignedToMe.forEach { (item, from) ->
                    Notifier.show(
                        app, id = item.id.hashCode(), channel = Notifier.CHANNEL_FAMILY,
                        title = "📝 New job for you",
                        text = "${item.text} (from $from) · +${item.stars} ⭐",
                    )
                }
            }
            seen.edit().putLong(key, now).apply()
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
