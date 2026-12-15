package com.familyhub.app.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.Family
import com.familyhub.app.data.Member
import com.familyhub.app.data.Role
import com.familyhub.app.data.Message
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.calls.FamilyCallButton
import com.familyhub.app.ui.components.Avatar
import com.familyhub.app.ui.components.EmptyState
import com.familyhub.app.ui.components.ScreenScaffold
import com.familyhub.app.ui.components.bouncy
import com.familyhub.app.ui.components.colorIndexOf
import com.familyhub.app.ui.components.emojiOf
import com.familyhub.app.ui.theme.AvatarColors
import com.familyhub.app.data.Emojis
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val REACTIONS = listOf("❤️", "👍", "😂", "😮", "😢", "🎉")

class ChatViewModel(private val familyId: String) : ViewModel() {
    private val repo = ServiceLocator.chatRepository

    /** Newest first, to suit a reversed LazyColumn. */
    val messages: StateFlow<List<Message>?> = repo.observeMessages(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val members: StateFlow<List<Member>> = ServiceLocator.familyRepository.members(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun send(me: UserProfile, text: String) {
        viewModelScope.launch { runCatching { repo.send(familyId, me, text) } }
    }

    /** Toggles [uid]'s [emoji] on [message]. */
    fun react(message: Message, emoji: String, uid: String) {
        val reacted = uid !in message.reactions[emoji].orEmpty()
        viewModelScope.launch { runCatching { repo.setReaction(familyId, message.id, emoji, uid, reacted) } }
    }

    fun delete(message: Message) {
        viewModelScope.launch { runCatching { repo.delete(familyId, message.id) } }
    }
}

private fun formatSentAt(millis: Long): String {
    val dateTime = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val time = dateTime.toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    return if (dateTime.toLocalDate() == LocalDate.now()) time
    else dateTime.toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)) + " " + time
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(profile: UserProfile, family: Family) {
    val familyId = family.id
    val vm: ChatViewModel = viewModel { ChatViewModel(familyId) }
    val messages by vm.messages.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf("") }
    var actionsFor by remember { mutableStateOf<Message?>(null) }
    val haptics = LocalHapticFeedback.current

    val isParent = members.firstOrNull { it.uid == profile.uid }?.role == Role.PARENT

    ScreenScaffold(
        title = "💬 Family chat",
        actions = { FamilyCallButton(family, isParent) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            val current = messages
            Box(Modifier.weight(1f)) {
                if (current != null && current.isEmpty()) {
                    EmptyState("Say hello to your family! Double-tap a message to ❤️ it, long-press for more.")
                } else {
                    LazyColumn(
                        reverseLayout = true,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(current.orEmpty(), key = { it.id }) { message ->
                            MessageBubble(
                                message = message,
                                myUid = profile.uid,
                                colorIndex = members.colorIndexOf(message.senderId),
                                avatarEmoji = members.emojiOf(message.senderId),
                                onDoubleTap = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    vm.react(message, REACTIONS.first(), profile.uid)
                                },
                                onLongPress = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    actionsFor = message
                                },
                                onReactionClick = { emoji -> vm.react(message, emoji, profile.uid) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
            // Tap a sticker to send it straight away.
            LazyRow(
                contentPadding = PaddingValues(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(Emojis.stickers) { sticker ->
                    val press = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .bouncy(press)
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(interactionSource = press, indication = null) { vm.send(profile, sticker) },
                        contentAlignment = Alignment.Center,
                    ) { Text(sticker, fontSize = 24.sp) }
                }
            }
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Message") },
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        vm.send(profile, draft)
                        draft = ""
                    },
                    enabled = draft.isNotBlank(),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }

    actionsFor?.let { message ->
        ModalBottomSheet(onDismissRequest = { actionsFor = null }) {
            Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    REACTIONS.forEach { emoji ->
                        TextButton(onClick = {
                            vm.react(message, emoji, profile.uid)
                            actionsFor = null
                        }) { Text(emoji, fontSize = 28.sp) }
                    }
                }
                if (message.senderId == profile.uid) {
                    ListItem(
                        headlineContent = { Text("Delete message") },
                        leadingContent = { Icon(Icons.Filled.Delete, contentDescription = null) },
                        modifier = Modifier.clickable {
                            vm.delete(message)
                            actionsFor = null
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: Message,
    myUid: String,
    colorIndex: Int,
    avatarEmoji: String,
    onDoubleTap: () -> Unit,
    onLongPress: () -> Unit,
    onReactionClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mine = message.senderId == myUid
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!mine) {
            Avatar(message.senderName, colorIndex, size = 36.dp, emoji = avatarEmoji)
            Spacer(Modifier.size(8.dp))
        }
        Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
            if (!mine) {
                Text(
                    message.senderName,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                    modifier = Modifier.padding(start = 8.dp, bottom = 2.dp),
                )
            }
            if (isOnlyEmoji(message.text)) {
                // Emoji-only messages show big, without a bubble.
                Text(
                    message.text,
                    fontSize = 44.sp,
                    modifier = Modifier.combinedClickable(onClick = {}, onDoubleClick = onDoubleTap, onLongClick = onLongPress),
                )
            } else Surface(
                color = if (mine) colors.primaryContainer else AvatarColors[Math.floorMod(colorIndex, AvatarColors.size)].copy(alpha = 0.18f),
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (mine) 16.dp else 4.dp,
                    bottomEnd = if (mine) 4.dp else 16.dp,
                ),
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .combinedClickable(onClick = {}, onDoubleClick = onDoubleTap, onLongClick = onLongPress),
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(message.text, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        formatSentAt(message.sentAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }
            if (message.reactions.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                    message.reactions.forEach { (emoji, uids) ->
                        FilterChip(
                            selected = myUid in uids,
                            onClick = { onReactionClick(emoji) },
                            label = { Text("$emoji ${uids.size}") },
                        )
                    }
                }
            }
        }
    }
}
