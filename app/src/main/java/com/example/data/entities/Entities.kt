package com.example.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "books",
    indices = [Index(value = ["title"]), Index(value = ["lastReadAt"])],
)
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String = "",
    val coverUri: String? = null,
    val fileUri: String = "",
    val fileType: String = "TXT", // EPUB, TXT, HTML, PDF
    val totalWords: Int = 0,
    val totalChapters: Int = 0,
    val currentChapter: Int = 0,
    val currentPosition: Int = 0,
    val progressPercentage: Float = 0f,
    val dateImported: Long = System.currentTimeMillis(),
    val lastReadAt: Long = 0L,
    val completed: Boolean = false,
    val placeholderStyle: Int = 0, // 0 green, 1 terracotta, 2 amber cream
)

@Entity(
    tableName = "chapters",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["bookId", "chapterIndex"], unique = true)],
)
data class ChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: String,
    val chapterIndex: Int,
    val title: String,
    val content: String,
    val wordCount: Int,
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["bookId"])],
)
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val chapterIndex: Int,
    val textPosition: Int,
    val selectedText: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "vocabulary",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["normalizedWord"], unique = true),
        Index(value = ["bookId"]),
        Index(value = ["nextReviewDate"]),
        Index(value = ["reviewStatus"]),
    ],
)
data class VocabularyWordEntity(
    @PrimaryKey val id: String,
    val germanWord: String,
    val normalizedWord: String,
    val englishMeaning: String,
    val exampleSentence: String = "",
    val bookId: String? = null,
    val bookTitle: String = "",
    val dateAdded: Long = System.currentTimeMillis(),
    val personalNote: String = "",
    val reviewStatus: String = "NEW", // NEW, LEARNING, REVIEWING, LEARNED
    val nextReviewDate: Long = System.currentTimeMillis(),
    val intervalDays: Int = 0,
    val easeFactor: Float = 2.5f,
    val repetitionCount: Int = 0,
)

@Entity(
    tableName = "review_logs",
    foreignKeys = [
        ForeignKey(
            entity = VocabularyWordEntity::class,
            parentColumns = ["id"],
            childColumns = ["wordId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["wordId"]), Index(value = ["reviewedAt"])],
)
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wordId: String,
    val rating: String, // AGAIN, HARD, GOOD, EASY
    val reviewedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "reading_sessions",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["bookId"]), Index(value = ["date"])],
)
data class ReadingSessionEntity(
    @PrimaryKey val id: String,
    val bookId: String,
    val startTime: Long,
    val endTime: Long,
    val durationSeconds: Int,
    val wordsRead: Int,
    val date: String, // yyyy-MM-dd
)

@Entity(tableName = "daily_activity")
data class DailyActivityEntity(
    @PrimaryKey val date: String, // yyyy-MM-dd
    val readingTimeSeconds: Int = 0,
    val wordsRead: Int = 0,
    val vocabularyAdded: Int = 0,
    val vocabularyReviewed: Int = 0,
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val category: String,
    val targetValue: Int,
    val currentValue: Int = 0,
    val unlockedAt: Long = 0L,
)
