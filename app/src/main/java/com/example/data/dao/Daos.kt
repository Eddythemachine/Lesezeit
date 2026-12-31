package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.entities.AchievementEntity
import com.example.data.entities.BookEntity
import com.example.data.entities.BookmarkEntity
import com.example.data.entities.ChapterEntity
import com.example.data.entities.DailyActivityEntity
import com.example.data.entities.ReadingSessionEntity
import com.example.data.entities.ReviewLogEntity
import com.example.data.entities.VocabularyWordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY CASE WHEN lastReadAt > 0 THEN lastReadAt ELSE dateImported END DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books")
    suspend fun getAllBooksOnce(): List<BookEntity>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    fun observeBook(bookId: String): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    suspend fun getBookOnce(bookId: String): BookEntity?

    @Query("SELECT * FROM books WHERE lastReadAt > 0 ORDER BY lastReadAt DESC LIMIT 1")
    fun observeLastReadBook(): Flow<BookEntity?>

    @Query("SELECT COUNT(*) FROM books WHERE completed = 1")
    fun observeCompletedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM books")
    fun observeBookCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: BookEntity)

    @Update
    suspend fun updateBook(book: BookEntity)

    @Query("UPDATE books SET currentChapter = :chapter, currentPosition = :position, progressPercentage = :progress, lastReadAt = :lastReadAt, completed = :completed WHERE id = :bookId")
    suspend fun updateReadingPosition(
        bookId: String,
        chapter: Int,
        position: Int,
        progress: Float,
        lastReadAt: Long,
        completed: Boolean,
    )

    @Query("UPDATE books SET completed = :completed, progressPercentage = CASE WHEN :completed = 1 THEN 100.0 ELSE progressPercentage END WHERE id = :bookId")
    suspend fun setBookCompleted(bookId: String, completed: Boolean)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: String)

    @Query("DELETE FROM books")
    suspend fun clearAll()
}

@Dao
interface ChapterDao {
    @Query("SELECT * FROM chapters WHERE bookId = :bookId ORDER BY chapterIndex ASC")
    fun observeChapters(bookId: String): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE bookId = :bookId ORDER BY chapterIndex ASC")
    suspend fun getChaptersOnce(bookId: String): List<ChapterEntity>

    @Query("SELECT * FROM chapters WHERE bookId = :bookId AND chapterIndex = :index LIMIT 1")
    suspend fun getChapter(bookId: String, index: Int): ChapterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapters(chapters: List<ChapterEntity>)

    @Query("DELETE FROM chapters WHERE bookId = :bookId")
    suspend fun deleteChaptersForBook(bookId: String)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY chapterIndex ASC, textPosition ASC")
    fun observeBookmarksForBook(bookId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    suspend fun getAllBookmarksOnce(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmarkById(bookmarkId: String)

    @Query("DELETE FROM bookmarks")
    suspend fun clearAll()
}

@Dao
interface VocabularyDao {
    @Query("SELECT * FROM vocabulary ORDER BY dateAdded DESC")
    fun observeAllWords(): Flow<List<VocabularyWordEntity>>

    @Query("SELECT * FROM vocabulary")
    suspend fun getAllWordsOnce(): List<VocabularyWordEntity>

    @Query("SELECT * FROM vocabulary WHERE normalizedWord = :normalized LIMIT 1")
    suspend fun findByNormalizedWord(normalized: String): VocabularyWordEntity?

    @Query("SELECT * FROM vocabulary WHERE nextReviewDate <= :nowMillis AND reviewStatus != 'LEARNED' ORDER BY nextReviewDate ASC")
    fun observeDueWords(nowMillis: Long): Flow<List<VocabularyWordEntity>>

    @Query("SELECT * FROM vocabulary WHERE nextReviewDate <= :nowMillis ORDER BY nextReviewDate ASC")
    suspend fun getDueWordsOnce(nowMillis: Long): List<VocabularyWordEntity>

    @Query("SELECT COUNT(*) FROM vocabulary")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM vocabulary WHERE reviewStatus = 'LEARNED'")
    fun observeLearnedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM vocabulary WHERE reviewStatus IN ('LEARNING', 'REVIEWING')")
    fun observeReviewingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM vocabulary WHERE nextReviewDate <= :nowMillis")
    fun observeDueCount(nowMillis: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWord(word: VocabularyWordEntity)

    @Update
    suspend fun updateWord(word: VocabularyWordEntity)

    @Query("DELETE FROM vocabulary WHERE id = :wordId")
    suspend fun deleteWordById(wordId: String)

    @Insert
    suspend fun insertReviewLog(log: ReviewLogEntity)

    @Query("DELETE FROM review_logs")
    suspend fun clearReviewLogs()

    @Query("DELETE FROM vocabulary")
    suspend fun clearAll()
}

@Dao
interface ReadingActivityDao {
    @Query("SELECT * FROM daily_activity ORDER BY date DESC")
    fun observeAllDailyActivity(): Flow<List<DailyActivityEntity>>

    @Query("SELECT * FROM daily_activity")
    suspend fun getAllDailyActivityOnce(): List<DailyActivityEntity>

    @Query("SELECT * FROM daily_activity WHERE date = :date LIMIT 1")
    fun observeDailyActivity(date: String): Flow<DailyActivityEntity?>

    @Query("SELECT * FROM daily_activity WHERE date = :date LIMIT 1")
    suspend fun getDailyActivityOnce(date: String): DailyActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyActivity(activity: DailyActivityEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReadingSession(session: ReadingSessionEntity)

    @Query("SELECT * FROM reading_sessions ORDER BY startTime DESC")
    fun observeAllSessions(): Flow<List<ReadingSessionEntity>>

    @Query("SELECT * FROM reading_sessions")
    suspend fun getAllSessionsOnce(): List<ReadingSessionEntity>

    @Query("DELETE FROM reading_sessions")
    suspend fun clearSessions()

    @Query("DELETE FROM daily_activity")
    suspend fun clearDailyActivity()
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements ORDER BY unlockedAt DESC, targetValue ASC")
    fun observeAllAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAllAchievementsOnce(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievements(achievements: List<AchievementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievement(achievement: AchievementEntity)

    @Query("DELETE FROM achievements")
    suspend fun clearAll()
}
