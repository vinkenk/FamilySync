package com.familyhub.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.familyhub.app.data.Family
import com.familyhub.app.data.ListType
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.calendar.AddEventDialog
import com.familyhub.app.ui.calendar.saveNewEvent
import com.familyhub.app.ui.components.LocalCelebrate
import com.familyhub.app.ui.components.bouncy
import com.familyhub.app.ui.theme.LocalKidTheme
import com.familyhub.app.ui.voice.rememberVoiceAdd
import java.time.LocalDate
import kotlinx.coroutines.launch

/** The big round ➕ in the middle of the bottom bar. */
@Composable
fun QuickAddButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val press = remember { MutableInteractionSource() }
    Box(
        modifier
            .bouncy(press)
            .size(56.dp)
            .shadow(8.dp, CircleShape, ambientColor = MaterialTheme.colorScheme.primary, spotColor = MaterialTheme.colorScheme.primary)
            .clip(CircleShape)
            .background(LocalKidTheme.current.gradients[0])
            .clickable(interactionSource = press, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Add, contentDescription = "Add something", tint = Color.White, modifier = Modifier.size(32.dp))
    }
}

private enum class QuickAddStep { MENU, EVENT, LIST_ITEM }

/**
 * What the ➕ opens: add an event, add to a list, say it out loud, or write to the family.
 * Everything saves straight away, so you don't have to go to that tab first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddHost(
    open: Boolean,
    onClose: () -> Unit,
    profile: UserProfile,
    family: Family,
    onOpenChat: () -> Unit,
    onOpenLists: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val celebrate = LocalCelebrate.current
    val voice = rememberVoiceAdd(profile, family.id, family.name)
    var step by remember { mutableStateOf(QuickAddStep.MENU) }

    fun close() {
        step = QuickAddStep.MENU
        onClose()
    }

    if (open && step == QuickAddStep.MENU) {
        ModalBottomSheet(onDismissRequest = ::close) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("What would you like to add?", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickTile("📅", "Event", Modifier.weight(1f)) { step = QuickAddStep.EVENT }
                    QuickTile("🛒", "To a list", Modifier.weight(1f)) { step = QuickAddStep.LIST_ITEM }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickTile("🎤", "Say it", Modifier.weight(1f)) { close(); voice.listen() }
                    QuickTile("💬", "Message", Modifier.weight(1f)) { close(); onOpenChat() }
                }
            }
        }
    }
    if (open && step == QuickAddStep.EVENT) {
        AddEventDialog(
            initialDate = LocalDate.now(),
            onDismiss = ::close,
            onSave = { event ->
                scope.launch { runCatching { saveNewEvent(family.id, family.name, profile, event) } }
                celebrate("${event.emoji} Added!")
                close()
            },
        )
    }
    if (open && step == QuickAddStep.LIST_ITEM) {
        QuickListItemDialog(
            profile = profile,
            familyId = family.id,
            onDismiss = ::close,
            onAdded = { count, listName ->
                celebrate(if (count == 1) "🛒 Added to $listName!" else "🛒 $count things added to $listName!")
                close()
            },
            onOpenLists = { close(); onOpenLists() },
        )
    }
}

@Composable
private fun QuickTile(emoji: String, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = press,
        modifier = modifier.bouncy(press),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(emoji, fontSize = 36.sp)
            Text(label, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
    }
}

/** Pick a list, type one thing or several ("milk, eggs, bread"), done. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickListItemDialog(
    profile: UserProfile,
    familyId: String,
    onDismiss: () -> Unit,
    onAdded: (count: Int, listName: String) -> Unit,
    onOpenLists: () -> Unit,
) {
    val repo = ServiceLocator.listsRepository
    val lists by remember(familyId) { repo.observeAllLists(familyId) }.collectAsState(initial = null)
    var chosenId by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val all = lists.orEmpty().map { it.list }
    // Shopping lists first: that's what people add to most.
    val chosen = all.firstOrNull { it.id == chosenId } ?: all.firstOrNull { it.type == ListType.SHOPPING } ?: all.firstOrNull()
    val things = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🛒 Add to a list") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    lists == null -> Text("Loading your lists…")
                    all.isEmpty() -> Text("There are no lists yet. Make one in Jobs first, like 🛒 Shopping or 🧹 Chores.")
                    else -> {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            all.forEach { list ->
                                FilterChip(
                                    selected = list.id == chosen?.id,
                                    onClick = { chosenId = list.id },
                                    label = { Text("${list.displayEmoji} ${list.name}") },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it; error = null },
                            label = { Text("What? e.g. milk, eggs, bread") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        },
        confirmButton = {
            if (all.isEmpty() && lists != null) {
                TextButton(onClick = onOpenLists) { Text("Go to Jobs") }
            } else {
                TextButton(
                    enabled = chosen != null && things.isNotEmpty(),
                    onClick = {
                        val list = chosen ?: return@TextButton
                        scope.launch {
                            runCatching { things.forEach { repo.addItem(familyId, list.id, profile, it) } }
                                .onSuccess { onAdded(things.size, list.name) }
                                .onFailure { error = it.message ?: "Couldn't add that. Try again." }
                        }
                    },
                ) { Text("Add") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
