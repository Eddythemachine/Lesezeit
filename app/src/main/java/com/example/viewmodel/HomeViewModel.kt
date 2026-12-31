package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.entities.AchievementEntity
import com.example.data.entities.BookEntity
import com.example.data.entities.DailyActivityEntity
import com.example.data.preferences.GermanLevel
import com.example.data.preferences.UserPreferencesDataStore
import com.example.data.repositories.BookRepository
import com.example.data.repositories.ReadingRepository
import com.example.data.repositories.StatisticsRepository
import com.example.data.repositories.VocabularyRepository
import com.example.services.statistics.ReadingProgressManager
import com.example.utils.GermanTextUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class DailyBarPoint(
    val isoDate: String,
    val label: String,
    val minutes: Float,
    val words: Int,
)

data class HomeUiState(
    val greeting: String = "Guten Tag",
    val germanLevel: GermanLevel = GermanLevel.B1,
    val dailyGoalMinutes: Int = 20,
    val todayReadingSeconds: Int = 0,
    val todayWordsRead: Int = 0,
    val currentStreakDays: Int = 0,
    val dueVocabularyCount: Int = 0,
    val totalVocabularyCount: Int = 0,
    val continueBook: BookEntity? = null,
    val recentBooks: List<BookEntity> = emptyList(),
    val weeklyActivity: List<DailyBarPoint> = emptyList(),
    val motivationalMessage: String = "",
    val unlockedAchievementsCount: Int = 0,
    val totalAchievementsCount: Int = 0,
    val recentAchievement: AchievementEntity? = null,
)

class HomeViewModel(
    private val bookRepository: BookRepository,
    private val vocabularyRepository: VocabularyRepository,
    private val readingRepository: ReadingRepository,
    private val statisticsRepository: StatisticsRepository,
    private val preferencesDataStore: UserPreferencesDataStore,
) : ViewModel() {

    private data class HomeBundle(
        val books: List<BookEntity>,
        val lastRead: BookEntity?,
        val dueVocab: Int,
        val totalVocab: Int,
        val activities: List<DailyActivityEntity>,
    )

    val uiState: StateFlow<HomeUiState> = combine(
        combine(
            bookRepository.allBooks,
            bookRepository.lastReadBook,
            vocabularyRepository.observeDueCount(),
            vocabularyRepository.totalCount,
            readingRepository.allDailyActivity,
        ) { books, lastRead, dueVocab, totalVocab, activities ->
            HomeBundle(books, lastRead, dueVocab, totalVocab, activities)
        },
        preferencesDataStore.preferencesFlow,
        statisticsRepository.allAchievements,
    ) { bundle, prefs, achievements ->
        val todayIso = GermanTextUtils.todayIso()
        val actMap = bundle.activities.associateBy { it.date }
        val todayAct = actMap[todayIso]
        val streak = ReadingProgressManager.calculateCurrentStreak(bundle.activities)
        val weekly = GermanTextUtils.lastNDaysIso(7).map { iso ->
            val a = actMap[iso]
            DailyBarPoint(
                isoDate = iso,
                label = GermanTextUtils.dayShortLabel(iso),
                minutes = (a?.readingTimeSeconds ?: 0) / 60f,
                words = a?.wordsRead ?: 0,
            )
        }
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val wordsToday = todayAct?.wordsRead ?: 0
        HomeUiState(
            greeting = GermanTextUtils.greetingForHour(hour),
            germanLevel = prefs.germanLevel,
            dailyGoalMinutes = prefs.dailyReadingGoalMinutes,
            todayReadingSeconds = todayAct?.readingTimeSeconds ?: 0,
            todayWordsRead = wordsToday,
            currentStreakDays = streak,
            dueVocabularyCount = bundle.dueVocab,
            totalVocabularyCount = bundle.totalVocab,
            continueBook = bundle.lastRead ?: bundle.books.firstOrNull(),
            recentBooks = bundle.books.take(6),
            weeklyActivity = weekly,
            motivationalMessage = GermanTextUtils.motivationalLine(streak, wordsToday),
            unlockedAchievementsCount = achievements.count { it.unlockedAt > 0L },
            totalAchievementsCount = achievements.size,
            recentAchievement = achievements.firstOrNull { it.unlockedAt > 0L },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = HomeUiState(),
    )

    init {
        viewModelScope.launch {
            statisticsRepository.recalculateAchievements()
        }
    }
}
