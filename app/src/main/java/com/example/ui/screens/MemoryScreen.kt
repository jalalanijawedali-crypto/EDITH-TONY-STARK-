package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.MemoryEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.UserProfileEntity
import com.example.ui.theme.EdithBorderCyan
import com.example.ui.theme.EdithBorderSubtle
import com.example.ui.theme.EdithDarkNavy
import com.example.ui.theme.EdithEmerald
import com.example.ui.theme.EdithErrorCoral
import com.example.ui.theme.EdithHoloCyan
import com.example.ui.theme.EdithPanelElevated
import com.example.ui.theme.EdithPanelSurface
import com.example.ui.theme.EdithTextPrimary
import com.example.ui.theme.EdithTextSecondary
import com.example.ui.theme.EdithVoidBlack
import com.example.voice.WakeWordMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MemoryScreen(
    profile: UserProfileEntity,
    memories: List<MemoryEntity>,
    reminders: List<ReminderEntity>,
    onAddMemory: (category: String, title: String, content: String) -> Unit,
    onUpdateMemory: (MemoryEntity) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onUpdateIdentity: (name: String, address: String, language: String) -> Unit,
    onToggleReminder: (Long, Boolean) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }

    val filteredMemories = remember(memories, searchQuery) {
        if (searchQuery.isBlank()) memories
        else memories.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.content.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(EdithVoidBlack, EdithDarkNavy, EdithVoidBlack))),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "PERSONAL MEMORY VAULT",
                    style = MaterialTheme.typography.headlineSmall,
                    color = EdithEmerald
                )
                Text(
                    text = "Stored locally in encrypted-ready Room SQLite on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EdithTextSecondary
                )
            }

            // Core Identity Card
            item {
                Surface(
                    color = EdithPanelElevated,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, EdithBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "User identity",
                            tint = EdithEmerald,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${profile.preferredName} (${profile.preferredAddress})",
                                style = MaterialTheme.typography.titleMedium,
                                color = EdithTextPrimary
                            )
                            Text(
                                text = "Language: ${profile.preferredLanguage} • Always addressed respectfully",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EdithTextSecondary
                            )
                        }
                        IconButton(
                            onClick = { showProfileDialog = true },
                            modifier = Modifier.testTag("edit_identity_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit identity preferences",
                                tint = EdithHoloCyan
                            )
                        }
                    }
                }
            }

            // Search Field
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = EdithHoloCyan)
                    },
                    placeholder = { Text("Search memories...", color = EdithTextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EdithEmerald,
                        unfocusedBorderColor = EdithBorderCyan,
                        focusedTextColor = EdithTextPrimary,
                        unfocusedTextColor = EdithTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_search_input")
                )
            }

            // Reminders Section if any
            if (reminders.isNotEmpty()) {
                item {
                    Text(
                        text = "VOICE REMINDERS (${reminders.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = EdithHoloCyan,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(reminders, key = { "rem_${it.id}" }) { reminder ->
                    val timeText = remember(reminder.triggerAtMillis) {
                        SimpleDateFormat("h:mm a, MMM d", Locale.getDefault())
                            .format(Date(reminder.triggerAtMillis))
                    }
                    Surface(
                        color = EdithPanelSurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, EdithBorderCyan),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = reminder.isCompleted,
                                onCheckedChange = { onToggleReminder(reminder.id, it) },
                                colors = CheckboxDefaults.colors(checkedColor = EdithEmerald)
                            )
                            Icon(
                                imageVector = Icons.Default.Alarm,
                                contentDescription = null,
                                tint = EdithHoloCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = reminder.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = EdithTextPrimary
                                )
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EdithTextSecondary
                                )
                            }
                            IconButton(onClick = { onDeleteReminder(reminder.id) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete reminder",
                                    tint = EdithErrorCoral
                                )
                            }
                        }
                    }
                }
            }

            // Stored Memories
            item {
                Text(
                    text = "STORED MEMORIES (${filteredMemories.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = EdithEmerald,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (filteredMemories.isEmpty()) {
                item {
                    Surface(
                        color = EdithPanelSurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, EdithBorderCyan),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Memory,
                                contentDescription = null,
                                tint = EdithTextSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "No matching memories found. Say \"Hey EDITH, yaad rakhna...\" or tap + to add one.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = EdithTextSecondary
                            )
                        }
                    }
                }
            } else {
                items(filteredMemories, key = { it.id }) { mem ->
                    Surface(
                        color = EdithPanelSurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, EdithBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${mem.category} • ${mem.title}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EdithEmerald
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = mem.content,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = EdithTextPrimary
                                )
                            }
                            IconButton(
                                onClick = { editingMemory = mem },
                                modifier = Modifier.testTag("edit_memory_${mem.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit memory",
                                    tint = EdithHoloCyan
                                )
                            }
                            IconButton(
                                onClick = { onDeleteMemory(mem.id) },
                                modifier = Modifier.testTag("delete_memory_${mem.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete memory",
                                    tint = EdithErrorCoral
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = EdithEmerald,
            contentColor = EdithVoidBlack,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_memory_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add personal memory")
        }
    }

    if (showAddDialog || editingMemory != null) {
        MemoryEditorDialog(
            initial = editingMemory,
            onDismiss = {
                showAddDialog = false
                editingMemory = null
            },
            onSave = { cat, title, content ->
                val target = editingMemory
                if (target != null) {
                    onUpdateMemory(target.copy(category = cat, title = title, content = content))
                } else {
                    onAddMemory(cat, title, content)
                }
                showAddDialog = false
                editingMemory = null
            }
        )
    }

    if (showProfileDialog) {
        IdentityEditorDialog(
            profile = profile,
            onDismiss = { showProfileDialog = false },
            onSave = { name, addr, lang ->
                onUpdateIdentity(name, addr, lang)
                showProfileDialog = false
            }
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    initial: MemoryEntity?,
    onDismiss: () -> Unit,
    onSave: (category: String, title: String, content: String) -> Unit
) {
    var category by remember { mutableStateOf(initial?.category ?: "PREFERENCE") }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var content by remember { mutableStateOf(initial?.content ?: "") }
    val categories = listOf("PREFERENCE", "FACT", "IDENTITY", "CONTEXT")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EdithPanelElevated,
        title = {
            Text(
                text = if (initial == null) "Add Personal Memory" else "Edit Memory",
                color = EdithEmerald
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EdithEmerald.copy(alpha = 0.2f),
                                selectedLabelColor = EdithEmerald
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Memory Detail") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && content.isNotBlank()) {
                        onSave(category, title, content)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EdithEmerald, contentColor = EdithVoidBlack)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = EdithTextSecondary)
            }
        }
    )
}

@Composable
private fun IdentityEditorDialog(
    profile: UserProfileEntity,
    onDismiss: () -> Unit,
    onSave: (name: String, address: String, language: String) -> Unit
) {
    var name by remember { mutableStateOf(profile.preferredName) }
    var address by remember { mutableStateOf(profile.preferredAddress) }
    var language by remember { mutableStateOf(profile.preferredLanguage) }
    val languages = listOf("AUTO", "EN", "ROMAN_URDU", "URDU")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EdithPanelElevated,
        title = { Text("Identity & Address", color = EdithEmerald) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Preferred Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Preferred Address (e.g. Sir)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Language Mode", style = MaterialTheme.typography.labelSmall, color = EdithTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    languages.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { language = lang },
                            label = { Text(lang, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EdithEmerald.copy(alpha = 0.2f),
                                selectedLabelColor = EdithEmerald
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, address, language) },
                colors = ButtonDefaults.buttonColors(containerColor = EdithEmerald, contentColor = EdithVoidBlack)
            ) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = EdithTextSecondary)
            }
        }
    )
}
