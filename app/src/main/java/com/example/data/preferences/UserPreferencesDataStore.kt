package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lesezeit_preferences")

enum class ReaderTheme(val label: String) {
    LIGHT("Cream"),
    SEPIA("Sepia"),
    DARK("Night"),
}

enum class GermanLevel(val code: String, val label: String) {
    A1("A1", "Beginner"),
    A2("A2", "Elementary"),
    B1("B1", "Intermediate"),
    B2("B2", "Upper Intermediate"),
    C1("C1", "Advanced"),
    C2("C2", "Mastery"),
}

data class UserPreferences(
    val appDarkTheme: Boolean = false,
    val readerTheme: ReaderTheme = ReaderTheme.LIGHT,
    val fontSizeSp: Float = 19f,
    val lineSpacingMultiplier: Float = 1.55f,
    val paragraphSpacingDp: Float = 14f,
    val ttsSpeed: Float = 1.0f,
    val continuousReading: Boolean = true,
    val sentenceHighlighting: Boolean = true,
    val dailyReadingGoalMinutes: Int = 20,
    val dailyVocabularyGoal: Int = 10,
    val germanLevel: GermanLevel = GermanLevel.B1,
    val activeBookId: String? = null,
    val lastSyncAtMillis: Long = 0L,
)

class UserPreferencesDataStore(private val context: Context) {
    private object Keys {
        val APP_DARK_THEME = booleanPreferencesKey("app_dark_theme")
        val READER_THEME = stringPreferencesKey("reader_theme")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_SPACING = floatPreferencesKey("line_spacing")
        val PARAGRAPH_SPACING = floatPreferencesKey("paragraph_spacing")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val CONTINUOUS_READING = booleanPreferencesKey("continuous_reading")
        val SENTENCE_HIGHLIGHTING = booleanPreferencesKey("sentence_highlighting")
        val DAILY_READING_GOAL_MIN = intPreferencesKey("daily_reading_goal_minutes")
        val DAILY_VOCAB_GOAL = intPreferencesKey("daily_vocab_goal")
        val GERMAN_LEVEL = stringPreferencesKey("german_level")
        val ACTIVE_BOOK_ID = stringPreferencesKey("active_book_id")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val themeName = prefs[Keys.READER_THEME] ?: ReaderTheme.LIGHT.name
        val levelName = prefs[Keys.GERMAN_LEVEL] ?: GermanLevel.B1.name
        UserPreferences(
            appDarkTheme = prefs[Keys.APP_DARK_THEME] ?: false,
            readerTheme = ReaderTheme.entries.firstOrNull { it.name == themeName } ?: ReaderTheme.LIGHT,
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 19f).coerceIn(13f, 32f),
            lineSpacingMultiplier = (prefs[Keys.LINE_SPACING] ?: 1.55f).coerceIn(1.2f, 2.4f),
            paragraphSpacingDp = (prefs[Keys.PARAGRAPH_SPACING] ?: 14f).coerceIn(4f, 32f),
            ttsSpeed = (prefs[Keys.TTS_SPEED] ?: 1.0f).coerceIn(0.6f, 2.0f),
            continuousReading = prefs[Keys.CONTINUOUS_READING] ?: true,
            sentenceHighlighting = prefs[Keys.SENTENCE_HIGHLIGHTING] ?: true,
            dailyReadingGoalMinutes = (prefs[Keys.DAILY_READING_GOAL_MIN] ?: 20).coerceIn(5, 240),
            dailyVocabularyGoal = (prefs[Keys.DAILY_VOCAB_GOAL] ?: 10).coerceIn(1, 100),
            germanLevel = GermanLevel.entries.firstOrNull { it.name == levelName } ?: GermanLevel.B1,
            activeBookId = prefs[Keys.ACTIVE_BOOK_ID],
            lastSyncAtMillis = prefs[Keys.LAST_SYNC_AT] ?: 0L,
        )
    }

    suspend fun setAppDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.APP_DARK_THEME] = enabled }
    }

    suspend fun setReaderTheme(theme: ReaderTheme) {
        context.dataStore.edit { it[Keys.READER_THEME] = theme.name }
    }

    suspend fun setFontSize(sizeSp: Float) {
        context.dataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(13f, 32f) }
    }

    suspend fun setLineSpacing(multiplier: Float) {
        context.dataStore.edit { it[Keys.LINE_SPACING] = multiplier.coerceIn(1.2f, 2.4f) }
    }

    suspend fun setParagraphSpacing(dp: Float) {
        context.dataStore.edit { it[Keys.PARAGRAPH_SPACING] = dp.coerceIn(4f, 32f) }
    }

    suspend fun setTtsSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.TTS_SPEED] = speed.coerceIn(0.6f, 2.0f) }
    }

    suspend fun setContinuousReading(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CONTINUOUS_READING] = enabled }
    }

    suspend fun setSentenceHighlighting(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SENTENCE_HIGHLIGHTING] = enabled }
    }

    suspend fun setDailyReadingGoalMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.DAILY_READING_GOAL_MIN] = minutes.coerceIn(5, 240) }
    }

    suspend fun setDailyVocabularyGoal(count: Int) {
        context.dataStore.edit { it[Keys.DAILY_VOCAB_GOAL] = count.coerceIn(1, 100) }
    }

    suspend fun setGermanLevel(level: GermanLevel) {
        context.dataStore.edit { it[Keys.GERMAN_LEVEL] = level.name }
    }

    suspend fun setActiveBookId(bookId: String?) {
        context.dataStore.edit {
            if (bookId == null) it.remove(Keys.ACTIVE_BOOK_ID) else it[Keys.ACTIVE_BOOK_ID] = bookId
        }
    }

    suspend fun setLastSyncAt(timestamp: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_AT] = timestamp }
    }

    suspend fun applySyncedPreferences(prefs: UserPreferences) {
        context.dataStore.edit {
            it[Keys.READER_THEME] = prefs.readerTheme.name
            it[Keys.FONT_SIZE_SP] = prefs.fontSizeSp.coerceIn(13f, 32f)
            it[Keys.LINE_SPACING] = prefs.lineSpacingMultiplier.coerceIn(1.2f, 2.4f)
            it[Keys.PARAGRAPH_SPACING] = prefs.paragraphSpacingDp.coerceIn(4f, 32f)
            it[Keys.TTS_SPEED] = prefs.ttsSpeed.coerceIn(0.6f, 2.0f)
            it[Keys.CONTINUOUS_READING] = prefs.continuousReading
            it[Keys.SENTENCE_HIGHLIGHTING] = prefs.sentenceHighlighting
            it[Keys.DAILY_READING_GOAL_MIN] = prefs.dailyReadingGoalMinutes.coerceIn(5, 240)
            it[Keys.DAILY_VOCAB_GOAL] = prefs.dailyVocabularyGoal.coerceIn(1, 100)
            it[Keys.GERMAN_LEVEL] = prefs.germanLevel.name
        }
    }
}
