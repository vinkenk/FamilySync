package com.familyhub.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.Constraints
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.familyhub.app.data.FamilyEvent
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.ui.shared.asFamilyEvent
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.concurrent.TimeUnit

/**
 * Event reminders scheduled on this phone with WorkManager. No server needed:
 * the phone schedules a reminder for each event in the next [WINDOW_DAYS] days,
 * whenever the app is open and every few hours in the background.
 */
object Reminders {
    private const val TAG = "event-reminder"
    private const val SYNC_WORK = "reminder-sync"
    const val WINDOW_DAYS = 14L
    private val ALL_DAY_REMINDER_TIME: LocalTime = LocalTime.of(8, 0)

    /** Replaces every scheduled reminder with one per upcoming event. */
    fun scheduleAll(context: Context, events: List<FamilyEvent>) {
        val wm = WorkManager.getInstance(context)
        wm.cancelAllWorkByTag(TAG)
        val prefs = NotificationPrefs(context)
        if (!prefs.remindersEnabled) return
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        events.forEach { event ->
            val remindAt = if (event.allDay) {
                Instant.ofEpochMilli(event.startMillis).atZone(zone).toLocalDate()
                    .atTime(ALL_DAY_REMINDER_TIME).atZone(zone).toInstant().toEpochMilli()
            } else {
                event.startMillis - prefs.reminderMinutes * 60_000L
            }
            if (remindAt <= now) return@forEach
            val request = OneTimeWorkRequestBuilder<EventReminderWorker>()
                .setInitialDelay(remindAt - now, TimeUnit.MILLISECONDS)
                .addTag(TAG)
                .setInputData(
                    workDataOf(
                        "id" to event.id,
                        "title" to event.title,
                        "start" to event.startMillis,
                        "allDay" to event.allDay,
                    ),
                )
                .build()
            wm.enqueueUniqueWork("event-${event.id}", ExistingWorkPolicy.REPLACE, request)
        }
    }

    /** Refreshes reminders every 6 hours, so events added while the app is closed still get one. */
    fun startBackgroundSync(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReminderSyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(SYNC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancelAll(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelAllWorkByTag(TAG)
        wm.cancelUniqueWork(SYNC_WORK)
    }

    fun windowEnd(): Long = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(WINDOW_DAYS)

    internal fun describe(startMillis: Long, allDay: Boolean): String {
        val start = Instant.ofEpochMilli(startMillis).atZone(ZoneId.systemDefault())
        return if (allDay) {
            "Today, all day"
        } else {
            "Starts at " + start.toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)) +
                if (start.toLocalDate() != java.time.LocalDate.now()) " on " +
                    start.toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) else ""
        }
    }
}

class EventReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!NotificationPrefs(applicationContext).remindersEnabled) return Result.success()
        val id = inputData.getString("id") ?: return Result.success()
        val title = inputData.getString("title") ?: return Result.success()
        Notifier.show(
            applicationContext,
            id = "event-$id".hashCode(),
            channel = Notifier.CHANNEL_REMINDERS,
            title = title,
            text = Reminders.describe(inputData.getLong("start", 0), inputData.getBoolean("allDay", false)),
        )
        return Result.success()
    }
}

class ReminderSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val fid = currentFamilyId() ?: return Result.success()
        return try {
            val now = System.currentTimeMillis()
            val end = Reminders.windowEnd()
            val events = ServiceLocator.calendarRepository.getEvents(fid, now, end)
            val shared = ServiceLocator.sharedEventsRepository.getForFamily(fid)
                .filter { it.startMillis in now until end }
                .map { it.asFamilyEvent() }
            Reminders.scheduleAll(applicationContext, events + shared)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}

/** The signed-in person's family, read directly for background work. */
internal suspend fun currentFamilyId(): String? {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null
    return runCatching {
        FirebaseFirestore.getInstance().collection("users").document(uid).get().await().getString("familyId")
    }.getOrNull()
}
