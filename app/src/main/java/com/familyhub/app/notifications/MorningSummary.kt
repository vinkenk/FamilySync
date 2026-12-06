package com.familyhub.app.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.currentFamilyId
import com.familyhub.app.data.currentUserId
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.concurrent.TimeUnit

/** A daily "your day at a glance" notification at the time each person chooses. */
object MorningSummary {
    private const val WORK = "morning-summary"

    /** [reset] = true after the time setting changes; false just makes sure it is scheduled. */
    fun schedule(context: Context, reset: Boolean = false) {
        val wm = WorkManager.getInstance(context)
        val prefs = NotificationPrefs(context)
        if (!prefs.summaryEnabled) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(prefs.summaryHour, prefs.summaryMinute)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val request = PeriodicWorkRequestBuilder<MorningSummaryWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork(
            WORK,
            if (reset) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun cancel(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(WORK)
}

class MorningSummaryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!NotificationPrefs(applicationContext).summaryEnabled) return Result.success()
        val uid = currentUserId() ?: return Result.success()
        val fid = currentFamilyId() ?: return Result.success()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        return try {
            val events = ServiceLocator.calendarRepository.getEvents(
                fid,
                today.atStartOfDay(zone).toInstant().toEpochMilli(),
                today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            )
            val todos = ServiceLocator.listsRepository.getOpenItemsFor(fid, uid)
            if (events.isEmpty() && todos.isEmpty()) return Result.success()

            val lines = buildList {
                events.take(4).forEach { e ->
                    val time = if (e.allDay) "All day" else Instant.ofEpochMilli(e.startMillis).atZone(zone)
                        .toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
                    add("📅 $time  ${e.title}")
                }
                if (events.size > 4) add("📅 …and ${events.size - 4} more")
                todos.take(4).forEach { (_, item) -> add("✅ ${item.text}") }
                if (todos.size > 4) add("✅ …and ${todos.size - 4} more")
            }
            val title = buildList {
                if (events.isNotEmpty()) add("${events.size} event${if (events.size == 1) "" else "s"}")
                if (todos.isNotEmpty()) add("${todos.size} to-do${if (todos.size == 1) "" else "s"} for you")
            }.joinToString(" · ", prefix = "Today: ")
            Notifier.show(applicationContext, id = 1, channel = Notifier.CHANNEL_SUMMARY, title = title, text = lines.joinToString("\n"))
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
