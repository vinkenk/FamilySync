package com.familyhub.app.notifications

import com.familyhub.app.security.AppLock
import android.content.Context
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.ui.shared.asFamilyEvent
import kotlinx.coroutines.flow.combine

/** Starts and stops everything notification-related for the signed-in person. */
object NotificationSetup {

    /**
     * Call while the home screen is showing. Schedules background work (reminders,
     * morning summary, family alerts), then keeps event reminders in step with the
     * calendar (never returns).
     */
    suspend fun run(context: Context, familyId: String) {
        val app = context.applicationContext
        Notifier.ensureChannels(app)
        Reminders.startBackgroundSync(app)
        MorningSummary.schedule(app)
        FamilyAlerts.schedule(app)
        val now = System.currentTimeMillis()
        val end = Reminders.windowEnd()
        combine(
            ServiceLocator.calendarRepository.observeEvents(familyId, now, end),
            ServiceLocator.sharedEventsRepository.observeForFamily(familyId),
        ) { own, shared ->
            own + shared.filter { it.startMillis in now until end }.map { it.asFamilyEvent() }
        }.collect { Reminders.scheduleAll(app, it) }
    }

    /** Cancels this phone's reminders and alerts, then signs out. */
    suspend fun signOut(context: Context) {
        val app = context.applicationContext
        Reminders.cancelAll(app)
        MorningSummary.cancel(app)
        FamilyAlerts.cancel(app)
        ServiceLocator.authRepository.signOut()
    }

    /** Deletes the account for good, then clears this phone's reminders and alerts. */
    suspend fun deleteAccount(context: Context) {
        ServiceLocator.authRepository.deleteAccount()
        val app = context.applicationContext
        Reminders.cancelAll(app)
        MorningSummary.cancel(app)
        FamilyAlerts.cancel(app)
        AppLock.setEnabled(app, false)
    }
}
