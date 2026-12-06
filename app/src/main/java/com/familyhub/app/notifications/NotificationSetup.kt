package com.familyhub.app.notifications

import android.content.Context
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.ui.shared.asFamilyEvent
import kotlinx.coroutines.flow.combine

/** Starts and stops everything notification-related for the signed-in person. */
object NotificationSetup {

    /**
     * Call while the home screen is showing. Schedules background work, registers
     * for push, then keeps event reminders in step with the calendar (never returns).
     */
    suspend fun run(context: Context, familyId: String) {
        val app = context.applicationContext
        Notifier.ensureChannels(app)
        Reminders.startBackgroundSync(app)
        MorningSummary.schedule(app)
        runCatching { PushTokens.register(NotificationPrefs(app).pushChoices()) }
        val now = System.currentTimeMillis()
        val end = Reminders.windowEnd()
        combine(
            ServiceLocator.calendarRepository.observeEvents(familyId, now, end),
            ServiceLocator.sharedEventsRepository.observeForFamily(familyId),
        ) { own, shared ->
            own + shared.filter { it.startMillis in now until end }.map { it.asFamilyEvent() }
        }.collect { Reminders.scheduleAll(app, it) }
    }

    /** Cancels this phone's reminders and push token, then signs out. */
    suspend fun signOut(context: Context) {
        val app = context.applicationContext
        Reminders.cancelAll(app)
        MorningSummary.cancel(app)
        runCatching { PushTokens.unregister() }
        ServiceLocator.authRepository.signOut()
    }
}
