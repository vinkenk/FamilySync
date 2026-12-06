package com.familyhub.app.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.familyhub.app.notifications.NotificationSetup
import com.familyhub.app.security.AppLock
import com.familyhub.app.ui.components.FloatingEmojiBackground
import com.familyhub.app.ui.components.WigglyEmoji
import com.familyhub.app.ui.theme.FunGradients
import kotlinx.coroutines.launch

/** Shown over the app until you unlock with your face or fingerprint. */
@Composable
fun LockScreen(name: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var error by remember { mutableStateOf<String?>(null) }
    val unlock = {
        error = null
        AppLock.prompt(context, "Unlock FamilySync", onSuccess = AppLock::unlock, onError = { error = it })
    }
    // Ask straight away so opening the app is one glance or one touch.
    LaunchedEffect(Unit) { unlock() }

    Box(Modifier.fillMaxSize().background(FunGradients[0])) {
        FloatingEmojiBackground(listOf("🔐") + com.familyhub.app.ui.theme.LocalKidTheme.current.decorations.take(6))
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            WigglyEmoji("🔐", fontSize = 84)
            Spacer(Modifier.height(16.dp))
            Text(
                if (name.isBlank()) "Welcome back!" else "Welcome back, ${name.substringBefore(' ')}!",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Text(
                "Look at your phone or touch the fingerprint sensor",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = unlock,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = MaterialTheme.colorScheme.primary),
            ) { Text("🙂 👆  Unlock", style = MaterialTheme.typography.titleMedium) }
            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = Color.White, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = { scope.launch { NotificationSetup.signOut(context); AppLock.unlock() } }) {
                Text("Use email and password instead", color = Color.White)
            }
        }
    }
}

/** After a password sign-in, offer face / fingerprint unlock once per phone. */
@Composable
fun OfferBiometricUnlock() {
    val context = LocalContext.current
    var show by remember {
        mutableStateOf(
            !AppLock.isEnabled(context) && !AppLock.wasOffered(context) &&
                AppLock.availability(context) == AppLock.Availability.READY
        )
    }
    if (!show) return
    val close = { AppLock.markOffered(context); show = false }
    AlertDialog(
        onDismissRequest = close,
        icon = { Text("🙂👆", style = MaterialTheme.typography.headlineMedium) },
        title = { Text("Unlock with your face or finger?") },
        text = { Text("Next time, open FamilySync with your face or fingerprint instead of typing your password.") },
        confirmButton = {
            Button(onClick = {
                AppLock.prompt(context, "Turn on quick unlock", onSuccess = {
                    AppLock.setEnabled(context, true)
                    close()
                })
            }) { Text("Yes, turn on") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Not now") } },
    )
}
