package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.entities.AchievementEntity
import com.example.data.entities.BookEntity
import com.example.data.entities.DailyActivityEntity
import com.example.data.preferences.GermanLevel
import com.example.data.preferences.ReaderTheme
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesDataStore
import com.example.data.repositories.BookRepository
import com.example.data.repositories.ReadingRepository
import com.example.data.repositories.StatisticsRepository
import com.example.data.repositories.VocabularyRepository
import com.example.services.statistics.ReadingProgressManager
import com.example.services.sync.SyncRepository
import com.example.services.translation.TranslationManager
import com.example.services.translation.TranslationModelStatus
import com.example.services.tts.SpeechEngine
import com.example.services.tts.SpeechStatus
import com.example.services.tts.TTSModelManager
import com.example.services.tts.TTSModelStatus
import com.example.utils.ExportUtils
import com.example.utils.GermanTextUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StatisticsSnapshot(
    val totalReadingSeconds: Int = 0,
    val totalWordsRead: Int = 0,
    val booksOpened: Int = 0,
    val booksCompleted: Int = 0,
    val chaptersCompleted: Int = 0,
    val totalVocabSaved: Int = 0,
    val totalVocabReviewed: Int = 0,
    val currentStreakDays: Int = 0,
    val lastReadingDate: String = "—",
    val avgSessionSeconds: Int = 0,
    val weeklyBars: List<DailyBarPoint> = emptyList(),
    val monthlyBars: List<DailyBarPoint> = emptyList(),
    val vocabGrowthBars: List<DailyBarPoint> = emptyList(),
    val streakCalendarDates: Set<String> = emptySet(),
)

data class ProfileUiState(
    val preferences: UserPreferences = UserPreferences(),
    val stats: StatisticsSnapshot = StatisticsSnapshot(),
    val achievements: List<AchievementEntity> = emptyList(),
    val ttsModelStatus: TTSModelStatus = TTSModelStatus(),
    val speechStatus: SpeechStatus = SpeechStatus(),
    val translationStatus: TranslationModelStatus = TranslationModelStatus(),
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
)

class ProfileViewModel(
    private val bookRepository: BookRepository,
    private val vocabularyRepository: VocabularyRepository,
    private val readingRepository: ReadingRepository,
    private val statisticsRepository: StatisticsRepository,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val ttsModelManager: TTSModelManager,
    private val speechEngine: SpeechEngine,
    private val translationManager: TranslationManager,
    private val syncRepository: SyncRepository,
) : ViewModel() {

    private val _isSyncing = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)

    private data class CoreStatsInput(
        val books: List<BookEntity>,
        val activities: List<DailyActivityEntity>,
        val sessionCount: Int,
        val vocabCount: Int,
    )

    val uiState: StateFlow<ProfileUiState> = combine(
        combine(
            bookRepository.allBooks,
            readingRepository.allDailyActivity,
            readingRepository.allSessions,
            vocabularyRepository.totalCount,
        ) { books, acts, sessions, vocab ->
            CoreStatsInput(books, acts, sessions.size, vocab)
        },
        preferencesDataStore.preferencesFlow,
        statisticsRepository.allAchievements,
        combine(ttsModelManager.status, speechEngine.status, translationManager.status) { m, sp, tr ->
            Triple(m, sp, tr)
        },
        combine(_isSyncing, _statusMessage) { syncing, msg -> syncing to msg },
    ) { core, prefs, achievements, engines, syncPair ->
        val actMap = core.activities.associateBy { it.date }
        val totalSeconds = core.activities.sumOf { it.readingTimeSeconds }
        val totalWords = core.activities.sumOf { it.wordsRead }
        val totalReviewed = core.activities.sumOf { it.vocabularyReviewed }
        val streak = ReadingProgressManager.calculateCurrentStreak(core.activities)
        val lastActiveDate = core.activities.firstOrNull { it.readingTimeSeconds > 0 || it.wordsRead > 0 }?.date ?: "—"
        val avgSession = if (core.sessionCount > 0) totalSeconds / core.sessionCount else 0

        val weekly = GermanTextUtils.lastNDaysIso(7).map { iso ->
            val a = actMap[iso]
            DailyBarPoint(iso, GermanTextUtils.dayShortLabel(iso), (a?.readingTimeSeconds ?: 0) / 60f, a?.wordsRead ?: 0)
        }
        val monthly = GermanTextUtils.lastNDaysIso(30).mapIndexed { i, iso ->
            val a = actMap[iso]
            DailyBarPoint(iso, if (i % 5 == 0) iso.takeLast(2) else "", (a?.readingTimeSeconds ?: 0) / 60f, a?.wordsRead ?: 0)
        }
        var cumulative = 0
        val vocabGrowth = GermanTextUtils.lastNDaysIso(14).map { iso ->
            cumulative += actMap[iso]?.vocabularyAdded ?: 0
            DailyBarPoint(iso, iso.takeLast(2), cumulative.toFloat(), cumulative)
        }

        val streakDates = core.activities
            .filter { it.readingTimeSeconds > 0 || it.wordsRead > 0 || it.vocabularyReviewed > 0 }
            .map { it.date }
            .toSet()

        ProfileUiState(
            preferences = prefs,
            stats = StatisticsSnapshot(
                totalReadingSeconds = totalSeconds,
                totalWordsRead = totalWords,
                booksOpened = core.books.count { it.lastReadAt > 0L },
                booksCompleted = core.books.count { it.completed },
                chaptersCompleted = core.books.sumOf { if (it.completed) it.totalChapters else it.currentChapter },
                totalVocabSaved = core.vocabCount,
                totalVocabReviewed = totalReviewed,
                currentStreakDays = streak,
                lastReadingDate = lastActiveDate,
                avgSessionSeconds = avgSession,
                weeklyBars = weekly,
                monthlyBars = monthly,
                vocabGrowthBars = vocabGrowth,
                streakCalendarDates = streakDates,
            ),
            achievements = achievements,
            ttsModelStatus = engines.first,
            speechStatus = engines.second,
            translationStatus = engines.third,
            isSyncing = syncPair.first,
            statusMessage = syncPair.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ProfileUiState(),
    )

    init {
        viewModelScope.launch {
            ttsModelManager.refreshStatus()
            translationManager.refreshModelStatus()
            statisticsRepository.recalculateAchievements()
        }
    }

    // --- Preferences ---
    fun setAppDarkTheme(enabled: Boolean) { viewModelScope.launch { preferencesDataStore.setAppDarkTheme(enabled) } }
    fun setReaderTheme(theme: ReaderTheme) { viewModelScope.launch { preferencesDataStore.setReaderTheme(theme) } }
    fun setFontSize(sizeSp: Float) { viewModelScope.launch { preferencesDataStore.setFontSize(sizeSp) } }
    fun setLineSpacing(mult: Float) { viewModelScope.launch { preferencesDataStore.setLineSpacing(mult) } }
    fun setDailyReadingGoal(mins: Int) { viewModelScope.launch { preferencesDataStore.setDailyReadingGoalMinutes(mins) } }
    fun setDailyVocabGoal(count: Int) { viewModelScope.launch { preferencesDataStore.setDailyVocabularyGoal(count) } }
    fun setGermanLevel(level: GermanLevel) { viewModelScope.launch { preferencesDataStore.setGermanLevel(level) } }
    fun setTtsSpeed(speed: Float) {
        speechEngine.setSpeed(speed)
        viewModelScope.launch { preferencesDataStore.setTtsSpeed(speed) }
    }
    fun setContinuousReading(enabled: Boolean) { viewModelScope.launch { preferencesDataStore.setContinuousReading(enabled) } }
    fun setSentenceHighlighting(enabled: Boolean) { viewModelScope.launch { preferencesDataStore.setSentenceHighlighting(enabled) } }

    // --- NeuTTS Model Actions ---
    fun downloadNeuTtsModels(hfToken: String?) {
        viewModelScope.launch {
            val res = ttsModelManager.downloadRequiredModels(hfToken)
            if (res.isSuccess) {
                _statusMessage.value = "NeuTTS Mini 1 Q8_0 model files installed and verified."
            } else {
                _statusMessage.value = res.exceptionOrNull()?.message ?: "Download failed."
            }
        }
    }

    fun cancelNeuTtsDownload() {
        ttsModelManager.cancelDownload()
    }

    fun importLocalModel(uri: Uri, targetFileName: String) {
        viewModelScope.launch {
            val res = ttsModelManager.importLocalModelFile(uri, targetFileName)
            _statusMessage.value = if (res.isSuccess) {
                "Imported $targetFileName successfully."
            } else {
                res.exceptionOrNull()?.message ?: "Import failed."
            }
        }
    }

    fun testNeuTtsVoice() {
        viewModelScope.launch {
            val sample = "Guten Tag! Willkommen in deinem ruhigen deutschen Lesestudio."
            val res = speechEngine.speakSentence(sample, 0, 1)
            if (res.isFailure) {
                _statusMessage.value = res.exceptionOrNull()?.message
                    ?: "Install model files and native libneutts.so to hear voice output."
            } else {
                _statusMessage.value = "Played local German voice sample."
            }
        }
    }

    fun deleteNeuTtsModels() {
        speechEngine.release()
        ttsModelManager.deleteAllModels()
        _statusMessage.value = "NeuTTS model files deleted from device."
    }

    // --- ML Kit Translation Actions ---
    fun downloadTranslationModels() {
        viewModelScope.launch {
            val res = translationManager.downloadModels()
            _statusMessage.value = if (res.isSuccess) {
                "Offline German–English translation models ready."
            } else {
                res.exceptionOrNull()?.message ?: "Translation model download failed."
            }
        }
    }

    fun deleteTranslationModels() {
        viewModelScope.launch {
            val res = translationManager.deleteModels()
            _statusMessage.value = if (res.isSuccess) "Translation models removed." else "Failed to remove models."
        }
    }

    // --- Cloud Sync ---
    fun syncWithCloud() {
        viewModelScope.launch {
            _isSyncing.value = true
            val res = syncRepository.syncAll()
            _isSyncing.value = false
            _statusMessage.value = if (res.isSuccess) {
                val s = res.getOrNull()!!
                "Synced (${s.uploadedCount} uploaded, ${s.downloadedCount} updated)."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Cloud sync failed."
            }
        }
    }

    // --- Exports ---
    fun exportVocabulary(context: Context) {
        viewModelScope.launch {
            val words = vocabularyRepository.getAllWordsOnce()
            if (words.isEmpty()) {
                _statusMessage.value = "No vocabulary words to export yet."
                return@launch
            }
            val res = ExportUtils.exportVocabularyCsv(context, words)
            res.onSuccess { file ->
                ExportUtils.shareExportFile(context, file, "text/csv", "Export Vocabulary (CSV)")
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Export failed."
            }
        }
    }

    fun exportStatistics(context: Context) {
        viewModelScope.launch {
            val acts = readingRepository.getAllDailyActivityOnce()
            val stats = uiState.value.stats
            val res = ExportUtils.exportStatisticsJson(
                context = context,
                totalReadingSeconds = stats.totalReadingSeconds,
                totalWordsRead = stats.totalWordsRead,
                booksCompleted = stats.booksCompleted,
                streakDays = stats.currentStreakDays,
                dailyActivities = acts,
            )
            res.onSuccess { file ->
                ExportUtils.shareExportFile(context, file, "application/json", "Export Statistics (JSON)")
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Export failed."
            }
        }
    }

    fun resetAllLearningData() {
        viewModelScope.launch {
            speechEngine.stop()
            vocabularyRepository.clearAll()
            readingRepository.clearAll()
            bookRepository.clearAll()
            statisticsRepository.resetAchievements()
            preferencesDataStore.setActiveBookId(null)
            _statusMessage.value = "All local learning data has been reset."
        }
    }

    fun clearMessage() { _statusMessage.value = null }
}
