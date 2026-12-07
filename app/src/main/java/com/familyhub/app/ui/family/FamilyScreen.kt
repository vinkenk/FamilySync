package com.familyhub.app.ui.family

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.Emojis
import com.familyhub.app.data.Family
import com.familyhub.app.data.Member
import com.familyhub.app.data.Reward
import com.familyhub.app.data.Role
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.notifications.NotificationSetup
import com.familyhub.app.security.AppLock
import com.familyhub.app.ui.calls.VideoCallsCard
import com.familyhub.app.ui.calls.callOnMessenger
import com.familyhub.app.ui.components.Avatar
import com.familyhub.app.ui.components.EmojiPicker
import com.familyhub.app.ui.components.Labeled
import com.familyhub.app.ui.components.RolePicker
import com.familyhub.app.ui.components.ScreenScaffold
import com.familyhub.app.ui.components.StarPill
import com.familyhub.app.ui.look.ThemePickerDialog
import com.familyhub.app.ui.theme.ThemeStore
import com.familyhub.app.voice.Speaker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FamilyViewModel(private val familyId: String) : ViewModel() {
    private val repo = ServiceLocator.familyRepository

    val members: StateFlow<List<Member>> = repo.members(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val rewards: StateFlow<List<Reward>> = repo.observeRewards(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateProfile(uid: String, name: String, role: Role, emoji: String) {
        viewModelScope.launch { runCatching { repo.updateMyProfile(familyId, uid, name, role, emoji) } }
    }

    fun addReward(title: String, emoji: String, cost: Int) {
        viewModelScope.launch { runCatching { repo.addReward(familyId, title, emoji, cost) } }
    }

    fun deleteReward(reward: Reward) {
        viewModelScope.launch { runCatching { repo.deleteReward(familyId, reward.id) } }
    }

    fun leave(uid: String) {
        viewModelScope.launch { runCatching { repo.leaveFamily(familyId, uid) } }
    }
}

@Composable
fun FamilyScreen(profile: UserProfile, family: Family, onOpenNotifications: () -> Unit, onOpenFriends: () -> Unit) {
    val vm: FamilyViewModel = viewModel { FamilyViewModel(family.id) }
    val members by vm.members.collectAsStateWithLifecycle()
    val rewards by vm.rewards.collectAsStateWithLifecycle()
    val me = members.firstOrNull { it.uid == profile.uid }
    val isParent = me?.role == Role.PARENT
    var addingReward by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    ScreenScaffold(
        title = family.name,
        actions = {
            IconButton(onClick = { scope.launch { NotificationSetup.signOut(context) } }) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("Invite code", style = MaterialTheme.typography.labelLarge)
                        Text(
                            family.inviteCode,
                            style = MaterialTheme.typography.displaySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                        Text(
                            "Family members install FamilySync, choose Join, and enter this code.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row {
                            TextButton(onClick = { clipboard.setText(AnnotatedString(family.inviteCode)) }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Copy")
                            }
                            TextButton(onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "Join our family \"${family.name}\" on FamilySync with invite code ${family.inviteCode}",
                                    )
                                }
                                context.startActivity(Intent.createChooser(send, "Share invite code"))
                            }) {
                                Icon(Icons.Filled.Share, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Share")
                            }
                        }
                    }
                }
            }
            item { Text("Members (${members.size})", style = MaterialTheme.typography.titleMedium) }
            items(members, key = { it.uid }) { member ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(member.name, member.colorIndex, size = 48.dp, emoji = member.emoji)
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(
                            member.name + if (member.uid == profile.uid) " (you)" else "",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        val owner = if (member.uid == family.ownerId) " · Created this family" else ""
                        Text(
                            member.role.label + owner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StarPill(member.stars)
                    if (member.uid != profile.uid && member.messenger.isNotEmpty()) {
                        IconButton(onClick = { callOnMessenger(context, member) }) {
                            Text("📹", fontSize = 20.sp, modifier = Modifier.semantics { contentDescription = "Video call ${member.name} on Messenger" })
                        }
                    }
                    if (member.uid == profile.uid) {
                        IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, contentDescription = "Edit my profile") }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    Text("🎁 Rewards", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (isParent) TextButton(onClick = { addingReward = true }) { Text("+ Add reward") }
                }
            }
            if (rewards.isEmpty()) {
                item {
                    Text(
                        if (isParent) "Add rewards the kids can swap their stars for, like 🍦 ice cream or 🎮 extra game time."
                        else "No rewards yet. Ask a parent to add some!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(rewards, key = { "reward-" + it.id }) { reward ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(reward.emoji, fontSize = 32.sp)
                    Text(reward.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    Text("⭐ ${reward.cost}", style = MaterialTheme.typography.labelLarge)
                    if (isParent) {
                        IconButton(onClick = { vm.deleteReward(reward) }) { Icon(Icons.Filled.Delete, contentDescription = "Remove reward") }
                    }
                }
            }
            item {
                Card(onClick = onOpenFriends, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("🤝", style = MaterialTheme.typography.titleLarge)
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            Text("Friend families", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Link with other families to see when they're away",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                Card(onClick = onOpenNotifications, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            Text("Notifications", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Event reminders, morning summary and family alerts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item { VideoCallsCard(family, me, isParent) }
            item { MyLookCard(profile) }
            item { QuickUnlockCard() }
            item {
                OutlinedButton(onClick = { confirmLeave = true }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    Text("Leave family")
                }
            }
            item { DeleteAccountButton(Modifier.fillMaxWidth()) }
        }
    }

    if (editing && me != null) {
        var name by remember { mutableStateOf(me.name) }
        var role by remember { mutableStateOf(me.role) }
        var emoji by remember { mutableStateOf(me.emoji.ifEmpty { Emojis.avatars.first() }) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("My profile") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    Text(emoji, fontSize = 56.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    RolePicker(selected = role, onSelect = { role = it })
                    Labeled("Pick your animal") { EmojiPicker(Emojis.avatars, emoji, onSelect = { emoji = it }, size = 40.dp) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.updateProfile(profile.uid, name, role, emoji); editing = false },
                    enabled = name.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } },
        )
    }
    if (addingReward) {
        var title by remember { mutableStateOf("") }
        var emoji by remember { mutableStateOf(Emojis.rewards.first()) }
        var cost by remember { mutableFloatStateOf(10f) }
        AlertDialog(
            onDismissRequest = { addingReward = false },
            title = { Text("$emoji New reward") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Reward (e.g. Ice cream trip)") },
                        singleLine = true,
                    )
                    Labeled("Picture") { EmojiPicker(Emojis.rewards, emoji, onSelect = { emoji = it }, size = 40.dp) }
                    Labeled("Costs ⭐ ${cost.toInt()}") {
                        Slider(value = cost, onValueChange = { cost = it }, valueRange = 1f..50f, steps = 48)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.addReward(title, emoji, cost.toInt()); addingReward = false },
                    enabled = title.isNotBlank(),
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { addingReward = false }) { Text("Cancel") } },
        )
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Leave ${family.name}?") },
            text = { Text("You'll stop seeing this family's calendar, lists and chat. You can rejoin later with the invite code.") },
            confirmButton = { TextButton(onClick = { vm.leave(profile.uid); confirmLeave = false }) { Text("Leave") } },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Cancel") } },
        )
    }
}

/** Turn face / fingerprint unlock on or off for this phone. */
@Composable
private fun QuickUnlockCard() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(AppLock.isEnabled(context)) }
    val availability = remember { AppLock.availability(context) }
    var error by remember { mutableStateOf<String?>(null) }
    Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🙂👆", style = MaterialTheme.typography.titleLarge)
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text("Face & fingerprint unlock", style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        error != null -> error!!
                        availability == AppLock.Availability.NOT_ENROLLED ->
                            "Set up a face, fingerprint or screen lock in your phone's settings first"
                        availability == AppLock.Availability.UNAVAILABLE ->
                            "This phone can't do face or fingerprint unlock"
                        else -> "Open the app with a glance or a touch"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = enabled,
                enabled = enabled || availability == AppLock.Availability.READY,
                onCheckedChange = { on ->
                    error = null
                    // Check it's really you before turning it on or off.
                    AppLock.prompt(
                        context,
                        if (on) "Turn on quick unlock" else "Turn off quick unlock",
                        onSuccess = {
                            AppLock.setEnabled(context, on)
                            AppLock.markOffered(context)
                            enabled = on
                        },
                        onError = { error = it },
                    )
                },
            )
        }
    }
}

/** Each person's own theme, and whether the app talks back. */
@Composable
private fun MyLookCard(profile: UserProfile) {
    val context = LocalContext.current
    val theme by ThemeStore.theme.collectAsState()
    var picking by remember { mutableStateOf(false) }
    var talkBack by remember { mutableStateOf(Speaker.isOn(context)) }
    Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable { picking = true }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(theme.emoji, style = MaterialTheme.typography.titleLarge)
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text("My theme: ${theme.label}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Tap to pick your own colours and pictures",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🔊", style = MaterialTheme.typography.titleLarge)
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text("Talk back", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "The app says \"Okay, I'm logging it!\" out loud",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = talkBack, onCheckedChange = {
                    talkBack = it
                    Speaker.setOn(context, it)
                    if (it) Speaker.say(context, "Hi! I'll talk back now.")
                })
            }
        }
    }
    if (picking) ThemePickerDialog(profile, onDismiss = { picking = false })
}
