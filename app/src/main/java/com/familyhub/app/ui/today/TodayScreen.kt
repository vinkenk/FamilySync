package com.familyhub.app.ui.today

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.FamilyEvent
import com.familyhub.app.data.ListItem
import com.familyhub.app.data.ListWithItems
import com.familyhub.app.data.Member
import com.familyhub.app.data.Message
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.components.Avatar
import com.familyhub.app.ui.components.ScreenScaffold
import com.familyhub.app.ui.components.colorIndexOf
import com.familyhub.app.ui.lists.icon
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

class TodayViewModel(private val familyId: String) : ViewModel() {
    private val zone = ZoneId.systemDefault()
    private val listsRepo = ServiceLocator.listsRepository

    /** Events from today through the next 7 days. */
    val upcoming: StateFlow<List<FamilyEvent>> = ServiceLocator.calendarRepository
        .observeEvents(
            familyId,
            LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli(),
            LocalDate.now().plusDays(8).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lists: StateFlow<List<ListWithItems>> = listsRepo.observeAllLists(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val latestMessages: StateFlow<List<Message>> = ServiceLocator.chatRepository.observeMessages(familyId, limit = 3)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val members: StateFlow<List<Member>> = ServiceLocator.familyRepository.members(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggle(listId: String, item: ListItem) {
        viewModelScope.launch { runCatching { listsRepo.setDone(familyId, listId, item.id, !item.done) } }
    }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

private fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
    }
}

@Composable
fun TodayScreen(
    profile: UserProfile,
    familyId: String,
    familyName: String,
    onOpenCalendar: () -> Unit,
    onOpenLists: () -> Unit,
    onOpenList: (String) -> Unit,
    onOpenChat: () -> Unit,
) {
    val vm: TodayViewModel = viewModel { TodayViewModel(familyId) }
    val upcoming by vm.upcoming.collectAsStateWithLifecycle()
    val lists by vm.lists.collectAsStateWithLifecycle()
    val messages by vm.latestMessages.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current

    val myItems = lists.flatMap { lw -> lw.items.filter { it.assigneeId == profile.uid && !it.done }.map { lw.list.id to it } }

    ScreenScaffold(title = familyName) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column {
                    Text("${greeting()}, ${profile.name.substringBefore(' ')}!", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(members, key = { it.uid }) { m ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(56.dp)) {
                            Avatar(m.name, m.colorIndex, size = 48.dp)
                            Text(m.name.substringBefore(' '), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = onOpenCalendar, label = { Text("Event") }, leadingIcon = { Icon(Icons.Filled.EventAvailable, null) })
                    AssistChip(onClick = onOpenLists, label = { Text("Lists") }, leadingIcon = { Icon(Icons.Filled.AddShoppingCart, null) })
                    AssistChip(onClick = onOpenChat, label = { Text("Message") }, leadingIcon = { Icon(Icons.AutoMirrored.Filled.Send, null) })
                }
            }

            item {
                DashboardCard("Coming up", onClick = onOpenCalendar) {
                    if (upcoming.isEmpty()) {
                        Muted("Nothing in the next 7 days.")
                    } else {
                        upcoming.take(5).forEach { event ->
                            val start = Instant.ofEpochMilli(event.startMillis).atZone(ZoneId.systemDefault())
                            val time = if (event.allDay) "All day" else start.toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                                Avatar(event.createdByName, members.colorIndexOf(event.createdBy), size = 28.dp)
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(event.title, style = MaterialTheme.typography.bodyLarge)
                                    Muted("${dayLabel(start.toLocalDate())} · $time")
                                }
                            }
                        }
                    }
                }
            }

            item {
                DashboardCard("Assigned to you", onClick = onOpenLists) {
                    if (myItems.isEmpty()) {
                        Muted("Nothing assigned to you. Nice!")
                    } else {
                        myItems.take(6).forEach { (listId, item) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = item.done, onCheckedChange = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    vm.toggle(listId, item)
                                })
                                Text(item.text)
                            }
                        }
                    }
                }
            }

            item {
                DashboardCard("Lists", onClick = onOpenLists) {
                    if (lists.isEmpty()) Muted("No lists yet.")
                    lists.forEach { lw ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { onOpenList(lw.list.id) }.padding(vertical = 6.dp),
                        ) {
                            Icon(lw.list.type.icon(), null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(lw.list.name)
                                LinearProgressIndicator(progress = { lw.progress }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                            }
                            Text("${lw.doneCount}/${lw.items.size}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }

            item {
                DashboardCard("Latest messages", onClick = onOpenChat) {
                    if (messages.isEmpty()) Muted("No messages yet.")
                    messages.forEach { m ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                            Avatar(m.senderName, members.colorIndexOf(m.senderId), size = 28.dp)
                            Text(
                                "${m.senderName.substringBefore(' ')}: ${m.text}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardCard(title: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp).animateContentSize()) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
            content()
        }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
