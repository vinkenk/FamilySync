package com.familyhub.app.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.familyhub.app.MainActivity
import com.familyhub.app.R

/** Creates the notification channels and shows notifications. */
object Notifier {
    const val CHANNEL_REMINDERS = "reminders"
    const val CHANNEL_SUMMARY = "summary"
    const val CHANNEL_FAMILY = "family"

    fun ensureChannels(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        listOf(
            NotificationChannelCompat.Builder(CHANNEL_REMINDERS, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName("Event reminders")
                .setDescription("Reminders before family events")
                .build(),
            NotificationChannelCompat.Builder(CHANNEL_SUMMARY, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName("Morning summary")
                .setDescription("Your day at a glance")
                .build(),
            NotificationChannelCompat.Builder(CHANNEL_FAMILY, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName("Family alerts")
                .setDescription("New messages, events and list changes from your family")
                .build(),
        ).forEach { manager.createNotificationChannel(it) }
    }

    fun canNotify(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    @SuppressLint("MissingPermission") // checked by canNotify()
    fun show(context: Context, id: Int, channel: String, title: String, text: String) {
        ensureChannels(context)
        if (!canNotify(context)) return

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val hide = NotificationPrefs(context).hideOnLockScreen
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(open)
            .setVisibility(if (hide) NotificationCompat.VISIBILITY_PRIVATE else NotificationCompat.VISIBILITY_PUBLIC)
        if (hide) {
            builder.setPublicVersion(
                NotificationCompat.Builder(context, channel)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("FamilySync")
                    .setContentText("You have a new notification")
                    .build(),
            )
        }
        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (e: SecurityException) {
            // Permission was revoked between the check and the call.
        }
    }
}
