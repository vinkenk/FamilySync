package com.familyhub.app.ui.family

import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.Family
import com.familyhub.app.data.Member
import com.familyhub.app.data.Role
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.notifications.NotificationSetup
import com.familyhub.app.ui.components.Avatar
import com.familyhub.app.ui.components.RolePicker
import com.familyhub.app.ui.components.ScreenScaffold
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FamilyViewModel(private val familyId: String) : ViewModel() {
    private val repo = ServiceLocator.familyRepository

    val members: StateFlow<List<Member>> = repo.members(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateProfile(uid: String, name: String, role: Role) {
        viewModelScope.launch { runCatching { repo.updateMyProfile(familyId, uid, name, role) } }
    }

    fun leave(uid: String) {
        viewModelScope.launch { runCatching { repo.leaveFamily(familyId, uid) } }
    }
}

@Composable
fun FamilyScreen(profile: UserProfile, family: Family, onOpenNotifications: () -> Unit) {
    val vm: FamilyViewModel = viewModel { FamilyViewModel(family.id) }
    val members by vm.members.collectAsStateWithLifecycle()
    val me = members.firstOrNull { it.uid == profile.uid }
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
                    Avatar(member.name, member.colorIndex)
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
                    if (member.uid == profile.uid) {
                        IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, contentDescription = "Edit my profile") }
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
            item {
                OutlinedButton(onClick = { confirmLeave = true }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    Text("Leave family")
                }
            }
        }
    }

    if (editing && me != null) {
        var name by remember { mutableStateOf(me.name) }
        var role by remember { mutableStateOf(me.role) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("My profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    RolePicker(selected = role, onSelect = { role = it })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.updateProfile(profile.uid, name, role); editing = false },
                    enabled = name.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } },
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
