package com.familyhub.app.ui.lists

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.data.UserProfile
import com.familyhub.app.ui.components.EmptyState
import com.familyhub.app.ui.components.ScreenScaffold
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

    fun add(me: UserProfile, text: String) {
        viewModelScope.launch { runCatching { repo.addItem(familyId, listId, me, text) } }
    }

    fun toggle(item: ListItem) {
        viewModelScope.launch { runCatching { repo.setDone(familyId, listId, item.id, !item.done) } }
    }

    fun delete(item: ListItem) {
        viewModelScope.launch { runCatching { repo.deleteItem(familyId, listId, item.id) } }
    }

    fun clearCompleted() {
        viewModelScope.launch { runCatching { repo.clearCompleted(familyId, listId) } }
    }
}

@Composable
fun ListDetailScreen(profile: UserProfile, familyId: String, listId: String, onBack: () -> Unit) {
    val vm: ListDetailViewModel = viewModel(key = "list-$listId") { ListDetailViewModel(familyId, listId) }
    val list by vm.list.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    var newItem by remember { mutableStateOf("") }

    fun submit() {
        if (newItem.isNotBlank()) {
            vm.add(profile, newItem)
            newItem = ""
        }
    }

    ScreenScaffold(
        title = list?.name ?: "",
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        },
        actions = {
            if (items.orEmpty().any { it.done }) {
                IconButton(onClick = vm::clearCompleted) { Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear completed") }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newItem,
                    onValueChange = { newItem = it },
                    placeholder = { Text("Add an item") },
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
            val current = items
            if (current != null && current.isEmpty()) {
                EmptyState("This list is empty.")
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(current.orEmpty(), key = { it.id }) { item ->
                        ItemRow(item, onToggle = { vm.toggle(item) }, onDelete = { vm.delete(item) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemRow(item: ListItem, onToggle: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = item.done, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f)) {
            Text(
                item.text,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
                color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (item.createdByName.isNotBlank()) {
                Text(
                    "Added by ${item.createdByName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Close, contentDescription = "Remove item") }
    }
}
