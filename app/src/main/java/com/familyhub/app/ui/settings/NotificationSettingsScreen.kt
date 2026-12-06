package com.familyhub.app.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.notifications.MorningSummary
import com.familyhub.app.notifications.NotificationPrefs
import com.familyhub.app.notifications.Notifier
import com.familyhub.app.notifications.PushTokens
import com.familyhub.app.notifications.Reminders
import com.familyhub.app.ui.components.ScreenScaffold
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(familyId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { NotificationPrefs(context) }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Mirror prefs in Compose state so switches redraw.
    var reminders by remember { mutableStateOf(prefs.remindersEnabled) }
    var reminderMinutes by remember { mutableStateOf(prefs.reminderMinutes) }
    var summary by remember { mutableStateOf(prefs.summaryEnabled) }
    var summaryTime by remember { mutableStateOf(LocalTime.of(prefs.summaryHour, prefs.summaryMinute)) }
    var pushMessages by remember { mutableStateOf(prefs.pushMessages) }
    var pushEvents by remember { mutableStateOf(prefs.pushEvents) }
    var pushLists by remember { mutableStateOf(prefs.pushLists) }
    var pushAssigned by remember { mutableStateOf(prefs.pushAssigned) }
    var hide by remember { mutableStateOf(prefs.hideOnLockScreen) }
    var pickTime by remember { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(Notifier.canNotify(context)) }

    // Re-check permission when coming back from system settings.
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { allowed = Notifier.canNotify(context) }
    }

    fun refreshReminders() = scope.launch {
        runCatching {
            val events = ServiceLocator.calendarRepository.getEvents(familyId, System.currentTimeMillis(), Reminders.windowEnd())
            Reminders.scheduleAll(context, events)
        }
    }

    fun savePush() = scope.launch { runCatching { PushTokens.savePushChoices(prefs.pushChoices()) } }

    ScreenScaffold(
        title = "Notifications",
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            if (!allowed) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.NotificationsOff, contentDescription = null)
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text("Notifications are turned off for FamilySync on this phone.")
                            }
                            TextButton(onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                )
                            }) { Text("Turn on") }
                        }
                    }
                }
            }

            item { SectionTitle("Reminders on this phone") }
            item {
                SwitchRow("Event reminders", "Before each family event", reminders) {
                    reminders = it; prefs.remindersEnabled = it; refreshReminders()
                }
            }
            if (reminders) {
                item {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Text("Remind me before timed events", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NotificationPrefs.REMINDER_OPTIONS.forEach { (minutes, label) ->
                                FilterChip(
                                    selected = minutes == reminderMinutes,
                                    onClick = { reminderMinutes = minutes; prefs.reminderMinutes = minutes; refreshReminders() },
                                    label = { Text(label) },
                                )
                            }
                        }
                        Text(
                            "All-day events are reminded at 8:00 that morning.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                SwitchRow("Morning summary", "Today's events and your to-dos", summary) {
                    summary = it; prefs.summaryEnabled = it; MorningSummary.schedule(context, reset = true)
                }
            }
            if (summary) {
                item {
                    OutlinedButton(onClick = { pickTime = true }, modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text("Every day at " + summaryTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)))
                    }
                }
            }

            item { SectionTitle("Family alerts") }
            item {
                Text(
                    "Sent the moment something happens, even when the app is closed. " +
                        "These need push notifications set up for your family's Firebase project (see the README).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item { SwitchRow("New messages", null, pushMessages) { pushMessages = it; prefs.pushMessages = it; savePush() } }
            item { SwitchRow("New events", null, pushEvents) { pushEvents = it; prefs.pushEvents = it; savePush() } }
            item { SwitchRow("Items added to lists", null, pushLists) { pushLists = it; prefs.pushLists = it; savePush() } }
            item { SwitchRow("To-dos assigned to me", null, pushAssigned) { pushAssigned = it; prefs.pushAssigned = it; savePush() } }

            item { SectionTitle("Privacy") }
            item {
                SwitchRow("Hide details on lock screen", "Show only \"You have a new notification\"", hide) {
                    hide = it; prefs.hideOnLockScreen = it
                }
            }
        }
    }

    if (pickTime) {
        val state = rememberTimePickerState(initialHour = summaryTime.hour, initialMinute = summaryTime.minute)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    summaryTime = LocalTime.of(state.hour, state.minute)
                    prefs.summaryHour = state.hour
                    prefs.summaryMinute = state.minute
                    MorningSummary.schedule(context, reset = true)
                    pickTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp),
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = if (subtitle != null) { { Text(subtitle) } } else null,
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
    )
}
