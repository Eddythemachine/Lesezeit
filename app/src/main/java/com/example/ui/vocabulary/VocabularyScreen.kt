package com.example.ui.vocabulary

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.entities.VocabularyWordEntity
import com.example.ui.components.EmptyStudioCard
import com.example.ui.components.StatusPill
import com.example.utils.GermanTextUtils
import com.example.viewmodel.VocabFilter
import com.example.viewmodel.VocabSort
import com.example.viewmodel.VocabularyUiState

@Composable
fun VocabularyScreen(
    uiState: VocabularyUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (VocabFilter) -> Unit,
    onBookFilterChange: (String?) -> Unit,
    onSortChange: (VocabSort) -> Unit,
    onAddManualWord: (String, String, String, String) -> Unit,
    onUpdateNote: (VocabularyWordEntity, String) -> Unit,
    onMarkLearned: (VocabularyWordEntity) -> Unit,
    onDeleteWord: (String) -> Unit,
    onPronounce: (String) -> Unit,
    onStartFlashcards: () -> Unit,
    onClearSnack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddDialog by remember { mutableStateOf(false) }
    var wordToEditNote by remember { mutableStateOf<VocabularyWordEntity?>(null) }

    LaunchedEffect(uiState.snackMessage) {
        uiState.snackMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClearSnack()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("add_vocab_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add vocabulary word")
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        text = "Vocabulary",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(10.dp))

                    // Summary KPI card + Start Flashcards CTA
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                VocabStatPill("${uiState.dueCount}", "Due")
                                VocabStatPill("${uiState.reviewingCount}", "Reviewing")
                                VocabStatPill("${uiState.learnedCount}", "Learned")
                                VocabStatPill("${uiState.totalCount}", "Total")
                            }
                            Button(
                                onClick = onStartFlashcards,
                                enabled = uiState.totalCount > 0,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("start_flashcards_button"),
                            ) {
                                Icon(Icons.Rounded.Style, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (uiState.dueCount > 0) "Review ${uiState.dueCount} Due Flashcards" else "Practice Flashcards",
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search German or English") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().testTag("vocab_search_input"),
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VocabFilter.entries) { f ->
                            FilterChip(
                                selected = uiState.filter == f,
                                onClick = { onFilterChange(f) },
                                label = { Text(f.label) },
                            )
                        }
                        items(VocabSort.entries) { s ->
                            FilterChip(
                                selected = uiState.sort == s,
                                onClick = { onSortChange(s) },
                                label = { Text("Sort: ${s.label}") },
                            )
                        }
                    }
                    if (uiState.bookTitles.size > 1) {
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = uiState.selectedBookFilter == null,
                                    onClick = { onBookFilterChange(null) },
                                    label = { Text("All Books") },
                                )
                            }
                            items(uiState.bookTitles) { title ->
                                FilterChip(
                                    selected = uiState.selectedBookFilter == title,
                                    onClick = { onBookFilterChange(title) },
                                    label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                }

                if (uiState.words.isEmpty()) {
                    item {
                        EmptyStudioCard(
                            title = if (uiState.totalCount == 0) "Your word journal is quiet" else "No matching words",
                            body = if (uiState.totalCount == 0) {
                                "Tap unfamiliar German words while reading to translate them offline and save them here — or tap + to add one manually."
                            } else {
                                "Try changing your search or status filter."
                            },
                            icon = Icons.Rounded.Book,
                        )
                    }
                } else {
                    items(uiState.words, key = { it.id }) { word ->
                        VocabWordCard(
                            word = word,
                            onPronounce = { onPronounce(word.germanWord) },
                            onEditNote = { wordToEditNote = word },
                            onMarkLearned = { onMarkLearned(word) },
                            onDelete = { onDeleteWord(word.id) },
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddVocabDialog(
            onDismiss = { showAddDialog = false },
            onSave = { de, en, ex, note ->
                onAddManualWord(de, en, ex, note)
                showAddDialog = false
            },
        )
    }

    wordToEditNote?.let { target ->
        var noteText by remember(target.id) { mutableStateOf(target.personalNote) }
        AlertDialog(
            onDismissRequest = { wordToEditNote = null },
            title = { Text("Note for \"${target.germanWord}\"") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Personal note") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateNote(target, noteText)
                    wordToEditNote = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { wordToEditNote = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun VocabStatPill(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun VocabWordCard(
    word: VocabularyWordEntity,
    onPronounce: () -> Unit,
    onEditNote: () -> Unit,
    onMarkLearned: () -> Unit,
    onDelete: () -> Unit,
) {
    val statusColor = when (word.reviewStatus) {
        "LEARNED" -> MaterialTheme.colorScheme.tertiaryContainer
        "REVIEWING" -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val statusTextColor = when (word.reviewStatus) {
        "LEARNED" -> MaterialTheme.colorScheme.onTertiaryContainer
        "REVIEWING" -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = word.germanWord,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        StatusPill(word.reviewStatus, containerColor = statusColor, contentColor = statusTextColor)
                    }
                    Text(
                        text = word.englishMeaning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
                IconButton(onClick = onPronounce) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Pronounce ${word.germanWord}")
                }
            }

            if (word.exampleSentence.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "„${word.exampleSentence}“",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (word.personalNote.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Note: ${word.personalNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${word.bookTitle.ifBlank { "Journal" }} · ${GermanTextUtils.formatDateIso(word.dateAdded)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row {
                    IconButton(onClick = onEditNote) {
                        Icon(Icons.Rounded.EditNote, contentDescription = "Edit note", modifier = Modifier.size(20.dp))
                    }
                    if (word.reviewStatus != "LEARNED") {
                        IconButton(onClick = onMarkLearned) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Mark learned", modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete word",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddVocabDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var german by remember { mutableStateOf("") }
    var english by remember { mutableStateOf("") }
    var example by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add German Word") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = german,
                    onValueChange = { german = it },
                    label = { Text("German word or phrase") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_german_input"),
                )
                OutlinedTextField(
                    value = english,
                    onValueChange = { english = it },
                    label = { Text("English meaning") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_english_input"),
                )
                OutlinedTextField(
                    value = example,
                    onValueChange = { example = it },
                    label = { Text("Example sentence (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Personal note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(german, english, example, note) },
                enabled = german.isNotBlank() && english.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_vocab_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
