package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.entities.BookEntity
import com.example.data.repositories.BookRepository
import com.example.data.repositories.StatisticsRepository
import com.example.services.bookimport.BookImportManager
import com.example.services.bookimport.BookImportResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibrarySort(val label: String) {
    RECENT("Recent"),
    TITLE("Title"),
    PROGRESS("Progress"),
}

data class LibraryUiState(
    val books: List<BookEntity> = emptyList(),
    val searchQuery: String = "",
    val sort: LibrarySort = LibrarySort.RECENT,
    val isImporting: Boolean = false,
    val importMessage: String? = null,
    val ocrWarningFile: String? = null,
    val ocrWarningPages: Int = 0,
)

class LibraryViewModel(
    private val bookRepository: BookRepository,
    private val statisticsRepository: StatisticsRepository,
    private val bookImportManager: BookImportManager,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _sort = MutableStateFlow(LibrarySort.RECENT)
    private val _isImporting = MutableStateFlow(false)
    private val _importMessage = MutableStateFlow<String?>(null)
    private val _ocrWarning = MutableStateFlow<Pair<String, Int>?>(null)

    val uiState: StateFlow<LibraryUiState> = combine(
        bookRepository.allBooks,
        _searchQuery,
        _sort,
        _isImporting,
        combine(_importMessage, _ocrWarning) { msg, ocr -> msg to ocr },
    ) { allBooks, query, sort, importing, msgPair ->
        val filtered = if (query.isBlank()) {
            allBooks
        } else {
            val q = query.trim().lowercase()
            allBooks.filter {
                it.title.lowercase().contains(q) || it.author.lowercase().contains(q)
            }
        }
        val sorted = when (sort) {
            LibrarySort.TITLE -> filtered.sortedBy { it.title.lowercase() }
            LibrarySort.PROGRESS -> filtered.sortedByDescending { it.progressPercentage }
            LibrarySort.RECENT -> filtered.sortedByDescending {
                if (it.lastReadAt > 0L) it.lastReadAt else it.dateImported
            }
        }
        LibraryUiState(
            books = sorted,
            searchQuery = query,
            sort = sort,
            isImporting = importing,
            importMessage = msgPair.first,
            ocrWarningFile = msgPair.second?.first,
            ocrWarningPages = msgPair.second?.second ?: 0,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LibraryUiState(),
    )

    fun onSearchChange(query: String) {
        _searchQuery.value = query
    }

    fun onSortChange(sort: LibrarySort) {
        _sort.value = sort
    }

    fun importBook(uri: Uri, onImported: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isImporting.value = true
            _importMessage.value = null
            _ocrWarning.value = null
            when (val result = bookImportManager.importFromUri(uri)) {
                is BookImportResult.Success -> {
                    bookRepository.saveImportedBook(result.payload)
                    statisticsRepository.recalculateAchievements()
                    _importMessage.value = "Imported \"${result.payload.book.title}\" (${result.payload.book.totalChapters} chapters)."
                    onImported(result.payload.book.id)
                }
                is BookImportResult.OcrRequired -> {
                    _ocrWarning.value = result.fileName to result.pageCount
                }
                is BookImportResult.Error -> {
                    _importMessage.value = result.message
                }
            }
            _isImporting.value = false
        }
    }

    fun addStarterBook(onImported: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isImporting.value = true
            val payload = bookImportManager.createStarterPublicDomainBook()
            bookRepository.saveImportedBook(payload)
            statisticsRepository.recalculateAchievements()
            _importMessage.value = "Added public-domain German excerpt: ${payload.book.title}."
            _isImporting.value = false
            onImported(payload.book.id)
        }
    }

    fun toggleCompleted(book: BookEntity) {
        viewModelScope.launch {
            bookRepository.setBookCompleted(book.id, !book.completed)
            statisticsRepository.recalculateAchievements()
        }
    }

    fun deleteBook(bookId: String) {
        viewModelScope.launch {
            bookRepository.deleteBook(bookId)
            statisticsRepository.recalculateAchievements()
            _importMessage.value = "Book removed from your library."
        }
    }

    fun clearMessage() {
        _importMessage.value = null
    }

    fun dismissOcrWarning() {
        _ocrWarning.value = null
    }
}
