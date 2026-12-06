package com.familyhub.app.ui.voice

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.calendar.AddEventDialog
import com.familyhub.app.ui.calendar.NewEvent
import com.familyhub.app.ui.calendar.saveNewEvent
import com.familyhub.app.ui.components.LocalCelebrate
import com.familyhub.app.ui.components.bouncy
import com.familyhub.app.voice.VoiceCommand
import com.familyhub.app.voice.VoiceParser
import com.familyhub.app.voice.Speaker
import com.familyhub.app.voice.VoiceReplies
import com.familyhub.app.ui.components.cheer
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Example sentences shown on the button and when something isn't understood. */
val VOICE_EXAMPLES = listOf(
    "I have a math test on March 11, log it",
    "Soccer practice tomorrow at 9",
    "Dentist next Tuesday at 3pm",
    "We need milk and eggs",
)

/** Listening, then checking what was heard before anything is saved. */
class VoiceAddState(val listen: () -> Unit)

/**
 * Hooks up speech-to-text and the "Is this right?" forms. Call [VoiceAddState.listen]
 * from any button. Uses the phone's own speech recognition: free, no account.
 */
@Composable
fun rememberVoiceAdd(
    profile: UserProfile,
    familyId: String,
    familyName: String,
    onEventAdded: (LocalDate) -> Unit = {},
): VoiceAddState {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val celebrate = LocalCelebrate.current
    var command by remember { mutableStateOf<VoiceCommand?>(null) }
    var noSpeech by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !heard.isNullOrBlank()) {
            val parsed = VoiceParser.parse(heard, LocalDate.now())
            command = parsed
            Speaker.say(context, VoiceReplies.heard(parsed, LocalDate.now()))
        }
    }
    val listen: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say it! e.g. \"${VOICE_EXAMPLES.first()}\"")
        try { launcher.launch(intent) } catch (e: ActivityNotFoundException) { noSpeech = true }
    }

    when (val c = command) {
        is VoiceCommand.Event -> AddEventDialog(
            initialDate = c.date,
            initial = NewEvent(
                title = c.title, notes = "", date = c.date, time = c.time,
                emoji = c.emoji, endDate = c.endDate, visibility = c.visibility,
            ),
            onDismiss = { command = null },
            onSave = { event ->
                command = null
                scope.launch {
                    runCatching { saveNewEvent(familyId, familyName, profile, event) }
                        .onSuccess {
                            val cheer = cheer()
                            celebrate("${event.emoji} Logged! $cheer")
                            Speaker.say(context, VoiceReplies.logged(cheer))
                            onEventAdded(event.date)
                        }
                }
            },
        )
        is VoiceCommand.Shopping -> AlertDialog(
            onDismissRequest = { command = null },
            icon = { Text("🛒", fontSize = 36.sp) },
            title = { Text("Add to the shopping list?") },
            text = { Text(c.items.joinToString("\n") { "• $it" }, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = {
                Button(onClick = {
                    command = null
                    scope.launch {
                        runCatching {
                            val repo = ServiceLocator.listsRepository
                            val listId = repo.shoppingListId(familyId)
                            c.items.forEach { repo.addItem(familyId, listId, profile, it) }
                        }.onSuccess {
                            celebrate("🛒 Added ${c.items.size}!")
                            Speaker.say(context, VoiceReplies.addedToShopping(c.items.size))
                        }
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { command = null }) { Text("Cancel") } },
        )
        is VoiceCommand.NotUnderstood -> AlertDialog(
            onDismissRequest = { command = null },
            icon = { Text("🤔", fontSize = 36.sp) },
            title = { Text("Hmm, I didn't get that") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("I heard: \"${c.heard}\"")
                    Text("Try something like:", style = MaterialTheme.typography.labelLarge)
                    VOICE_EXAMPLES.forEach { Text("🗣️ \"$it\"", style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = { Button(onClick = { command = null; listen() }) { Text("🎤 Try again") } },
            dismissButton = { TextButton(onClick = { command = null }) { Text("Cancel") } },
        )
        null -> Unit
    }
    if (noSpeech) {
        AlertDialog(
            onDismissRequest = { noSpeech = false },
            title = { Text("Voice isn't set up") },
            text = { Text("This phone has no speech recognition. Install or update the Google app, then try again.") },
            confirmButton = { TextButton(onClick = { noSpeech = false }) { Text("OK") } },
        )
    }
    return VoiceAddState(listen)
}

/** The big, bouncy "Say it!" button for the Today screen. */
@Composable
fun SayItButton(state: VoiceAddState, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = state.listen,
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth().height(64.dp).bouncy(interaction),
    ) {
        Column {
            Text("🎤  Say it!", style = MaterialTheme.typography.titleLarge)
            Text("\"${VOICE_EXAMPLES.first()}\"", style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A small 🎤 button that sits above the calendar's + button. */
@Composable
fun MicFab(state: VoiceAddState) {
    SmallFloatingActionButton(onClick = state.listen) { Text("🎤", fontSize = 20.sp) }
}
