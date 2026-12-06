package com.familyhub.app.ui.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.Emojis
import com.familyhub.app.ui.voice.MicFab
import com.familyhub.app.ui.voice.rememberVoiceAdd
import com.familyhub.app.data.FamilyEvent
import com.familyhub.app.data.FriendEvent
import com.familyhub.app.data.Visibility
import com.familyhub.app.data.days
import com.familyhub.app.data.Member
import com.familyhub.app.data.SharedEvent
import com.familyhub.app.ui.shared.SharedPlanCard
import com.familyhub.app.ui.shared.days
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.components.Avatar
import com.familyhub.app.ui.components.ScreenScaffold
import com.familyhub.app.ui.components.EmojiPicker
import com.familyhub.app.ui.components.Labeled
import com.familyhub.app.ui.components.LocalCelebrate
import com.familyhub.app.ui.components.colorIndexOf
import com.familyhub.app.ui.components.emojiOf
import com.familyhub.app.ui.theme.AvatarColors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

private val zone: ZoneId get() = ZoneId.systemDefault()
private fun Long.toLocalDateTime(): LocalDateTime = Instant.ofEpochMilli(this).atZone(zone).toLocalDateTime()

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(private val familyId: String, private val familyName: String) : ViewModel() {
    private val repo = ServiceLocator.calendarRepository

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    private val _selected = MutableStateFlow(LocalDate.now())
    val selected: StateFlow<LocalDate> = _selected.asStateFlow()

    val events: StateFlow<List<FamilyEvent>> = _month
        .flatMapLatest { ym ->
            // Start two months back so trips that began earlier still show.
            val from = ym.minusMonths(2).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val to = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            repo.observeEvents(familyId, from, to)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val shared: StateFlow<List<SharedEvent>> = ServiceLocator.sharedEventsRepository.observeForFamily(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val friendEvents: StateFlow<List<FriendEvent>> = ServiceLocator.friendsRepository.observeFriendEvents(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val members: StateFlow<List<Member>> = ServiceLocator.familyRepository.members(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun changeMonth(delta: Long) {
        val next = _month.value.plusMonths(delta)
        _month.value = next
        _selected.value = if (next == YearMonth.now()) LocalDate.now() else next.atDay(1)
    }

    fun select(date: LocalDate) {
        _selected.value = date
        _month.value = YearMonth.from(date)
    }

    fun add(event: NewEvent, me: UserProfile) {
        viewModelScope.launch { runCatching { saveNewEvent(familyId, familyName, me, event) } }
        select(event.date)
    }

    fun delete(event: FamilyEvent) {
        viewModelScope.launch {
            runCatching {
                repo.deleteEvent(familyId, event.id)
                if (event.visibility != Visibility.PRIVATE) syncFriends()
            }
        }
    }

    private suspend fun syncFriends() {
        runCatching { ServiceLocator.friendsRepository.syncMyEvents(familyId, familyName) }
    }
}

@Composable
fun CalendarScreen(profile: UserProfile, familyId: String, familyName: String, onOpenShared: (String) -> Unit, onOpenSharedPlans: () -> Unit) {
    val vm: CalendarViewModel = viewModel { CalendarViewModel(familyId, familyName) }
    val month by vm.month.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val shared by vm.shared.collectAsStateWithLifecycle()
    val friendEvents by vm.friendEvents.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<FamilyEvent?>(null) }

    // Each day's dot takes the colour of whoever added its first event.
    val dayEmojis = remember(events, shared, friendEvents) {
        val friends = friendEvents.flatMap { f -> f.days().map { it to f.displayEmoji } }.toMap()
        val own = events.flatMap { e -> e.days().map { it to e.emoji } }.groupBy({ it.first }, { it.second })
            .mapValues { (_, emojis) -> emojis.first() }
        // Our own events win over friends', and shared plans win over both.
        friends + own + shared.flatMap { s -> s.days().map { it to s.emoji } }.toMap()
    }
    val dayFriends = friendEvents.filter { selected in it.days() }
    val dayShared = shared.filter { selected in it.days() }
    val celebrate = LocalCelebrate.current
    val voice = rememberVoiceAdd(profile, familyId, familyName, onEventAdded = vm::select)
    val dayEvents = events.filter { selected in it.days() }

    ScreenScaffold(
        title = "Family calendar",
        actions = {
            TextButton(onClick = onOpenSharedPlans) { Text("🤝 Shared") }
            IconButton(onClick = { vm.select(LocalDate.now()) }) { Icon(Icons.Filled.Today, contentDescription = "Go to today") }
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MicFab(voice)
                FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Filled.Add, contentDescription = "Add event") }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                MonthGrid(month, selected, dayEmojis, onSelect = vm::select, onChangeMonth = vm::changeMonth)
            }
            item {
                Text(
                    selected.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(dayShared, key = { "shared-" + it.id }) { plan ->
                SharedPlanCard(plan, familyId, onClick = { onOpenShared(plan.id) }, modifier = Modifier.animateItem())
            }
            if (dayEvents.isEmpty() && dayShared.isEmpty() && dayFriends.isEmpty()) {
                item {
                    Text(
                        "Nothing planned. Tap + to add an event, or swipe the calendar to change month.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(dayEvents, key = { it.id }) { event ->
                EventCard(
                    event,
                    members.colorIndexOf(event.createdBy),
                    members.emojiOf(event.createdBy),
                    onDelete = { toDelete = event },
                    modifier = Modifier.animateItem(),
                )
            }
            items(dayFriends, key = { it.id }) { event ->
                FriendEventCard(event, modifier = Modifier.animateItem())
            }
        }
    }

    if (showAdd) {
        AddEventDialog(
            initialDate = selected,
            onDismiss = { showAdd = false },
            onSave = { event ->
                vm.add(event, profile)
                showAdd = false
                celebrate("${event.emoji} Added!")
            },
        )
    }
    toDelete?.let { event ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete event?") },
            text = { Text("\"${event.title}\" will be removed for everyone.") },
            confirmButton = { TextButton(onClick = { vm.delete(event); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate,
    dayEmojis: Map<LocalDate, String>,
    onSelect: (LocalDate) -> Unit,
    onChangeMonth: (Long) -> Unit,
) {
    val today = LocalDate.now()
    val firstDayOfWeek = DayOfWeek.MONDAY
    val changeMonth by rememberUpdatedState(onChangeMonth)

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChangeMonth(-1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
            }
            Text(
                "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onChangeMonth(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
            }
        }
        Row {
            (0..6).forEach { i ->
                Text(
                    firstDayOfWeek.plus(i.toLong()).getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        // Swipe left/right on the grid to change month; the grid slides in that direction.
        AnimatedContent(
            targetState = month,
            transitionSpec = {
                val forward = targetState > initialState
                (slideInHorizontally { if (forward) it else -it } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (forward) -it else it } + fadeOut())
            },
            label = "month",
            modifier = Modifier.pointerInput(Unit) {
                var dragged = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = {
                        when {
                            dragged > 120f -> changeMonth(-1)
                            dragged < -120f -> changeMonth(1)
                        }
                    },
                ) { _, dragAmount -> dragged += dragAmount }
            },
        ) { shownMonth ->
            val leadingBlanks = Math.floorMod(shownMonth.atDay(1).dayOfWeek.value - firstDayOfWeek.value, 7)
            val cells: List<LocalDate?> = List(leadingBlanks) { null } + (1..shownMonth.lengthOfMonth()).map { shownMonth.atDay(it) }
            Column {
                cells.chunked(7).forEach { week ->
                    Row {
                        week.forEach { date ->
                            DayCell(date, date == selected, date == today, date?.let { dayEmojis[it] }, onSelect)
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.DayCell(
    date: LocalDate?,
    isSelected: Boolean,
    isToday: Boolean,
    eventEmoji: String?,
    onSelect: (LocalDate) -> Unit,
) {
    Box(
        modifier = Modifier.weight(1f).aspectRatio(1f).padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (date == null) return@Box
        val colors = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(if (isSelected) colors.primary else Color.Transparent)
                .then(if (isToday && !isSelected) Modifier.border(BorderStroke(1.dp, colors.primary), CircleShape) else Modifier)
                .clickable { onSelect(date) },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) colors.onPrimary else colors.onSurface,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            )
            Text(eventEmoji ?: " ", fontSize = 11.sp, lineHeight = 12.sp)
        }
    }
}

@Composable
private fun EventCard(event: FamilyEvent, colorIndex: Int, avatarEmoji: String, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val time = when {
        event.lastMillis > event.startMillis -> "Until\n" + event.lastMillis.toLocalDateTime().toLocalDate()
            .format(DateTimeFormatter.ofPattern("d MMM"))
        event.allDay -> "All day"
        else -> event.startMillis.toLocalDateTime().toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    }
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AvatarColors[Math.floorMod(colorIndex, AvatarColors.size)].copy(alpha = 0.15f)),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(event.emoji, fontSize = 34.sp)
            Spacer(Modifier.width(12.dp))
            Text(time, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(72.dp))
            Column(Modifier.weight(1f)) {
                Text(event.title, style = MaterialTheme.typography.titleMedium)
                if (event.notes.isNotBlank()) Text(event.notes, style = MaterialTheme.typography.bodyMedium)
                if (event.visibility != Visibility.PRIVATE) {
                    Text(
                        "${event.visibility.emoji} ${event.visibility.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    "Added by ${event.createdByName} ${avatarEmoji}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete event") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddEventDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (NewEvent) -> Unit,
    /** Filled in from what was said out loud, to check before saving. */
    initial: NewEvent? = null,
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var emoji by remember { mutableStateOf(initial?.emoji ?: Emojis.events.first()) }
    var notes by remember { mutableStateOf(initial?.notes.orEmpty()) }
    var date by remember { mutableStateOf(initial?.date ?: initialDate) }
    var allDay by remember { mutableStateOf(initial != null && initial.time == null) }
    var time by remember { mutableStateOf(initial?.time ?: LocalTime.of(9, 0)) }
    var pickDate by remember { mutableStateOf(false) }
    var endDate by remember { mutableStateOf(initial?.endDate) }
    var pickEnd by remember { mutableStateOf(false) }
    var visibility by remember { mutableStateOf(initial?.visibility ?: Visibility.PRIVATE) }
    var pickTime by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial != null) "🎤 $emoji Is this right?" else "$emoji New event") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Labeled("Pick a picture") { EmojiPicker(Emojis.events, emoji, onSelect = { emoji = it }, size = 40.dp) }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("All day", modifier = Modifier.weight(1f))
                    Switch(checked = allDay, onCheckedChange = { allDay = it })
                }
                if (!allDay) {
                    OutlinedButton(onClick = { pickTime = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)))
                    }
                } else {
                    // Trips and holidays can last several days.
                    OutlinedButton(onClick = { pickEnd = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            endDate?.takeIf { it.isAfter(date) }
                                ?.let { "Until " + it.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) }
                                ?: "Lasts more than one day?",
                        )
                    }
                }
                Labeled("Who can see this?") {
                    Column {
                        Visibility.entries.forEach { option ->
                            Row(
                                Modifier.fillMaxWidth().clickable { visibility = option }.padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = visibility == option, onClick = { visibility = option })
                                Column {
                                    Text("${option.emoji} ${option.label}", style = MaterialTheme.typography.bodyLarge)
                                    Text(option.help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        NewEvent(
                            title = title.trim(), notes = notes.trim(), date = date,
                            time = if (allDay) null else time, emoji = emoji,
                            endDate = if (allDay) endDate else null, visibility = visibility,
                        ),
                    )
                },
                enabled = title.isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (pickDate) {
        // DatePicker works in UTC milliseconds.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }
    if (pickEnd) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (endDate ?: date.plusDays(1)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { endDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickEnd = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { endDate = null; pickEnd = false }) { Text("Just one day") }
            },
        ) {
            DatePicker(state = state)
        }
    }
    if (pickTime) {
        val state = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    time = LocalTime.of(state.hour, state.minute)
                    pickTime = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancel") } },
        )
    }
}

/** What the add-event dialog hands back. */
data class NewEvent(
    val title: String,
    val notes: String,
    val date: LocalDate,
    val time: LocalTime?,
    val emoji: String,
    val endDate: LocalDate?,
    val visibility: Visibility,
)

/** A friend family's event: read-only, in a soft dashed-looking card. */
@Composable
private fun FriendEventCard(event: FriendEvent, modifier: Modifier = Modifier) {
    val days = event.days()
    val whenText = when {
        days.size > 1 -> days.first().format(DateTimeFormatter.ofPattern("d MMM")) + " – " +
            days.last().format(DateTimeFormatter.ofPattern("d MMM"))
        event.allDay -> "All day"
        else -> Instant.ofEpochMilli(event.startMillis).atZone(zone).toLocalTime()
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    }
    OutlinedCard(modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(event.displayEmoji, fontSize = 30.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(event.displayTitle, style = MaterialTheme.typography.titleMedium)
                if (event.visibility == Visibility.FULL && event.notes.isNotBlank()) {
                    Text(event.notes, style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    "🤝 Friend family · $whenText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
