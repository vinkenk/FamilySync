package com.familyhub.app.ui.shared

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.Attendee
import com.familyhub.app.data.Emojis
import com.familyhub.app.data.Family
import com.familyhub.app.data.Member
import com.familyhub.app.data.Message
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.SharedEvent
import com.familyhub.app.data.SharedItem
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.components.Avatar
import com.familyhub.app.ui.components.GradientBanner
import com.familyhub.app.ui.components.LocalCelebrate
import com.familyhub.app.ui.components.ScreenScaffold
import com.familyhub.app.ui.components.bouncy
import com.familyhub.app.ui.components.cheer
import com.familyhub.app.ui.theme.AvatarColors
import com.familyhub.app.ui.theme.FunGradients
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SharedEventViewModel(private val id: String, private val family: Family) : ViewModel() {
    private val repo = ServiceLocator.sharedEventsRepository

    val event: StateFlow<SharedEvent?> = repo.observe(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val attendees: StateFlow<List<Attendee>> = repo.observeAttendees(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val items: StateFlow<List<SharedItem>> = repo.observeItems(id)
        .map { all -> all.sortedWith(compareBy<SharedItem> { it.done }.thenBy { it.createdAt }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val messages: StateFlow<List<Message>> = repo.observeMessages(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val myMembers: StateFlow<List<Member>> = ServiceLocator.familyRepository.members(family.id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { runCatching { block() } }
    }

    fun setGoing(member: Member, going: Boolean) = launch { repo.setGoing(id, family, member, going) }
    fun addItem(me: UserProfile, text: String) = launch { repo.addItem(id, family, me, text) }
    fun toggle(item: SharedItem, me: UserProfile) = launch { repo.setDone(id, item, !item.done, family, me) }
    fun deleteItem(item: SharedItem) = launch { repo.deleteItem(id, item.id) }
    fun send(me: UserProfile, text: String) = launch { repo.send(id, family, me, text) }

    suspend fun leave() = runCatching { repo.leave(id, family.id) }.isSuccess
    suspend fun delete(e: SharedEvent) = runCatching { repo.delete(e) }.isSuccess
}

@Composable
fun SharedEventScreen(profile: UserProfile, family: Family, eventId: String, onBack: () -> Unit) {
    val vm: SharedEventViewModel = viewModel(key = "shared-$eventId") { SharedEventViewModel(eventId, family) }
    val event by vm.event.collectAsStateWithLifecycle()
    val attendees by vm.attendees.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val myMembers by vm.myMembers.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val celebrate = LocalCelebrate.current

    val e = event
    val isCreator = e?.createdByFamily == family.id
    val goingCount = attendees.count { it.going }

    ScreenScaffold(
        title = e?.let { "${it.emoji} ${it.title}" } ?: "",
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
        actions = {
            if (e != null) {
                IconButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Join our plan ${e.emoji} \"${e.title}\" (${e.dateRange()}) on FamilySync! " +
                                "Open Calendar → 🤝 Shared plans → Join with code: ${e.inviteCode}",
                        )
                    }
                    context.startActivity(Intent.createChooser(send, "Invite a family"))
                }) { Icon(Icons.Filled.Share, contentDescription = "Invite a family") }
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (isCreator) "Delete plan for everyone" else "Leave this plan") },
                            onClick = { menuOpen = false; confirmLeave = true },
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (e == null) return@ScreenScaffold
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            GradientBanner(FunGradients[3], emoji = e.emoji, modifier = Modifier.padding(16.dp)) {
                Column {
                    Text(e.dateRange(), style = MaterialTheme.typography.titleMedium, color = Color.White)
                    if (e.notes.isNotBlank()) Text(e.notes, color = Color.White.copy(alpha = 0.9f))
                    Text(
                        "🤝 " + e.familyIds.mapNotNull { e.familyNames[it] }.joinToString(" · "),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text("🙋 $goingCount going · code ${e.inviteCode}", color = Color.White.copy(alpha = 0.9f))
                }
            }
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("🙋 Going") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("🎒 Packing") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("💬 Chat") })
            }
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> GoingTab(e, family, myMembers, attendees, onSet = { m, going ->
                        vm.setGoing(m, going)
                        if (going) celebrate("🙋 ${m.name.substringBefore(' ')} is going!")
                    })
                    1 -> PackingTab(items, onAdd = { vm.addItem(profile, it) }, onToggle = { item ->
                        vm.toggle(item, profile)
                        if (!item.done) celebrate("+${item.stars} ⭐ ${cheer()}")
                    }, onDelete = vm::deleteItem)
                    else -> SharedChatTab(messages, profile.uid, onSend = { vm.send(profile, it) })
                }
            }
        }
    }

    if (confirmLeave && e != null) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(if (isCreator) "Delete \"${e.title}\"?" else "Leave \"${e.title}\"?") },
            text = {
                Text(
                    if (isCreator) "It will disappear for every family, with its list and chat."
                    else "It will disappear from your family's calendar. You can rejoin with the code ${e.inviteCode}.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmLeave = false
                    scope.launch {
                        val ok = if (isCreator) vm.delete(e) else vm.leave()
                        if (ok) onBack()
                    }
                }) { Text(if (isCreator) "Delete" else "Leave") }
            },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoingTab(
    event: SharedEvent,
    family: Family,
    myMembers: List<Member>,
    attendees: List<Attendee>,
    onSet: (Member, Boolean) -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Who from ${family.name} is coming?", style = MaterialTheme.typography.titleMedium) }
        items(myMembers, key = { it.uid }) { m ->
            val going = attendees.firstOrNull { it.uid == m.uid }?.going == true
            ListItem(
                leadingContent = { Avatar(m.name, m.colorIndex, size = 44.dp, emoji = m.emoji) },
                headlineContent = { Text(m.name, style = MaterialTheme.typography.titleMedium) },
                supportingContent = { Text(if (going) "Going 🎉" else "Not yet") },
                trailingContent = { Switch(checked = going, onCheckedChange = { onSet(m, it) }) },
            )
        }
        val others = event.familyIds.filter { it != family.id }
        if (others.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Text(
                        "📨 No other family yet. Tap the share button above to send them the code ${event.inviteCode}.",
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
        others.forEach { fid ->
            val going = attendees.filter { it.familyId == fid && it.going }
            item(key = "fam-$fid") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${event.familyNames[fid] ?: "Another family"} (${going.size} going)", style = MaterialTheme.typography.titleMedium)
                    if (going.isEmpty()) {
                        Text("They haven't said yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            going.forEach { a ->
                                AssistChip(
                                    onClick = {},
                                    label = { Text(a.name.substringBefore(' ')) },
                                    leadingIcon = { Avatar(a.name, a.colorIndex, size = 24.dp, emoji = a.emoji) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PackingTab(
    items: List<SharedItem>,
    onAdd: (String) -> Unit,
    onToggle: (SharedItem) -> Unit,
    onDelete: (SharedItem) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    fun submit() {
        text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach(onAdd)
        text = ""
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Bring… (sunscreen, BBQ, games)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { submit() }, enabled = text.isNotBlank()) { Icon(Icons.Filled.Add, contentDescription = "Add") }
        }
        if (items.isEmpty()) {
            Text(
                "🎒 Nothing on the list yet. What should everyone bring?",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        LazyColumn {
            items(items, key = { it.id }) { item ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).animateItem(), verticalAlignment = Alignment.CenterVertically) {
                    val press = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .padding(8.dp)
                            .bouncy(press)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (item.done) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(interactionSource = press, indication = null) { onToggle(item) },
                        contentAlignment = Alignment.Center,
                    ) { if (item.done) Text("✓", color = Color.White, fontSize = 20.sp) }
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.text,
                            style = MaterialTheme.typography.titleMedium,
                            textDecoration = if (item.done) TextDecoration.LineThrough else null,
                        )
                        Text(
                            "${item.createdByName} · ${item.familyName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onDelete(item) }) { Icon(Icons.Filled.Close, contentDescription = "Remove") }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun SharedChatTab(messages: List<Message>, myUid: String, onSend: (String) -> Unit) {
    var draft by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            reverseLayout = true,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (messages.isEmpty()) item { Text("👋 Say hi to everyone coming!", modifier = Modifier.padding(8.dp)) }
            items(messages, key = { it.id }) { m ->
                val mine = m.senderId == myUid
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                    if (!mine) {
                        Text(
                            "${m.senderName.substringBefore(' ')} · ${m.familyName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Surface(
                        color = if (mine) MaterialTheme.colorScheme.primaryContainer
                        else AvatarColors[Math.floorMod(m.familyName.hashCode(), AvatarColors.size)].copy(alpha = 0.2f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.widthIn(max = 280.dp),
                    ) { Text(m.text, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
                }
            }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items(Emojis.stickers) { sticker ->
                TextButton(onClick = { onSend(sticker) }) { Text(sticker, fontSize = 22.sp) }
            }
        }
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Message everyone") },
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onSend(draft); draft = "" }, enabled = draft.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
    }
}
