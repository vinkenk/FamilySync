package com.familyhub.app.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import com.familyhub.app.ui.family.DeleteAccountButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.familyhub.app.notifications.NotificationSetup
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.Emojis
import com.familyhub.app.data.Role
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.components.EmojiPicker
import com.familyhub.app.ui.components.ErrorText
import com.familyhub.app.ui.components.Labeled
import com.familyhub.app.ui.components.WigglyEmoji
import com.familyhub.app.ui.components.RolePicker
import kotlinx.coroutines.launch

class FamilySetupViewModel : ViewModel() {
    private val repo = ServiceLocator.familyRepository

    var joining by mutableStateOf(false)
    var myName by mutableStateOf("")
    var familyName by mutableStateOf("")
    var inviteCode by mutableStateOf("")
    var role by mutableStateOf(Role.PARENT)
    var emoji by mutableStateOf(Emojis.avatars.random())
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun submit(profile: UserProfile) {
        error = when {
            myName.isBlank() -> "Please enter your name."
            !joining && familyName.isBlank() -> "Please name your family."
            joining && inviteCode.isBlank() -> "Please enter the invite code."
            else -> null
        }
        if (error != null) return
        busy = true
        viewModelScope.launch {
            try {
                if (joining) {
                    repo.joinFamily(profile, myName, inviteCode, role, emoji)
                } else {
                    repo.createFamily(profile, myName, familyName, role, emoji)
                }
                // SessionViewModel sees the new familyId and switches to Home.
            } catch (e: IllegalArgumentException) {
                error = "That invite code doesn't match any family."
            } catch (e: Exception) {
                error = e.localizedMessage ?: "Something went wrong."
            } finally {
                busy = false
            }
        }
    }
}

@Composable
fun FamilySetupScreen(profile: UserProfile, vm: FamilySetupViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(profile.name) {
        if (vm.myName.isBlank()) vm.myName = profile.name
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        WigglyEmoji(vm.emoji, fontSize = 64, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text("Set up your family", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Start a new family hub, or join one with the invite code a family member shared with you.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TabRow(selectedTabIndex = if (vm.joining) 1 else 0) {
            Tab(selected = !vm.joining, onClick = { vm.joining = false }, text = { Text("Create") })
            Tab(selected = vm.joining, onClick = { vm.joining = true }, text = { Text("Join") })
        }
        OutlinedTextField(
            value = vm.myName,
            onValueChange = { vm.myName = it },
            label = { Text("Your name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (vm.joining) {
            OutlinedTextField(
                value = vm.inviteCode,
                onValueChange = { vm.inviteCode = it.uppercase().take(6) },
                label = { Text("Invite code") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            OutlinedTextField(
                value = vm.familyName,
                onValueChange = { vm.familyName = it },
                label = { Text("Family name (e.g. The Garcias)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text("Your role", style = MaterialTheme.typography.labelLarge)
        RolePicker(selected = vm.role, onSelect = { vm.role = it })
        Labeled("Pick your animal") {
            EmojiPicker(Emojis.avatars, vm.emoji, onSelect = { vm.emoji = it })
        }

        ErrorText(vm.error)
        Button(onClick = { vm.submit(profile) }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            if (vm.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text(if (vm.joining) "Join family" else "Create family")
        }
        TextButton(
            onClick = { scope.launch { NotificationSetup.signOut(context) } },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) { Text("Sign out") }
        DeleteAccountButton(Modifier.align(Alignment.CenterHorizontally))
    }
}
