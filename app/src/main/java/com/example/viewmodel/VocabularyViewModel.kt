package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.entities.VocabularyWordEntity
import com.example.data.repositories.SaveVocabResult
import com.example.data.repositories.StatisticsRepository
import com.example.data.repositories.VocabularyRepository
import com.example.services.statistics.ReviewRating
import com.example.services.tts.SpeechEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class VocabFilter(val label: String) {
    ALL("All"),
    DUE("Due"),
    LEARNING("Learning"),
    REVIEWING("Reviewing"),
    LEARNED("Learned"),
}

enum class VocabSort(val label: String) {
    RECENT("Recent"),
    ALPHA("A–Z"),
}

data class VocabularyUiState(
    val words: List<VocabularyWordEntity> = emptyList(),
    val bookTitles: List<String> = emptyList(),
    val searchQuery: String = "",
    val filter: VocabFilter = VocabFilter.ALL,
    val selectedBookFilter: String? = null,
    val sort: VocabSort = VocabSort.RECENT,
    val totalCount: Int = 0,
    val dueCount: Int = 0,
    val learnedCount: Int = 0,
    val reviewingCount: Int = 0,
    val snackMessage: String? = null,
    // Flashcard session state
    val flashcardQueue: List<VocabularyWordEntity> = emptyList(),
    val currentCardIndex: Int = 0,
    val isCardFlipped: Boolean = false,
    val sessionReviewedCount: Int = 0,
    val sessionCompleted: Boolean = false,
)

class VocabularyViewModel(
    private val vocabularyRepository: VocabularyRepository,
    private val statisticsRepository: StatisticsRepository,
    private val speechEngine: SpeechEngine,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _filter = MutableStateFlow(VocabFilter.ALL)
    private val _bookFilter = MutableStateFlow<String?>(null)
    private val _sort = MutableStateFlow(VocabSort.RECENT)
    private val _snack = MutableStateFlow<String?>(null)

    private val _queue = MutableStateFlow<List<VocabularyWordEntity>>(emptyList())
    private val _cardIndex = MutableStateFlow(0)
    private val _flipped = MutableStateFlow(false)
    private val _reviewedCount = MutableStateFlow(0)
    private val _completed = MutableStateFlow(false)

    private data class FlashcardState(
        val queue: List<VocabularyWordEntity>,
        val idx: Int,
        val flipped: Boolean,
        val reviewed: Int,
        val done: Boolean,
    )

    private data class VocabFilters(
        val query: String,
        val filter: VocabFilter,
        val book: String?,
        val sort: VocabSort,
        val snack: String?,
    )

    val uiState: StateFlow<VocabularyUiState> = combine(
        vocabularyRepository.allWords,
        combine(_searchQuery, _filter, _bookFilter, _sort, _snack) { q, f, b, s, sn ->
            VocabFilters(q, f, b, s, sn)
        },
        combine(_queue, _cardIndex, _flipped, _reviewedCount, _completed) { queue, idx, fl, rev, done ->
            FlashcardState(queue, idx, fl, rev, done)
        },
    ) { allWords, filters, fc ->
        val now = System.currentTimeMillis()
        val dueList = allWords.filter { it.nextReviewDate <= now && it.reviewStatus != "LEARNED" }
        val filtered = allWords.filter { w ->
            val matchQuery = filters.query.isBlank() ||
                w.germanWord.lowercase().contains(filters.query.lowercase()) ||
                w.englishMeaning.lowercase().contains(filters.query.lowercase())
            val matchStatus = when (filters.filter) {
                VocabFilter.ALL -> true
                VocabFilter.DUE -> w.nextReviewDate <= now && w.reviewStatus != "LEARNED"
                VocabFilter.LEARNING -> w.reviewStatus == "NEW" || w.reviewStatus == "LEARNING"
                VocabFilter.REVIEWING -> w.reviewStatus == "REVIEWING"
                VocabFilter.LEARNED -> w.reviewStatus == "LEARNED"
            }
            val matchBook = filters.book == null || w.bookTitle == filters.book
            matchQuery && matchStatus && matchBook
        }
        val sorted = when (filters.sort) {
            VocabSort.ALPHA -> filtered.sortedBy { it.germanWord.lowercase() }
            VocabSort.RECENT -> filtered.sortedByDescending { it.dateAdded }
        }
        VocabularyUiState(
            words = sorted,
            bookTitles = allWords.mapNotNull { it.bookTitle.takeIf { t -> t.isNotBlank() } }.distinct().sorted(),
            searchQuery = filters.query,
            filter = filters.filter,
            selectedBookFilter = filters.book,
            sort = filters.sort,
            totalCount = allWords.size,
            dueCount = dueList.size,
            learnedCount = allWords.count { it.reviewStatus == "LEARNED" },
            reviewingCount = allWords.count { it.reviewStatus in setOf("LEARNING", "REVIEWING") },
            snackMessage = filters.snack,
            flashcardQueue = fc.queue,
            currentCardIndex = fc.idx,
            isCardFlipped = fc.flipped,
            sessionReviewedCount = fc.reviewed,
            sessionCompleted = fc.done,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = VocabularyUiState(),
    )

    fun onSearchChange(q: String) { _searchQuery.value = q }
    fun onFilterChange(f: VocabFilter) { _filter.value = f }
    fun onBookFilterChange(b: String?) { _bookFilter.value = b }
    fun onSortChange(s: VocabSort) { _sort.value = s }

    fun addManualWord(german: String, english: String, example: String, note: String) {
        viewModelScope.launch {
            when (
                vocabularyRepository.saveWord(
                    germanWord = german,
                    englishMeaning = english,
                    exampleSentence = example,
                    bookId = null,
                    bookTitle = "Personal Journal",
                    personalNote = note,
                )
            ) {
                is SaveVocabResult.Saved -> {
                    statisticsRepository.recalculateAchievements()
                    _snack.value = "Added \"$german\" to your journal."
                }
                is SaveVocabResult.Duplicate -> _snack.value = "\"$german\" is already saved."
                SaveVocabResult.Invalid -> _snack.value = "Please enter a German word."
            }
        }
    }

    fun updateNote(word: VocabularyWordEntity, note: String) {
        viewModelScope.launch {
            vocabularyRepository.updateNote(word, note)
            _snack.value = "Note updated."
        }
    }

    fun markLearned(word: VocabularyWordEntity) {
        viewModelScope.launch {
            vocabularyRepository.markAsLearned(word)
            _snack.value = "Marked \"${word.germanWord}\" as learned."
        }
    }

    fun deleteWord(wordId: String) {
        viewModelScope.launch {
            vocabularyRepository.deleteWord(wordId)
            _snack.value = "Word removed."
        }
    }

    fun pronounce(word: String) {
        viewModelScope.launch {
            val res = speechEngine.speakWord(word)
            if (res.isFailure) {
                _snack.value = res.exceptionOrNull()?.message
                    ?: "Open Profile → German Neural Voice to install NeuTTS Mini 1."
            }
        }
    }

    fun startFlashcardSession() {
        viewModelScope.launch {
            val due = vocabularyRepository.getDueWordsOnce()
            val queue = if (due.isNotEmpty()) due else vocabularyRepository.getAllWordsOnce().take(20)
            _queue.value = queue
            _cardIndex.value = 0
            _flipped.value = false
            _reviewedCount.value = 0
            _completed.value = queue.isEmpty()
        }
    }

    fun flipCard() {
        _flipped.value = !_flipped.value
    }

    fun rateCurrentCard(rating: ReviewRating) {
        val currentList = _queue.value
        val idx = _cardIndex.value
        val card = currentList.getOrNull(idx) ?: return

        viewModelScope.launch {
            val updated = vocabularyRepository.reviewWord(card, rating)
            statisticsRepository.recalculateAchievements()
            _reviewedCount.value += 1
            _flipped.value = false

            // Words marked AGAIN return later in the same session
            val nextList = currentList.toMutableList()
            if (rating == ReviewRating.AGAIN) {
                nextList.add(updated)
                _queue.value = nextList
            }
            if (idx + 1 >= nextList.size) {
                _completed.value = true
            } else {
                _cardIndex.value = idx + 1
            }
        }
    }

    fun clearSnack() { _snack.value = null }
}
