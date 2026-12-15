package com.familyhub.app.ui.calls

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.familyhub.app.calls.CallApp
import com.familyhub.app.calls.CallLinks
import com.familyhub.app.data.Family
import com.familyhub.app.data.Member
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.ui.components.ErrorText
import kotlinx.coroutines.launch

/** Opens a call link in its app (Messenger, WhatsApp, Meet…), or the browser if the app isn't installed. */
fun openCallLink(context: Context, link: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "No app on this phone can open the call", Toast.LENGTH_LONG).show()
    }
}

/** Starts a Messenger chat with [member]; their video button starts the call. */
fun callOnMessenger(context: Context, member: Member) {
    openCallLink(context, CallLinks.messengerLink(member.messenger))
}

/** "Call on Messenger", "Call on Zoom", or just "Video call" for links we don't recognise. */
fun callLabel(link: String): String = when (val app = CallLinks.appFor(link)) {
    CallApp.OTHER -> "Video call"
    else -> "Call on ${app.label}"
}

/**
 * The 📹 button for a screen's top bar. Opens the family call; if there isn't one yet,
 * a parent is asked to add it and everyone else is told who can.
 */
@Composable
fun FamilyCallButton(family: Family, isParent: Boolean) {
    val context = LocalContext.current
    var settingUp by remember { mutableStateOf(false) }
    IconButton(onClick = {
        if (family.callLink.isNotEmpty()) openCallLink(context, family.callLink) else settingUp = true
    }) {
        Text("📹", fontSize = 22.sp)
    }
    if (settingUp) {
        if (isParent) {
            CallLinkDialog(current = "", onDismiss = { settingUp = false })
        } else {
            AlertDialog(
                onDismissRequest = { settingUp = false },
                title = { Text("📹 No family call yet") },
                text = { Text("Ask a parent to add one under Family → Video calls. Then everyone can join with one tap.") },
                confirmButton = { TextButton(onClick = { settingUp = false }) { Text("OK") } },
            )
        }
    }
}

/** Parents paste the family's call link: a Messenger group, WhatsApp, Meet or Zoom link. */
@Composable
fun CallLinkDialog(current: String, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(current) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📹 Family video call") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Paste the link to a call or group chat your family already uses. " +
                        "Everyone's 📹 button will open it.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Messenger: make a group chat with the family, tap its name, then Invite link → Copy.\n" +
                        "WhatsApp, Google Meet or Zoom links work too.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; error = null },
                    label = { Text("Link, e.g. https://m.me/j/…") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                val link = CallLinks.cleanLink(text)
                if (link == null) {
                    error = "That doesn't look like a link. It should start with https://"
                    return@TextButton
                }
                saving = true
                scope.launch {
                    runCatching { ServiceLocator.familyRepository.setCallLink(link) }
                        .onSuccess { onDismiss() }
                        .onFailure { error = it.message ?: "Couldn't save the link"; saving = false }
                }
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (current.isNotEmpty()) {
                    TextButton(enabled = !saving, onClick = {
                        saving = true
                        scope.launch {
                            runCatching { ServiceLocator.familyRepository.setCallLink("") }
                                .onSuccess { onDismiss() }
                                .onFailure { error = it.message ?: "Couldn't remove the link"; saving = false }
                        }
                    }) { Text("Remove") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** Each person adds their own Messenger username, so the family can video call them. */
@Composable
fun MessengerNameDialog(current: String, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(current) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("💬 My Messenger") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Add your Messenger username so your family can video call you with one tap. " +
                        "Only your family sees it.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Find it in Messenger: tap your picture, and it's under your name. " +
                        "Pasting your profile link works too.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; error = null },
                    label = { Text("Username, e.g. ana.garcia") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                val name = CallLinks.cleanMessengerName(text)
                if (name == null) {
                    error = "Usernames have only letters, numbers and dots"
                    return@TextButton
                }
                saving = true
                scope.launch {
                    runCatching { ServiceLocator.familyRepository.setMyMessenger(name) }
                        .onSuccess { onDismiss() }
                        .onFailure { error = it.message ?: "Couldn't save your username"; saving = false }
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Family tab: the family call link (parents edit it) and my own Messenger username. */
@Composable
fun VideoCallsCard(family: Family, me: Member?, isParent: Boolean) {
    val context = LocalContext.current
    var editingLink by remember { mutableStateOf(false) }
    var editingMessenger by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("📹", style = MaterialTheme.typography.titleLarge)
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text("Video calls", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            family.callLink.isNotEmpty() -> "Family call: ${CallLinks.appFor(family.callLink).label}"
                            isParent -> "Add your family's Messenger group (or WhatsApp, Meet, Zoom) link"
                            else -> "No family call yet. A parent can add one."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (family.callLink.isNotEmpty()) {
                    TextButton(onClick = { openCallLink(context, family.callLink) }) { Text(callLabel(family.callLink)) }
                }
                if (isParent) {
                    TextButton(onClick = { editingLink = true }) {
                        Text(if (family.callLink.isEmpty()) "Add family call" else "Change")
                    }
                }
            }
            if (me != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (me.messenger.isEmpty()) "Your Messenger: not added" else "Your Messenger: ${me.messenger}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { editingMessenger = true }) {
                        Text(if (me.messenger.isEmpty()) "Add" else "Change")
                    }
                }
            }
        }
    }
    if (editingLink) CallLinkDialog(current = family.callLink, onDismiss = { editingLink = false })
    if (editingMessenger && me != null) MessengerNameDialog(current = me.messenger, onDismiss = { editingMessenger = false })
}
