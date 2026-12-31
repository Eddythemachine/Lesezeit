package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.entities.BookEntity
import com.example.data.entities.BookmarkEntity
import com.example.data.entities.ChapterEntity
import com.example.data.preferences.ReaderTheme
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesDataStore
import com.example.data.repositories.BookRepository
import com.example.data.repositories.ReadingRepository
import com.example.data.repositories.SaveVocabResult
import com.example.data.repositories.StatisticsRepository
import com.example.data.repositories.VocabularyRepository
import com.example.services.statistics.ReadingProgressManager
import com.example.services.translation.TranslationManager
import com.example.services.translation.TranslationModelStatus
import com.example.services.translation.TranslationResult
import com.example.services.tts.SpeechEngine
import com.example.services.tts.SpeechQueueManager
import com.example.services.tts.SpeechStatus
import com.example.utils.GermanTextUtils
import com.example.utils.SentenceSegment
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LookupSheetState(
    val sourceText: String,
    val contextSentence: String,
    val isParagraph: Boolean = false,
    val isLoading: Boolean = true,
    val translatedText: String? = null,
    val modelMissingMessage: String? = null,
    val errorMessage: String? = null,
    val savedStatusMessage: String? = null,
)

data class ReaderUiState(
    val book: BookEntity? = null,
    val chapters: List<ChapterEntity> = emptyList(),
    val currentChapterIndex: Int = 0,
    val currentChapter: ChapterEntity? = null,
    val sentences: List<SentenceSegment> = emptyList(),
    val activeSentenceIndex: Int = -1,
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val speechStatus: SpeechStatus = SpeechStatus(),
    val translationStatus: TranslationModelStatus = TranslationModelStatus(),
    val lookupSheet: LookupSheetState? = null,
    val snackMessage: String? = null,
    val sessionSeconds: Int = 0,
)

class ReaderViewModel(
    private val bookRepository: BookRepository,
    private val vocabularyRepository: VocabularyRepository,
    private val readingRepository: ReadingRepository,
    private val statisticsRepository: StatisticsRepository,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val translationManager: TranslationManager,
    private val speechEngine: SpeechEngine,
    private val speechQueueManager: SpeechQueueManager,
) : ViewModel() {

    private val _activeBookId = MutableStateFlow<String?>(null)
    private val _book = MutableStateFlow<BookEntity?>(null)
    private val _chapters = MutableStateFlow<List<ChapterEntity>>(emptyList())
    private val _currentChapterIndex = MutableStateFlow(0)
    private val _bookmarks = MutableStateFlow<List<BookmarkEntity>>(emptyList())
    private val _sentences = MutableStateFlow<List<SentenceSegment>>(emptyList())
    private val _lookupSheet = MutableStateFlow<LookupSheetState?>(null)
    private val _snackMessage = MutableStateFlow<String?>(null)
    private val _sessionSeconds = MutableStateFlow(0)

    private var bookJobs = mutableListOf<Job>()
    private var timerJob: Job? = null
    private var playbackJob: Job? = null
    private var sessionStartMillis: Long = 0L
    private var sessionAccumulatedSeconds: Int = 0
    private var sessionWordsRead: Int = 0
    private val visitedChapters = mutableSetOf<Int>()

    private data class ReaderContent(
        val book: BookEntity?,
        val chapters: List<ChapterEntity>,
        val chapterIdx: Int,
        val bookmarks: List<BookmarkEntity>,
        val sentences: List<SentenceSegment>,
    )

    val uiState: StateFlow<ReaderUiState> = combine(
        combine(_book, _chapters, _currentChapterIndex, _bookmarks, _sentences) { book, chapters, idx, bms, sents ->
            ReaderContent(book, chapters, idx, bms, sents)
        },
        preferencesDataStore.preferencesFlow,
        speechEngine.status,
        translationManager.status,
        combine(_lookupSheet, _snackMessage, _sessionSeconds) { lookup, snack, secs -> Triple(lookup, snack, secs) },
    ) { content, prefs, speech, trans, extras ->
        val safeChapter = content.chapters.getOrNull(content.chapterIdx)
        ReaderUiState(
            book = content.book,
            chapters = content.chapters,
            currentChapterIndex = content.chapterIdx,
            currentChapter = safeChapter,
            sentences = content.sentences,
            activeSentenceIndex = speech.currentSentenceIndex,
            bookmarks = content.bookmarks,
            preferences = prefs,
            speechStatus = speech,
            translationStatus = trans,
            lookupSheet = extras.first,
            snackMessage = extras.second,
            sessionSeconds = extras.third,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ReaderUiState(),
    )

    init {
        viewModelScope.launch {
            translationManager.refreshModelStatus()
            preferencesDataStore.preferencesFlow.collect { prefs ->
                speechEngine.setSpeed(prefs.ttsSpeed)
                if (_activeBookId.value == null && prefs.activeBookId != null) {
                    openBook(prefs.activeBookId)
                }
            }
        }
    }

    fun openBook(bookId: String) {
        if (_activeBookId.value == bookId && _book.value != null) return
        flushSessionToDatabase()
        stopAudio()
        bookJobs.forEach { it.cancel() }
        bookJobs.clear()
        visitedChapters.clear()
        _activeBookId.value = bookId

        viewModelScope.launch {
            preferencesDataStore.setActiveBookId(bookId)
            val book = bookRepository.getBookOnce(bookId) ?: return@launch
            val chapters = bookRepository.getChaptersOnce(bookId)
            _book.value = book
            _chapters.value = chapters
            val restoredIdx = book.currentChapter.coerceIn(0, (chapters.size - 1).coerceAtLeast(0))
            setChapterInternal(restoredIdx, savePosition = false)
            startReadingTimer(book.id)

            // Mark opened with fresh lastReadAt
            bookRepository.updateReadingPosition(
                bookId = book.id,
                chapterIndex = restoredIdx,
                textPosition = book.currentPosition,
                progressPercentage = book.progressPercentage,
                completed = book.completed,
            )
        }

        bookJobs.add(
            viewModelScope.launch {
                bookRepository.observeBookmarks(bookId).collect { _bookmarks.value = it }
            }
        )
        bookJobs.add(
            viewModelScope.launch {
                bookRepository.observeBook(bookId).collect { updated ->
                    if (updated != null) _book.value = updated
                }
            }
        )
    }

    fun ensureBookLoaded() {
        if (_activeBookId.value != null) return
        viewModelScope.launch {
            val all = bookRepository.getAllBooksOnce()
            val candidate = all.maxByOrNull { if (it.lastReadAt > 0L) it.lastReadAt else it.dateImported }
            if (candidate != null) openBook(candidate.id)
        }
    }

    private fun startReadingTimer(bookId: String) {
        timerJob?.cancel()
        sessionStartMillis = System.currentTimeMillis()
        sessionAccumulatedSeconds = 0
        sessionWordsRead = 0
        _sessionSeconds.value = 0

        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(5_000L)
                sessionAccumulatedSeconds += 5
                _sessionSeconds.value = sessionAccumulatedSeconds
                if (sessionAccumulatedSeconds % 30 == 0) {
                    val wordsDelta = sessionWordsRead
                    sessionWordsRead = 0
                    readingRepository.recordReadingProgress(
                        bookId = bookId,
                        startTime = System.currentTimeMillis() - 30_000L,
                        endTime = System.currentTimeMillis(),
                        durationSeconds = 30,
                        wordsRead = wordsDelta,
                    )
                    statisticsRepository.recalculateAchievements()
                }
            }
        }
    }

    fun flushSessionToDatabase() {
        val bookId = _activeBookId.value ?: return
        val remainderSecs = sessionAccumulatedSeconds % 30
        val words = sessionWordsRead
        sessionWordsRead = 0
        if (remainderSecs > 0 || words > 0) {
            val start = sessionStartMillis
            val end = System.currentTimeMillis()
            viewModelScope.launch {
                readingRepository.recordReadingProgress(
                    bookId = bookId,
                    startTime = if (start > 0L) start else end - remainderSecs * 1000L,
                    endTime = end,
                    durationSeconds = remainderSecs,
                    wordsRead = words,
                )
                statisticsRepository.recalculateAchievements()
            }
        }
    }

    fun pauseTimer() {
        timerJob?.cancel()
        timerJob = null
        flushSessionToDatabase()
    }

    fun resumeTimer() {
        val bookId = _activeBookId.value ?: return
        if (timerJob == null) startReadingTimer(bookId)
    }

    fun goToChapter(index: Int) {
        stopAudio()
        setChapterInternal(index, savePosition = true)
    }

    fun nextChapter() {
        val maxIdx = _chapters.value.lastIndex
        if (_currentChapterIndex.value < maxIdx) {
            goToChapter(_currentChapterIndex.value + 1)
        }
    }

    fun previousChapter() {
        if (_currentChapterIndex.value > 0) {
            goToChapter(_currentChapterIndex.value - 1)
        }
    }

    private fun setChapterInternal(index: Int, savePosition: Boolean) {
        val chapters = _chapters.value
        if (chapters.isEmpty()) return
        val safeIdx = index.coerceIn(0, chapters.lastIndex)
        _currentChapterIndex.value = safeIdx
        val chapter = chapters[safeIdx]
        speechQueueManager.loadChapterText(chapter.content, startIndex = 0)
        _sentences.value = speechQueueManager.state.value.segments

        if (visitedChapters.add(safeIdx)) {
            sessionWordsRead += chapter.wordCount
        }
        if (savePosition) {
            onScrollProgressChanged(0f, 0)
        }
    }

    fun onScrollProgressChanged(fractionInChapter: Float, firstVisibleItemIndex: Int) {
        val book = _book.value ?: return
        val chapters = _chapters.value
        if (chapters.isEmpty()) return
        val progress = ReadingProgressManager.calculateBookProgress(
            chapterWordCounts = chapters.map { it.wordCount },
            currentChapterIndex = _currentChapterIndex.value,
            scrollFractionInChapter = fractionInChapter,
        )
        viewModelScope.launch {
            bookRepository.updateReadingPosition(
                bookId = book.id,
                chapterIndex = _currentChapterIndex.value,
                textPosition = firstVisibleItemIndex,
                progressPercentage = progress,
                completed = progress >= 99.5f,
            )
            if (progress >= 99.5f) statisticsRepository.recalculateAchievements()
        }
    }

    fun toggleBookmarkAtCurrentChapter() {
        val book = _book.value ?: return
        val chapter = _chapters.value.getOrNull(_currentChapterIndex.value) ?: return
        val existing = _bookmarks.value.firstOrNull { it.chapterIndex == chapter.chapterIndex }
        viewModelScope.launch {
            if (existing != null) {
                bookRepository.deleteBookmark(existing.id)
                _snackMessage.value = "Bookmark removed."
            } else {
                val snippet = chapter.content.lineSequence().firstOrNull { it.isNotBlank() }?.take(120) ?: chapter.title
                bookRepository.addBookmark(book.id, chapter.chapterIndex, book.currentPosition, snippet)
                _snackMessage.value = "Bookmark saved for ${chapter.title}."
            }
        }
    }

    fun jumpToBookmark(bookmark: BookmarkEntity) {
        goToChapter(bookmark.chapterIndex)
    }

    fun deleteBookmark(bookmarkId: String) {
        viewModelScope.launch { bookRepository.deleteBookmark(bookmarkId) }
    }

    // --- Translation & Vocabulary Lookup ---
    fun lookupText(text: String, contextSentence: String, isParagraph: Boolean = false) {
        val clean = if (isParagraph) text.trim() else GermanTextUtils.cleanWordForDisplay(text).ifBlank { text.trim() }
        if (clean.isEmpty()) return

        _lookupSheet.value = LookupSheetState(
            sourceText = clean,
            contextSentence = contextSentence.trim(),
            isParagraph = isParagraph,
            isLoading = true,
        )

        viewModelScope.launch {
            when (val res = translationManager.translateDeToEn(clean)) {
                is TranslationResult.Success -> {
                    _lookupSheet.value = _lookupSheet.value?.copy(
                        isLoading = false,
                        translatedText = res.translatedText,
                        modelMissingMessage = null,
                        errorMessage = null,
                    )
                }
                is TranslationResult.ModelMissing -> {
                    _lookupSheet.value = _lookupSheet.value?.copy(
                        isLoading = false,
                        modelMissingMessage = res.message,
                        errorMessage = null,
                    )
                }
                is TranslationResult.Error -> {
                    _lookupSheet.value = _lookupSheet.value?.copy(
                        isLoading = false,
                        errorMessage = res.message,
                    )
                }
            }
        }
    }

    fun downloadTranslationModelsAndRetry() {
        val current = _lookupSheet.value ?: return
        _lookupSheet.value = current.copy(isLoading = true, modelMissingMessage = null, errorMessage = null)
        viewModelScope.launch {
            val dl = translationManager.downloadModels()
            if (dl.isSuccess) {
                lookupText(current.sourceText, current.contextSentence, current.isParagraph)
            } else {
                _lookupSheet.value = _lookupSheet.value?.copy(
                    isLoading = false,
                    errorMessage = dl.exceptionOrNull()?.localizedMessage ?: "Download failed.",
                )
            }
        }
    }

    fun saveLookupToVocabulary(personalNote: String = "", customEnglishMeaning: String = "") {
        val sheet = _lookupSheet.value ?: return
        val meaning = customEnglishMeaning.ifBlank { sheet.translatedText.orEmpty() }
        val book = _book.value
        viewModelScope.launch {
            when (
                vocabularyRepository.saveWord(
                    germanWord = sheet.sourceText,
                    englishMeaning = meaning,
                    exampleSentence = sheet.contextSentence,
                    bookId = book?.id,
                    bookTitle = book?.title.orEmpty(),
                    personalNote = personalNote,
                )
            ) {
                is SaveVocabResult.Saved -> {
                    statisticsRepository.recalculateAchievements()
                    _lookupSheet.value = sheet.copy(savedStatusMessage = "Saved to your Vocabulary journal.")
                }
                is SaveVocabResult.Duplicate -> {
                    _lookupSheet.value = sheet.copy(savedStatusMessage = "Already saved in your Vocabulary.")
                }
                SaveVocabResult.Invalid -> {
                    _lookupSheet.value = sheet.copy(savedStatusMessage = "Could not save empty text.")
                }
            }
        }
    }

    fun dismissLookupSheet() {
        _lookupSheet.value = null
    }

    // --- NeuTTS Audio Playback ---
    fun togglePlayPause() {
        when (speechEngine.status.value.engineState) {
            com.example.services.tts.SpeechEngineState.PLAYING -> speechEngine.pause()
            com.example.services.tts.SpeechEngineState.PAUSED -> speechEngine.resume()
            else -> playFromSentence(speechQueueManager.state.value.currentIndex.coerceAtLeast(0))
        }
    }

    fun playFromSentence(index: Int) {
        val segments = _sentences.value
        if (segments.isEmpty()) {
            _snackMessage.value = "No readable sentences found in this chapter."
            return
        }
        playbackJob?.cancel()
        val safeStart = index.coerceIn(0, segments.lastIndex)
        speechQueueManager.jumpTo(safeStart)

        playbackJob = viewModelScope.launch {
            val continuous = uiState.value.preferences.continuousReading
            var seg = speechQueueManager.state.value.currentSegment
            while (seg != null && isActive) {
                val res = speechEngine.speakSentence(seg.text, seg.index, segments.size)
                if (res.isFailure) {
                    _snackMessage.value = res.exceptionOrNull()?.message
                        ?: "NeuTTS Mini 1 is not ready yet. Open Profile → German Neural Voice to set it up."
                    break
                }
                if (!continuous) break
                seg = speechQueueManager.next()
            }
        }
    }

    fun pronounceWord(word: String) {
        viewModelScope.launch {
            val res = speechEngine.speakWord(word)
            if (res.isFailure) {
                _snackMessage.value = res.exceptionOrNull()?.message
                    ?: "Install NeuTTS Mini 1 in German Neural Voice setup to hear pronunciation."
            }
        }
    }

    fun nextSentence() {
        val next = speechQueueManager.next() ?: return
        playFromSentence(next.index)
    }

    fun previousSentence() {
        val prev = speechQueueManager.previous() ?: return
        playFromSentence(prev.index)
    }

    fun stopAudio() {
        playbackJob?.cancel()
        playbackJob = null
        speechEngine.stop()
    }

    // --- Reader Styling Preferences ---
    fun setReaderTheme(theme: ReaderTheme) {
        viewModelScope.launch { preferencesDataStore.setReaderTheme(theme) }
    }

    fun setFontSize(sizeSp: Float) {
        viewModelScope.launch { preferencesDataStore.setFontSize(sizeSp) }
    }

    fun setLineSpacing(multiplier: Float) {
        viewModelScope.launch { preferencesDataStore.setLineSpacing(multiplier) }
    }

    fun setParagraphSpacing(dp: Float) {
        viewModelScope.launch { preferencesDataStore.setParagraphSpacing(dp) }
    }

    fun setTtsSpeed(speed: Float) {
        speechEngine.setSpeed(speed)
        viewModelScope.launch { preferencesDataStore.setTtsSpeed(speed) }
    }

    fun setSentenceHighlighting(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setSentenceHighlighting(enabled) }
    }

    fun setContinuousReading(enabled: Boolean) {
        viewModelScope.launch { preferencesDataStore.setContinuousReading(enabled) }
    }

    fun clearSnackMessage() {
        _snackMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        playbackJob?.cancel()
        flushSessionToDatabase()
        speechEngine.stop()
    }
}
