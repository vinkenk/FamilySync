package com.familyhub.app.ui.family

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.familyhub.app.notifications.NotificationSetup
import com.familyhub.app.ui.components.ErrorText
import kotlinx.coroutines.launch

/**
 * "Delete my account" with a confirmation that needs the word DELETE typed in, so it
 * can't happen by a stray tap.
 */
@Composable
fun DeleteAccountButton(modifier: Modifier = Modifier) {
    var asking by remember { mutableStateOf(false) }
    TextButton(onClick = { asking = true }, modifier = modifier) {
        Text("Delete my account", color = MaterialTheme.colorScheme.error)
    }
    if (asking) DeleteAccountDialog(onDismiss = { asking = false })
}

@Composable
private fun DeleteAccountDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var typed by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Delete your account?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "This can't be undone. Your sign-in, your profile, your stars and your chat messages " +
                        "are deleted. Events and list items you added stay with your family.",
                )
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    label = { Text("Type DELETE to confirm") },
                    singleLine = true,
                )
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = typed.trim() == "DELETE" && !busy,
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        runCatching { NotificationSetup.deleteAccount(context) }
                            .onFailure { error = it.localizedMessage ?: "Couldn't delete the account. Try again." }
                        busy = false
                    }
                },
            ) { Text("Delete for good", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") } },
    )
}
