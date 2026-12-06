package com.familyhub.app.ui.friends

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.Family
import com.familyhub.app.data.FriendFamily
import com.familyhub.app.data.Member
import com.familyhub.app.data.Role
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.components.ErrorText
import com.familyhub.app.ui.components.LocalCelebrate
import com.familyhub.app.ui.components.ScreenScaffold
import com.familyhub.app.ui.components.WigglyEmoji
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FriendsViewModel(private val family: Family) : ViewModel() {
    private val repo = ServiceLocator.friendsRepository

    val friends: StateFlow<List<FriendFamily>?> = repo.observeFriends(family.id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val members: StateFlow<List<Member>> = ServiceLocator.familyRepository.members(family.id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _code = MutableStateFlow(family.friendCode)
    val code: StateFlow<String> = _code.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            try { block() } catch (e: Exception) { _error.value = e.message ?: "Something went wrong" }
            _busy.value = false
        }
    }

    fun showCode(me: UserProfile) = run { _code.value = repo.friendCode(family.copy(friendCode = _code.value), me) }
    fun newCode(me: UserProfile) = run { _code.value = repo.newFriendCode(family.copy(friendCode = _code.value), me) }
    fun link(code: String, onLinked: (String) -> Unit) = run { onLinked(repo.link(code, family)) }
    fun unlink(friend: FriendFamily) = run { repo.unlink(friend) }
}

/** Link with other families so you can see each other's "Away" and shared events. */
@Composable
fun FriendsScreen(profile: UserProfile, family: Family, onBack: () -> Unit) {
    val vm: FriendsViewModel = viewModel { FriendsViewModel(family) }
    val friends by vm.friends.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val code by vm.code.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val isParent = members.firstOrNull { it.uid == profile.uid }?.role == Role.PARENT
    val context = LocalContext.current
    val celebrate = LocalCelebrate.current
    var typed by remember { mutableStateOf("") }
    var toUnlink by remember { mutableStateOf<FriendFamily?>(null) }

    ScreenScaffold(
        title = "Friend families",
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    WigglyEmoji("🤝", fontSize = 56)
                    Text(
                        "Friend families see the events you mark 👀 \"Away\" or 🤝 \"Everything\". " +
                            "Events marked 🔒 \"Just us\" always stay private.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item { Text("Our friends", style = MaterialTheme.typography.titleMedium) }
            val list = friends
            if (list != null && list.isEmpty()) {
                item {
                    Text("No friend families yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(list.orEmpty(), key = { it.friendshipId }) { friend ->
                Card {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("🏡", fontSize = 30.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(friend.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (isParent) TextButton(onClick = { toUnlink = friend }) { Text("Unlink") }
                    }
                }
            }

            if (!isParent) {
                item {
                    Text(
                        "👪 Ask a parent to link or unlink friend families.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            } else {
                item { Text("Add a friend family", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("1️⃣ Give them our friend code", style = MaterialTheme.typography.titleSmall)
                            if (code.isEmpty()) {
                                Button(onClick = { vm.showCode(profile) }, enabled = !busy) { Text("Show our friend code") }
                            } else {
                                Text(code, fontSize = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "Let's be friend families on FamilySync! Go to Family → 🤝 Friend families " +
                                                    "and enter our friend code: $code",
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(send, "Send friend code"))
                                    }) { Text("Send") }
                                    OutlinedButton(onClick = { vm.newCode(profile) }, enabled = !busy) { Text("New code") }
                                }
                            }
                            Text(
                                "This is NOT the code for joining your family. It only lets another family see what you choose to share.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                item {
                    Card {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("2️⃣ Or type their friend code", style = MaterialTheme.typography.titleSmall)
                            OutlinedTextField(
                                value = typed,
                                onValueChange = { typed = it.uppercase().take(6) },
                                label = { Text("Friend code") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Button(
                                onClick = { vm.link(typed) { name -> typed = ""; celebrate("🤝 Friends with $name!") } },
                                enabled = typed.length == 6 && !busy,
                            ) { Text("Link families") }
                        }
                    }
                }
            }
            item { ErrorText(error) }
        }
    }

    toUnlink?.let { friend ->
        AlertDialog(
            onDismissRequest = { toUnlink = null },
            title = { Text("Unlink ${friend.name}?") },
            text = { Text("You'll stop seeing each other's events. You can link again later with a friend code.") },
            confirmButton = { TextButton(onClick = { vm.unlink(friend); toUnlink = null }) { Text("Unlink") } },
            dismissButton = { TextButton(onClick = { toUnlink = null }) { Text("Cancel") } },
        )
    }
}
