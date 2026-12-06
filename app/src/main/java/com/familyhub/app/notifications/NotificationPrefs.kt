package com.familyhub.app.notifications

import android.content.Context

/**
 * Per-phone notification choices. The push choices are also copied to
 * users/{uid}.notify so the Cloud Functions skip people who turned an alert off.
 */
class NotificationPrefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("notifications", Context.MODE_PRIVATE)

    private fun bool(key: String, default: Boolean) = sp.getBoolean(key, default)
    private fun setBool(key: String, value: Boolean) = sp.edit().putBoolean(key, value).apply()
    private fun int(key: String, default: Int) = sp.getInt(key, default)
    private fun setInt(key: String, value: Int) = sp.edit().putInt(key, value).apply()

    // Reminders scheduled on this phone
    var remindersEnabled: Boolean get() = bool("reminders", true); set(v) = setBool("reminders", v)
    var reminderMinutes: Int get() = int("reminderMinutes", 60); set(v) = setInt("reminderMinutes", v)
    var summaryEnabled: Boolean get() = bool("summary", true); set(v) = setBool("summary", v)
    var summaryHour: Int get() = int("summaryHour", 7); set(v) = setInt("summaryHour", v)
    var summaryMinute: Int get() = int("summaryMinute", 30); set(v) = setInt("summaryMinute", v)

    // Family alerts sent by push
    var pushMessages: Boolean get() = bool("pushMessages", true); set(v) = setBool("pushMessages", v)
    var pushEvents: Boolean get() = bool("pushEvents", true); set(v) = setBool("pushEvents", v)
    var pushLists: Boolean get() = bool("pushLists", true); set(v) = setBool("pushLists", v)
    var pushAssigned: Boolean get() = bool("pushAssigned", true); set(v) = setBool("pushAssigned", v)

    // Privacy
    var hideOnLockScreen: Boolean get() = bool("hideOnLockScreen", false); set(v) = setBool("hideOnLockScreen", v)

    fun pushChoices(): Map<String, Boolean> = mapOf(
        "messages" to pushMessages,
        "events" to pushEvents,
        "lists" to pushLists,
        "assigned" to pushAssigned,
    )

    companion object {
        /** Reminder lead times offered in settings, in minutes. */
        val REMINDER_OPTIONS = listOf(10 to "10 min", 30 to "30 min", 60 to "1 hour", 1440 to "1 day")
    }
}
