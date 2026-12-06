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
import androidx.compose.material3.Card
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.FamilyEvent
import com.familyhub.app.data.Member
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.components.Avatar
import com.familyhub.app.ui.components.ScreenScaffold
import com.familyhub.app.ui.components.colorIndexOf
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
class CalendarViewModel(private val familyId: String) : ViewModel() {
    private val repo = ServiceLocator.calendarRepository

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    private val _selected = MutableStateFlow(LocalDate.now())
    val selected: StateFlow<LocalDate> = _selected.asStateFlow()

    val events: StateFlow<List<FamilyEvent>> = _month
        .flatMapLatest { ym ->
            val from = ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val to = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            repo.observeEvents(familyId, from, to)
        }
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

    fun add(me: UserProfile, title: String, notes: String, date: LocalDate, time: LocalTime?) {
        val start = LocalDateTime.of(date, time ?: LocalTime.MIDNIGHT).atZone(zone).toInstant().toEpochMilli()
        viewModelScope.launch {
            runCatching { repo.addEvent(familyId, me, title, notes, start, allDay = time == null) }
        }
        select(date)
    }

    fun delete(event: FamilyEvent) {
        viewModelScope.launch { runCatching { repo.deleteEvent(familyId, event.id) } }
    }
}

@Composable
fun CalendarScreen(profile: UserProfile, familyId: String) {
    val vm: CalendarViewModel = viewModel { CalendarViewModel(familyId) }
    val month by vm.month.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<FamilyEvent?>(null) }

    // Each day's dot takes the colour of whoever added its first event.
    val dayColors = remember(events, members) {
        events.groupBy { it.startMillis.toLocalDateTime().toLocalDate() }
            .mapValues { (_, dayEvents) -> members.colorIndexOf(dayEvents.first().createdBy) }
    }
    val dayEvents = events.filter { it.startMillis.toLocalDateTime().toLocalDate() == selected }

    ScreenScaffold(
        title = "Family calendar",
        actions = {
            IconButton(onClick = { vm.select(LocalDate.now()) }) { Icon(Icons.Filled.Today, contentDescription = "Go to today") }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Filled.Add, contentDescription = "Add event") }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                MonthGrid(month, selected, dayColors, onSelect = vm::select, onChangeMonth = vm::changeMonth)
            }
            item {
                Text(
                    selected.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (dayEvents.isEmpty()) {
                item {
                    Text(
                        "Nothing planned. Tap + to add an event, or swipe the calendar to change month.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(dayEvents, key = { it.id }) { event ->
                EventCard(event, members.colorIndexOf(event.createdBy), onDelete = { toDelete = event }, modifier = Modifier.animateItem())
            }
        }
    }

    if (showAdd) {
        AddEventDialog(
            initialDate = selected,
            onDismiss = { showAdd = false },
            onSave = { title, notes, date, time ->
                vm.add(profile, title, notes, date, time)
                showAdd = false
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
    dayColors: Map<LocalDate, Int>,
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
                            DayCell(date, date == selected, date == today, date?.let { dayColors[it] }, onSelect)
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
    eventColorIndex: Int?,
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
                color = if (isSelected) colors.onPrimary else colors.onSurface,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            )
            Box(
                Modifier
                    .padding(top = 2.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            eventColorIndex == null -> Color.Transparent
                            isSelected -> colors.onPrimary
                            else -> AvatarColors[Math.floorMod(eventColorIndex, AvatarColors.size)]
                        },
                    ),
            )
        }
    }
}

@Composable
private fun EventCard(event: FamilyEvent, colorIndex: Int, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val time = if (event.allDay) "All day" else event.startMillis.toLocalDateTime().toLocalTime()
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    Card(modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(event.createdByName, colorIndex, size = 32.dp)
            Spacer(Modifier.width(12.dp))
            Text(time, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(72.dp))
            Column(Modifier.weight(1f)) {
                Text(event.title, style = MaterialTheme.typography.titleMedium)
                if (event.notes.isNotBlank()) Text(event.notes, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Added by ${event.createdByName}",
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
private fun AddEventDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (title: String, notes: String, date: LocalDate, time: LocalTime?) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(initialDate) }
    var allDay by remember { mutableStateOf(false) }
    var time by remember { mutableStateOf(LocalTime.of(9, 0)) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New event") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, notes, date, if (allDay) null else time) }, enabled = title.isNotBlank()) {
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
