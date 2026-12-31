package com.example.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.entities.BookEntity
import com.example.services.statistics.ReadingProgressManager
import com.example.ui.components.BookCoverArt
import com.example.ui.components.EmptyStudioCard
import com.example.ui.components.PressScaleCard
import com.example.ui.components.StatusPill
import com.example.viewmodel.LibrarySort
import com.example.viewmodel.LibraryUiState

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    onSearchChange: (String) -> Unit,
    onSortChange: (LibrarySort) -> Unit,
    onImportUri: (android.net.Uri) -> Unit,
    onAddStarterBook: () -> Unit,
    onOpenBook: (String) -> Unit,
    onToggleCompleted: (BookEntity) -> Unit,
    onDeleteBook: (String) -> Unit,
    onClearMessage: () -> Unit,
    onDismissOcrWarning: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var bookToDelete by remember { mutableStateOf<BookEntity?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onImportUri(uri)
    }

    LaunchedEffect(uiState.importMessage) {
        uiState.importMessage?.let {
            snackbarHostState.showSnackbar(it)
            onClearMessage()
        }
    }

    val supportedMimeTypes = arrayOf(
        "application/epub+zip",
        "application/pdf",
        "text/plain",
        "text/html",
        "application/xhtml+xml",
        "application/octet-stream",
    )

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { filePickerLauncher.launch(supportedMimeTypes) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("import_book_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Import book")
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
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Library",
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "${uiState.books.size} books · EPUB, TXT, HTML & PDF",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = onAddStarterBook,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.testTag("add_starter_book_button"),
                        ) {
                            Text("Starter Text", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                item {
                    AnimatedVisibility(visible = uiState.isImporting) {
                        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                            Text(
                                "Parsing book locally…",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search by title or author") },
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_search_input"),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LibrarySort.entries.forEach { sort ->
                            FilterChip(
                                selected = uiState.sort == sort,
                                onClick = { onSortChange(sort) },
                                label = { Text(sort.label) },
                                modifier = Modifier.testTag("sort_chip_${sort.name.lowercase()}"),
                            )
                        }
                    }
                }

                if (uiState.books.isEmpty()) {
                    item {
                        EmptyStudioCard(
                            title = if (uiState.searchQuery.isBlank()) "Your bookshelf is waiting" else "No matching books",
                            body = if (uiState.searchQuery.isBlank()) {
                                "Import a German EPUB, TXT, HTML, or selectable-text PDF using the button below. Original files stay strictly on your device."
                            } else {
                                "Try a different title or author search query."
                            },
                            icon = Icons.Rounded.LibraryBooks,
                            action = {
                                if (uiState.searchQuery.isBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = { filePickerLauncher.launch(supportedMimeTypes) },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.testTag("empty_import_book_button"),
                                        ) {
                                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Import Book")
                                        }
                                        OutlinedButton(
                                            onClick = onAddStarterBook,
                                            shape = RoundedCornerShape(14.dp),
                                        ) {
                                            Text("Load Classic")
                                        }
                                    }
                                }
                            },
                        )
                    }
                } else {
                    items(uiState.books, key = { it.id }) { book ->
                        LibraryBookCard(
                            book = book,
                            onOpen = { onOpenBook(book.id) },
                            onToggleCompleted = { onToggleCompleted(book) },
                            onDeleteRequest = { bookToDelete = book },
                        )
                    }
                }
            }
        }
    }

    if (bookToDelete != null) {
        val target = bookToDelete!!
        AlertDialog(
            onDismissRequest = { bookToDelete = null },
            title = { Text("Remove \"${target.title}\"?") },
            text = { Text("This deletes the book entry, bookmarks, and reading sessions inside Lesezeit. Your original file on disk stays untouched.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteBook(target.id)
                        bookToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_book_button"),
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { bookToDelete = null }) { Text("Cancel") }
            },
        )
    }

    if (uiState.ocrWarningFile != null) {
        AlertDialog(
            onDismissRequest = onDismissOcrWarning,
            title = { Text("Scanned PDF Detected") },
            text = {
                Text(
                    "\"${uiState.ocrWarningFile}\" (${uiState.ocrWarningPages} pages) appears to contain scanned images rather than selectable text. Optical Character Recognition (OCR) is required before Lesezeit can import it for reading, translation, and speech."
                )
            },
            confirmButton = {
                TextButton(onClick = onDismissOcrWarning) { Text("Understood") }
            },
        )
    }
}

@Composable
private fun LibraryBookCard(
    book: BookEntity,
    onOpen: () -> Unit,
    onToggleCompleted: () -> Unit,
    onDeleteRequest: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    PressScaleCard(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_book_card_${book.id}"),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BookCoverArt(
                book = book,
                modifier = Modifier.width(74.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = book.author.ifBlank { "German Book" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        label = "${book.totalChapters} ch · ${book.totalWords} words",
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (book.completed) {
                        StatusPill(
                            label = "Done",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (book.progressPercentage / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                    strokeCap = StrokeCap.Round,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${book.progressPercentage.toInt()}% · ${ReadingProgressManager.lastReadLabel(book.lastReadAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("book_menu_${book.id}"),
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Book options")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (book.completed) "Mark in progress" else "Mark completed") },
                        leadingIcon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onToggleCompleted()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete book", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDeleteRequest()
                        },
                    )
                }
            }
        }
    }
}
