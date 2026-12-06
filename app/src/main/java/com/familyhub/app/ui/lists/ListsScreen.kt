package com.familyhub.app.ui.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.familyhub.app.data.FamilyList
import com.familyhub.app.data.ListType
import com.familyhub.app.data.ListWithItems
import com.familyhub.app.data.ServiceLocator
import com.familyhub.app.ui.components.EmptyState
import com.familyhub.app.ui.components.ScreenScaffold
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ListsViewModel(private val familyId: String) : ViewModel() {
    private val repo = ServiceLocator.listsRepository

    val lists: StateFlow<List<ListWithItems>?> = repo.observeAllLists(familyId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun add(name: String, type: ListType) {
        viewModelScope.launch { runCatching { repo.addList(familyId, name, type) } }
    }

    fun delete(list: FamilyList) {
        viewModelScope.launch { runCatching { repo.deleteList(familyId, list.id) } }
    }
}

fun ListType.icon() = when (this) {
    ListType.SHOPPING -> Icons.Filled.ShoppingCart
    ListType.TODO -> Icons.Filled.TaskAlt
}

@Composable
fun ListsScreen(familyId: String, onOpenList: (String) -> Unit) {
    val vm: ListsViewModel = viewModel { ListsViewModel(familyId) }
    val lists by vm.lists.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<FamilyList?>(null) }

    ScreenScaffold(
        title = "Lists",
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Filled.Add, contentDescription = "New list") }
        },
    ) { padding ->
        val current = lists
        if (current != null && current.isEmpty()) {
            EmptyState("No lists yet. Tap + to start a shopping or to-do list.", Modifier.padding(padding))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(current.orEmpty(), key = { it.list.id }) { entry ->
                    val list = entry.list
                    Card(onClick = { onOpenList(list.id) }, modifier = Modifier.fillMaxWidth().animateItem()) {
                        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(list.type.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(
                                Modifier
                                    .weight(1f)
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                            ) {
                                Text(list.name, style = MaterialTheme.typography.titleMedium)
                                val summary = if (entry.items.isEmpty()) "Empty" else "${entry.doneCount} of ${entry.items.size} done"
                                Text("${list.type.label} · $summary", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (entry.items.isNotEmpty()) {
                                    LinearProgressIndicator(progress = { entry.progress }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                                }
                            }
                            IconButton(onClick = { toDelete = list }) { Icon(Icons.Filled.Delete, contentDescription = "Delete list") }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(ListType.SHOPPING) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New list") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name (e.g. Groceries, Chores)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                    Row {
                        ListType.entries.forEach { t ->
                            FilterChip(
                                selected = t == type,
                                onClick = { type = t },
                                label = { Text(t.label) },
                                leadingIcon = { Icon(t.icon(), contentDescription = null) },
                            )
                            androidx.compose.foundation.layout.Spacer(Modifier.width(8.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.add(name, type); showAdd = false }, enabled = name.isNotBlank()) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } },
        )
    }
    toDelete?.let { list ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete list?") },
            text = { Text("\"${list.name}\" and all its items will be removed for everyone.") },
            confirmButton = { TextButton(onClick = { vm.delete(list); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}
