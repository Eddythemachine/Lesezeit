package com.example.data

import android.content.Context
import com.example.data.database.LesezeitDatabase
import com.example.data.preferences.UserPreferencesDataStore
import com.example.data.repositories.BookRepository
import com.example.data.repositories.ReadingRepository
import com.example.data.repositories.StatisticsRepository
import com.example.data.repositories.VocabularyRepository
import com.example.services.bookimport.BookImportManager
import com.example.services.sync.SyncRepository
import com.example.services.translation.TranslationManager
import com.example.services.tts.NeuTTSMiniEngine
import com.example.services.tts.SpeechEngine
import com.example.services.tts.SpeechPlaybackManager
import com.example.services.tts.SpeechQueueManager
import com.example.services.tts.SpeechSettingsRepository
import com.example.services.tts.TTSModelManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: LesezeitDatabase = LesezeitDatabase.getInstance(appContext)
    val preferencesDataStore = UserPreferencesDataStore(appContext)

    val bookRepository = BookRepository(
        bookDao = database.bookDao(),
        chapterDao = database.chapterDao(),
        bookmarkDao = database.bookmarkDao(),
    )
    val vocabularyRepository = VocabularyRepository(
        vocabularyDao = database.vocabularyDao(),
        activityDao = database.readingActivityDao(),
    )
    val readingRepository = ReadingRepository(
        activityDao = database.readingActivityDao(),
    )
    val statisticsRepository = StatisticsRepository(
        bookDao = database.bookDao(),
        vocabularyDao = database.vocabularyDao(),
        activityDao = database.readingActivityDao(),
        achievementDao = database.achievementDao(),
    )

    val bookImportManager = BookImportManager(appContext)
    val translationManager = TranslationManager()

    val ttsModelManager = TTSModelManager(appContext)
    val speechPlaybackManager = SpeechPlaybackManager()
    val speechQueueManager = SpeechQueueManager()
    val speechSettingsRepository = SpeechSettingsRepository(preferencesDataStore)
    val speechEngine: SpeechEngine = NeuTTSMiniEngine(ttsModelManager, speechPlaybackManager)

    val syncRepository: SyncRepository by lazy {
        SyncRepository(
            context = appContext,
            bookRepository = bookRepository,
            vocabularyRepository = vocabularyRepository,
            readingRepository = readingRepository,
            statisticsRepository = statisticsRepository,
            preferencesDataStore = preferencesDataStore,
        )
    }
}
