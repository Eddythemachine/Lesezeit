package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.AchievementDao
import com.example.data.dao.BookDao
import com.example.data.dao.BookmarkDao
import com.example.data.dao.ChapterDao
import com.example.data.dao.ReadingActivityDao
import com.example.data.dao.VocabularyDao
import com.example.data.entities.AchievementEntity
import com.example.data.entities.BookEntity
import com.example.data.entities.BookmarkEntity
import com.example.data.entities.ChapterEntity
import com.example.data.entities.DailyActivityEntity
import com.example.data.entities.ReadingSessionEntity
import com.example.data.entities.ReviewLogEntity
import com.example.data.entities.VocabularyWordEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        BookEntity::class,
        ChapterEntity::class,
        BookmarkEntity::class,
        VocabularyWordEntity::class,
        ReviewLogEntity::class,
        ReadingSessionEntity::class,
        DailyActivityEntity::class,
        AchievementEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class LesezeitDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
    abstract fun chapterDao(): ChapterDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun vocabularyDao(): VocabularyDao
    abstract fun readingActivityDao(): ReadingActivityDao
    abstract fun achievementDao(): AchievementDao

    companion object {
        @Volatile
        private var INSTANCE: LesezeitDatabase? = null

        fun getInstance(context: Context): LesezeitDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LesezeitDatabase::class.java,
                    "lesezeit_studio.db",
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.achievementDao()?.upsertAchievements(defaultAchievementCatalog())
                            }
                        }
                    })
                    .fallbackToDestructiveMigration(false)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        // Catalog definitions only (currentValue = 0, unlockedAt = 0L — zero fabricated progress)
        fun defaultAchievementCatalog(): List<AchievementEntity> = listOf(
            AchievementEntity(
                id = "first_book",
                title = "First Book",
                description = "Import your first German book into your shelf.",
                category = "BOOKS",
                targetValue = 1,
            ),
            AchievementEntity(
                id = "words_1000",
                title = "1,000 Words Read",
                description = "Read your first thousand words in German.",
                category = "WORDS",
                targetValue = 1000,
            ),
            AchievementEntity(
                id = "hours_10",
                title = "10 Hours of Reading",
                description = "Spend ten calm hours immersed in German texts.",
                category = "TIME",
                targetValue = 36000,
            ),
            AchievementEntity(
                id = "vocab_100",
                title = "100 Words Saved",
                description = "Collect one hundred words inside your journal.",
                category = "VOCAB",
                targetValue = 100,
            ),
            AchievementEntity(
                id = "streak_7",
                title = "7-Day Reading Streak",
                description = "Read a little German on seven consecutive days.",
                category = "STREAK",
                targetValue = 7,
            ),
            AchievementEntity(
                id = "first_completed",
                title = "First Book Completed",
                description = "Reach the final chapter of a German book.",
                category = "COMPLETED",
                targetValue = 1,
            ),
            AchievementEntity(
                id = "vocab_25",
                title = "Word Collector",
                description = "Save twenty-five unfamiliar German expressions.",
                category = "VOCAB",
                targetValue = 25,
            ),
            AchievementEntity(
                id = "words_5000",
                title = "Page Turner",
                description = "Read five thousand words of German prose.",
                category = "WORDS",
                targetValue = 5000,
            ),
        )
    }
}
