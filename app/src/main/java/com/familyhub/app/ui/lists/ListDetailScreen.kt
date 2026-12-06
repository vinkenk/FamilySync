package com.familyhub.app.ui.lists

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PersonAddAlt
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.FamilyList
import com.familyhub.app.data.ListItem
import com.familyhub.app.data.Member
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.components.Avatar
import com.familyhub.app.ui.components.EmptyState
import com.familyhub.app.ui.components.ScreenScaffold
import com.familyhub.app.ui.components.LocalCelebrate
import com.familyhub.app.ui.components.MemberAvatar
import com.familyhub.app.ui.components.cheer
import com.familyhub.app.ui.components.bouncy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateColorAsState as animateColor
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ListDetailViewModel(private val familyId: String, private val listId: String) : ViewModel() {
    private val repo = ServiceLocator.listsRepository

    val list: StateFlow<FamilyList?> = repo.observeList(familyId, listId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Open items first, then checked-off ones, each oldest first. */
    val items: StateFlow<List<ListItem>?> = repo.observeItems(familyId, listId)
        .map { all -> all.sortedWith(compareBy<ListItem> { it.done }.thenBy { it.createdAt }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val members: StateFlow<List<Member>> = ServiceLocator.familyRepository.members(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(me: UserProfile, text: String) = launch { repo.addItem(familyId, listId, me, text) }
    fun toggle(item: ListItem, me: UserProfile) = launch { repo.setDone(familyId, listId, item, !item.done, me) }
    fun assign(item: ListItem, member: Member?, me: UserProfile) = launch { repo.assign(familyId, listId, item.id, member, me) }
    fun delete(item: ListItem) = launch { repo.deleteItem(familyId, listId, item.id) }
    fun restore(item: ListItem) = launch { repo.restoreItem(familyId, listId, item) }
    fun clearCompleted() = launch { repo.clearCompleted(familyId, listId) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { runCatching { block() } }
    }
}

@Composable
fun ListDetailScreen(profile: UserProfile, familyId: String, listId: String, onBack: () -> Unit) {
    val vm: ListDetailViewModel = viewModel(key = "list-$listId") { ListDetailViewModel(familyId, listId) }
    val list by vm.list.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val members by vm.members.collectAsStateWithLifecycle()
    var newItem by remember { mutableStateOf("") }
    var onlyMine by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val celebrate = LocalCelebrate.current

    fun submit() {
        // Several items at once: "milk, eggs, bread"
        newItem.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach { vm.add(profile, it) }
        newItem = ""
    }

    fun toggle(item: ListItem) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        vm.toggle(item, profile)
        if (!item.done) {
            val openLeft = items.orEmpty().count { !it.done && it.id != item.id }
            celebrate(if (openLeft == 0) "🎉 List complete! +${item.stars} ⭐" else "+${item.stars} ⭐ ${cheer()}")
        }
    }

    fun deleteWithUndo(item: ListItem) {
        vm.delete(item)
        scope.launch {
            val result = snackbar.showSnackbar("\"${item.text}\" removed", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) vm.restore(item)
        }
    }

    val all = items.orEmpty()
    val shown = if (onlyMine) all.filter { it.assigneeId == profile.uid } else all

    ScreenScaffold(
        title = list?.let { "${it.displayEmoji} ${it.name}" } ?: "",
        snackbarHostState = snackbar,
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        },
        actions = {
            if (all.any { it.done }) {
                IconButton(onClick = vm::clearCompleted) { Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear completed") }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newItem,
                    onValueChange = { newItem = it },
                    placeholder = { Text("Add items (milk, eggs, bread)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { submit() }, enabled = newItem.isNotBlank()) {
                    Icon(Icons.Filled.Add, contentDescription = "Add item")
                }
            }
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = onlyMine, onClick = { onlyMine = !onlyMine }, label = { Text("Assigned to me") })
                Text(
                    "Swipe right to tick off, left to remove",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            when {
                items == null -> Unit
                all.isEmpty() -> EmptyState("This list is empty. Add the first item above.")
                all.all { it.done } && !onlyMine -> Text(
                    "All done! 🎉",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(16.dp),
                )
                shown.isEmpty() -> EmptyState("Nothing assigned to you here.")
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(shown, key = { it.id }) { item ->
                    SwipeableItemRow(
                        item = item,
                        members = members,
                        onToggle = { toggle(item) },
                        onDelete = { deleteWithUndo(item) },
                        onAssign = { vm.assign(item, it, profile) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SwipeableItemRow(
    item: ListItem,
    members: List<Member>,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onAssign: (Member?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentToggle by rememberUpdatedState(onToggle)
    val currentDelete by rememberUpdatedState(onDelete)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    currentToggle()
                    false // snap back; the item moves when its done state changes
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    currentDelete()
                    true
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {
            val direction = state.dismissDirection
            val color by animateColorAsState(
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                    SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                    SwipeToDismissBoxValue.Settled -> Color.Transparent
                },
                label = "swipeBackground",
            )
            Box(
                Modifier.fillMaxSize().background(color).padding(horizontal = 24.dp),
                contentAlignment = if (direction == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> Icon(Icons.Filled.Check, contentDescription = null)
                    SwipeToDismissBoxValue.EndToStart -> Icon(Icons.Filled.Delete, contentDescription = null)
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
        },
    ) {
        Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
            ItemRow(item, members, onToggle, onAssign)
            HorizontalDivider()
        }
    }
}

@Composable
private fun ItemRow(item: ListItem, members: List<Member>, onToggle: () -> Unit, onAssign: (Member?) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BigCheck(checked = item.done, onToggle = onToggle)
        Column(Modifier.weight(1f)) {
            Text(
                item.text,
                style = MaterialTheme.typography.titleMedium,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
                color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            val who = buildList {
                if (!item.done) add("⭐".repeat(item.stars.coerceIn(1, 5)))
                if (item.assigneeName.isNotBlank()) add("For ${item.assigneeName}")
                if (item.createdByName.isNotBlank()) add("added by ${item.createdByName}")
            }.joinToString(" · ")
            if (who.isNotEmpty()) {
                Text(who, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                if (item.assigneeId != null) {
                    MemberAvatar(members, item.assigneeId, item.assigneeName, size = 32.dp)
                } else {
                    Icon(Icons.Filled.PersonAddAlt, contentDescription = "Assign to someone")
                }
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                members.forEach { m ->
                    DropdownMenuItem(
                        text = { Text(m.name) },
                        leadingIcon = { Avatar(m.name, m.colorIndex, size = 28.dp, emoji = m.emoji) },
                        onClick = { onAssign(m); menuOpen = false },
                    )
                }
                if (item.assigneeId != null) {
                    DropdownMenuItem(
                        text = { Text("Unassign") },
                        leadingIcon = { Icon(Icons.Filled.PersonOff, contentDescription = null) },
                        onClick = { onAssign(null); menuOpen = false },
                    )
                }
            }
        }
    }
}

/** A big round, bouncy tick button that's easy for small fingers. */
@Composable
private fun BigCheck(checked: Boolean, onToggle: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    val bg by animateColor(
        if (checked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant,
        label = "check",
    )
    Box(
        Modifier
            .padding(8.dp)
            .bouncy(press)
            .size(36.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(interactionSource = press, indication = null, onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Text("✓", color = Color.White, fontSize = 20.sp)
    }
}
