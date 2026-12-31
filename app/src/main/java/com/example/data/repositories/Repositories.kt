package com.example.data.repositories

import com.example.data.dao.AchievementDao
import com.example.data.dao.BookDao
import com.example.data.dao.BookmarkDao
import com.example.data.dao.ChapterDao
import com.example.data.dao.ReadingActivityDao
import com.example.data.dao.VocabularyDao
import com.example.data.database.LesezeitDatabase
import com.example.data.entities.AchievementEntity
import com.example.data.entities.BookEntity
import com.example.data.entities.BookmarkEntity
import com.example.data.entities.ChapterEntity
import com.example.data.entities.DailyActivityEntity
import com.example.data.entities.ReadingSessionEntity
import com.example.data.entities.ReviewLogEntity
import com.example.data.entities.VocabularyWordEntity
import com.example.services.bookimport.ImportedBookPayload
import com.example.services.statistics.ReadingProgressManager
import com.example.services.statistics.ReviewRating
import com.example.services.statistics.SpacedRepetitionManager
import com.example.utils.GermanTextUtils
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class BookRepository(
    private val bookDao: BookDao,
    private val chapterDao: ChapterDao,
    private val bookmarkDao: BookmarkDao,
) {
    val allBooks: Flow<List<BookEntity>> = bookDao.observeAllBooks()
    val lastReadBook: Flow<BookEntity?> = bookDao.observeLastReadBook()
    val bookCount: Flow<Int> = bookDao.observeBookCount()
    val completedCount: Flow<Int> = bookDao.observeCompletedCount()

    fun observeBook(bookId: String): Flow<BookEntity?> = bookDao.observeBook(bookId)
    fun observeChapters(bookId: String): Flow<List<ChapterEntity>> = chapterDao.observeChapters(bookId)
    fun observeBookmarks(bookId: String): Flow<List<BookmarkEntity>> = bookmarkDao.observeBookmarksForBook(bookId)

    suspend fun getAllBooksOnce(): List<BookEntity> = bookDao.getAllBooksOnce()
    suspend fun getAllBookmarksOnce(): List<BookmarkEntity> = bookmarkDao.getAllBookmarksOnce()
    suspend fun getBookOnce(bookId: String): BookEntity? = bookDao.getBookOnce(bookId)
    suspend fun getChaptersOnce(bookId: String): List<ChapterEntity> = chapterDao.getChaptersOnce(bookId)

    suspend fun saveImportedBook(payload: ImportedBookPayload) {
        bookDao.upsertBook(payload.book)
        chapterDao.deleteChaptersForBook(payload.book.id)
        chapterDao.insertChapters(payload.chapters)
    }

    suspend fun upsertBookMetadata(book: BookEntity) {
        bookDao.upsertBook(book)
    }

    suspend fun updateReadingPosition(
        bookId: String,
        chapterIndex: Int,
        textPosition: Int,
        progressPercentage: Float,
        completed: Boolean,
    ) {
        bookDao.updateReadingPosition(
            bookId = bookId,
            chapter = chapterIndex,
            position = textPosition,
            progress = progressPercentage.coerceIn(0f, 100f),
            lastReadAt = System.currentTimeMillis(),
            completed = completed || progressPercentage >= 99.5f,
        )
    }

    suspend fun setBookCompleted(bookId: String, completed: Boolean) {
        bookDao.setBookCompleted(bookId, completed)
    }

    suspend fun deleteBook(bookId: String) {
        bookDao.deleteBookById(bookId)
    }

    suspend fun addBookmark(
        bookId: String,
        chapterIndex: Int,
        textPosition: Int,
        selectedText: String,
    ): BookmarkEntity {
        val bookmark = BookmarkEntity(
            id = UUID.randomUUID().toString(),
            bookId = bookId,
            chapterIndex = chapterIndex,
            textPosition = textPosition,
            selectedText = selectedText.take(400),
            createdAt = System.currentTimeMillis(),
        )
        bookmarkDao.insertBookmark(bookmark)
        return bookmark
    }

    suspend fun upsertBookmark(bookmark: BookmarkEntity) {
        bookmarkDao.insertBookmark(bookmark)
    }

    suspend fun deleteBookmark(bookmarkId: String) {
        bookmarkDao.deleteBookmarkById(bookmarkId)
    }

    suspend fun clearAll() {
        bookmarkDao.clearAll()
        bookDao.clearAll()
    }
}

class VocabularyRepository(
    private val vocabularyDao: VocabularyDao,
    private val activityDao: ReadingActivityDao,
) {
    val allWords: Flow<List<VocabularyWordEntity>> = vocabularyDao.observeAllWords()
    val totalCount: Flow<Int> = vocabularyDao.observeTotalCount()
    val learnedCount: Flow<Int> = vocabularyDao.observeLearnedCount()
    val reviewingCount: Flow<Int> = vocabularyDao.observeReviewingCount()

    fun observeDueWords(nowMillis: Long = System.currentTimeMillis()): Flow<List<VocabularyWordEntity>> =
        vocabularyDao.observeDueWords(nowMillis)

    fun observeDueCount(nowMillis: Long = System.currentTimeMillis()): Flow<Int> =
        vocabularyDao.observeDueCount(nowMillis)

    suspend fun getAllWordsOnce(): List<VocabularyWordEntity> = vocabularyDao.getAllWordsOnce()

    suspend fun getDueWordsOnce(nowMillis: Long = System.currentTimeMillis()): List<VocabularyWordEntity> =
        vocabularyDao.getDueWordsOnce(nowMillis)

    suspend fun saveWord(
        germanWord: String,
        englishMeaning: String,
        exampleSentence: String,
        bookId: String?,
        bookTitle: String,
        personalNote: String = "",
    ): SaveVocabResult {
        val cleaned = GermanTextUtils.cleanWordForDisplay(germanWord).ifBlank { germanWord.trim() }
        val normalized = GermanTextUtils.normalizeWord(cleaned)
        if (normalized.isBlank()) return SaveVocabResult.Invalid

        val existing = vocabularyDao.findByNormalizedWord(normalized)
        if (existing != null) {
            return SaveVocabResult.Duplicate(existing)
        }

        val entity = VocabularyWordEntity(
            id = UUID.randomUUID().toString(),
            germanWord = cleaned,
            normalizedWord = normalized,
            englishMeaning = englishMeaning.trim(),
            exampleSentence = exampleSentence.trim().take(1000),
            bookId = bookId,
            bookTitle = bookTitle,
            dateAdded = System.currentTimeMillis(),
            personalNote = personalNote.trim(),
            reviewStatus = "NEW",
            nextReviewDate = System.currentTimeMillis(),
            intervalDays = 0,
            easeFactor = 2.5f,
            repetitionCount = 0,
        )
        vocabularyDao.upsertWord(entity)

        val today = GermanTextUtils.todayIso()
        val act = activityDao.getDailyActivityOnce(today) ?: DailyActivityEntity(date = today)
        activityDao.upsertDailyActivity(act.copy(vocabularyAdded = act.vocabularyAdded + 1))

        return SaveVocabResult.Saved(entity)
    }

    suspend fun upsertRawWord(word: VocabularyWordEntity) {
        vocabularyDao.upsertWord(word)
    }

    suspend fun updateNote(word: VocabularyWordEntity, note: String) {
        vocabularyDao.updateWord(word.copy(personalNote = note.trim()))
    }

    suspend fun markAsLearned(word: VocabularyWordEntity) {
        vocabularyDao.updateWord(
            word.copy(
                reviewStatus = "LEARNED",
                intervalDays = word.intervalDays.coerceAtLeast(30),
                nextReviewDate = System.currentTimeMillis() + 30L * 86_400_000L,
            )
        )
    }

    suspend fun reviewWord(word: VocabularyWordEntity, rating: ReviewRating): VocabularyWordEntity {
        val updated = SpacedRepetitionManager.applyReview(word, rating)
        vocabularyDao.updateWord(updated)
        vocabularyDao.insertReviewLog(
            ReviewLogEntity(
                wordId = word.id,
                rating = rating.name,
                reviewedAt = System.currentTimeMillis(),
            )
        )

        val today = GermanTextUtils.todayIso()
        val act = activityDao.getDailyActivityOnce(today) ?: DailyActivityEntity(date = today)
        activityDao.upsertDailyActivity(act.copy(vocabularyReviewed = act.vocabularyReviewed + 1))

        return updated
    }

    suspend fun deleteWord(wordId: String) {
        vocabularyDao.deleteWordById(wordId)
    }

    suspend fun clearAll() {
        vocabularyDao.clearReviewLogs()
        vocabularyDao.clearAll()
    }
}

sealed interface SaveVocabResult {
    data class Saved(val word: VocabularyWordEntity) : SaveVocabResult
    data class Duplicate(val existing: VocabularyWordEntity) : SaveVocabResult
    data object Invalid : SaveVocabResult
}

class ReadingRepository(
    private val activityDao: ReadingActivityDao,
) {
    val allDailyActivity: Flow<List<DailyActivityEntity>> = activityDao.observeAllDailyActivity()
    val allSessions: Flow<List<ReadingSessionEntity>> = activityDao.observeAllSessions()

    fun observeTodayActivity(): Flow<DailyActivityEntity?> =
        activityDao.observeDailyActivity(GermanTextUtils.todayIso())

    suspend fun getAllDailyActivityOnce(): List<DailyActivityEntity> =
        activityDao.getAllDailyActivityOnce()

    suspend fun recordReadingProgress(
        bookId: String,
        startTime: Long,
        endTime: Long,
        durationSeconds: Int,
        wordsRead: Int,
    ) {
        if (durationSeconds <= 0 && wordsRead <= 0) return
        val today = GermanTextUtils.todayIso()
        val session = ReadingSessionEntity(
            id = UUID.randomUUID().toString(),
            bookId = bookId,
            startTime = startTime,
            endTime = endTime,
            durationSeconds = durationSeconds.coerceAtLeast(0),
            wordsRead = wordsRead.coerceAtLeast(0),
            date = today,
        )
        activityDao.insertReadingSession(session)

        val existing = activityDao.getDailyActivityOnce(today) ?: DailyActivityEntity(date = today)
        activityDao.upsertDailyActivity(
            existing.copy(
                readingTimeSeconds = existing.readingTimeSeconds + durationSeconds.coerceAtLeast(0),
                wordsRead = existing.wordsRead + wordsRead.coerceAtLeast(0),
            )
        )
    }

    suspend fun upsertDailyActivity(activity: DailyActivityEntity) {
        activityDao.upsertDailyActivity(activity)
    }

    suspend fun clearAll() {
        activityDao.clearSessions()
        activityDao.clearDailyActivity()
    }
}

class StatisticsRepository(
    private val bookDao: BookDao,
    private val vocabularyDao: VocabularyDao,
    private val activityDao: ReadingActivityDao,
    private val achievementDao: AchievementDao,
) {
    val allAchievements: Flow<List<AchievementEntity>> = achievementDao.observeAllAchievements()

    suspend fun getAllAchievementsOnce(): List<AchievementEntity> =
        achievementDao.getAllAchievementsOnce()

    suspend fun upsertAchievement(achievement: AchievementEntity) {
        achievementDao.upsertAchievement(achievement)
    }

    suspend fun recalculateAchievements(): List<AchievementEntity> {
        val books = bookDao.getAllBooksOnce()
        val wordsSaved = vocabularyDao.getAllWordsOnce().size
        val activities = activityDao.getAllDailyActivityOnce()
        val totalSeconds = activities.sumOf { it.readingTimeSeconds }
        val totalWordsRead = activities.sumOf { it.wordsRead }
        val booksCompleted = books.count { it.completed }
        val streak = ReadingProgressManager.calculateCurrentStreak(activities)

        val existingMap = achievementDao.getAllAchievementsOnce().associateBy { it.id }
        val catalog = LesezeitDatabase.defaultAchievementCatalog()
        val now = System.currentTimeMillis()
        val newlyUnlocked = mutableListOf<AchievementEntity>()

        val updated = catalog.map { base ->
            val currentVal = when (base.id) {
                "first_book" -> books.size
                "words_1000", "words_5000" -> totalWordsRead
                "hours_10" -> totalSeconds
                "vocab_25", "vocab_100" -> wordsSaved
                "streak_7" -> streak
                "first_completed" -> booksCompleted
                else -> 0
            }
            val prev = existingMap[base.id]
            val alreadyUnlocked = prev?.unlockedAt ?: 0L
            val unlockedAt = when {
                alreadyUnlocked > 0L -> alreadyUnlocked
                currentVal >= base.targetValue -> now
                else -> 0L
            }
            val entity = base.copy(
                currentValue = currentVal.coerceAtMost(base.targetValue),
                unlockedAt = unlockedAt,
            )
            if (alreadyUnlocked == 0L && unlockedAt > 0L) {
                newlyUnlocked.add(entity)
            }
            entity
        }
        achievementDao.upsertAchievements(updated)
        return newlyUnlocked
    }

    suspend fun resetAchievements() {
        achievementDao.clearAll()
        achievementDao.upsertAchievements(LesezeitDatabase.defaultAchievementCatalog())
    }
}
