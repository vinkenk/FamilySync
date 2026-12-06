package com.familyhub.app.ui.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.Family
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.SharedEvent
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.components.EmojiPicker
import com.familyhub.app.ui.components.ErrorText
import com.familyhub.app.ui.components.GradientBanner
import com.familyhub.app.ui.components.Labeled
import com.familyhub.app.ui.components.LocalCelebrate
import com.familyhub.app.ui.components.ScreenScaffold
import com.familyhub.app.ui.theme.FunGradients
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

val SHARED_EVENT_EMOJIS = listOf("🏖️", "🏕️", "🏨", "🎉", "🎂", "🍖", "🏊", "🎢", "⛷️", "🚗", "✈️", "🎄")

class SharedPlansViewModel(private val family: Family) : ViewModel() {
    private val repo = ServiceLocator.sharedEventsRepository

    val plans: StateFlow<List<SharedEvent>?> = repo.observeForFamily(family.id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    suspend fun create(me: UserProfile, title: String, emoji: String, notes: String, start: LocalDate, end: LocalDate): String {
        val zone = ZoneId.systemDefault()
        return repo.create(
            family, me, title, emoji, notes,
            startMillis = start.atStartOfDay(zone).toInstant().toEpochMilli(),
            endMillis = end.atStartOfDay(zone).toInstant().toEpochMilli(),
            allDay = true,
        )
    }

    suspend fun join(code: String): Result<String> = runCatching { repo.join(code, family) }

}

@Composable
fun SharedPlansScreen(profile: UserProfile, family: Family, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val vm: SharedPlansViewModel = viewModel { SharedPlansViewModel(family) }
    val plans by vm.plans.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val celebrate = LocalCelebrate.current
    var creating by remember { mutableStateOf(false) }
    var joining by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val (upcoming, past) = plans.orEmpty().partition { it.endMillis + 86_400_000L >= now }

    ScreenScaffold(
        title = "🤝 Shared plans",
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                GradientBanner(FunGradients[2], emoji = "🤝") {
                    Column {
                        Text("Plans with other families", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            "Staycations, trips and parties you share with friends and relatives.",
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { creating = true }, modifier = Modifier.weight(1f)) { Text("✨ New plan") }
                    OutlinedButton(onClick = { joining = true }, modifier = Modifier.weight(1f)) { Text("🔑 Join with code") }
                }
            }
            if (plans != null && upcoming.isEmpty()) {
                item {
                    Text(
                        "No shared plans yet. Make one and send the code to another family, or join theirs!",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(upcoming, key = { it.id }) { plan -> SharedPlanCard(plan, family.id, onClick = { onOpen(plan.id) }) }
            if (past.isNotEmpty()) {
                item { Text("Past plans", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(past, key = { it.id }) { plan -> SharedPlanCard(plan, family.id, onClick = { onOpen(plan.id) }) }
            }
        }
    }

    if (creating) {
        CreatePlanDialog(
            onDismiss = { creating = false },
            onCreate = { title, emoji, notes, start, end ->
                creating = false
                scope.launch {
                    runCatching { vm.create(profile, title, emoji, notes, start, end) }.onSuccess { id ->
                        celebrate("$emoji Plan created!")
                        onOpen(id)
                    }
                }
            },
        )
    }
    if (joining) {
        var code by remember { mutableStateOf("") }
        var error by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { joining = false },
            icon = { Text("🔑", fontSize = 40.sp) },
            title = { Text("Join a shared plan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter the code the other family sent you.")
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.uppercase().take(6) },
                        label = { Text("Plan code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    )
                    ErrorText(error)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = code.length == 6 && !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            vm.join(code)
                                .onSuccess { id ->
                                    joining = false
                                    celebrate("🤝 You joined!")
                                    onOpen(id)
                                }
                                .onFailure { error = "That code didn't work. Check it and try again." }
                            busy = false
                        }
                    },
                ) { Text("Join") }
            },
            dismissButton = { TextButton(onClick = { joining = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun SharedPlanCard(plan: SharedEvent, myFamilyId: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(plan.emoji, fontSize = 40.sp)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(plan.title, style = MaterialTheme.typography.titleMedium)
                Text(plan.dateRange(), style = MaterialTheme.typography.bodySmall)
                val others = plan.familyIds.filter { it != myFamilyId }.mapNotNull { plan.familyNames[it] }
                Text(
                    if (others.isEmpty()) "🤝 Waiting for another family to join" else "🤝 With " + others.joinToString(", "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePlanDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, emoji: String, notes: String, start: LocalDate, end: LocalDate) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf(SHARED_EVENT_EMOJIS.first()) }
    var start by remember { mutableStateOf(LocalDate.now().plusDays(7)) }
    var end by remember { mutableStateOf(LocalDate.now().plusDays(9)) }
    var picking by remember { mutableStateOf<String?>(null) } // "start" or "end"
    val fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$emoji New shared plan") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Labeled("Pick a picture") { EmojiPicker(SHARED_EVENT_EMOJIS, emoji, onSelect = { emoji = it }, size = 40.dp) }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What is it? (e.g. Beach staycation)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Where / notes (optional)") },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { picking = "start" }, modifier = Modifier.weight(1f)) { Text("From ${start.format(fmt)}") }
                    OutlinedButton(onClick = { picking = "end" }, modifier = Modifier.weight(1f)) { Text("To ${end.format(fmt)}") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(title, emoji, notes, start, if (end.isBefore(start)) start else end) }, enabled = title.isNotBlank()) {
                Text("Create")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    picking?.let { which ->
        val initial = if (which == "start") start else end
        val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        val date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        if (which == "start") {
                            start = date
                            if (end.isBefore(date)) end = date
                        } else {
                            end = date
                        }
                    }
                    picking = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}
