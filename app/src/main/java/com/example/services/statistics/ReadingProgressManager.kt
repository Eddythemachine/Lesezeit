package com.example.services.statistics

import com.example.data.entities.DailyActivityEntity
import com.example.utils.GermanTextUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object ReadingProgressManager {

    fun calculateBookProgress(
        chapterWordCounts: List<Int>,
        currentChapterIndex: Int,
        scrollFractionInChapter: Float,
    ): Float {
        if (chapterWordCounts.isEmpty()) return 0f
        val total = chapterWordCounts.sum().coerceAtLeast(1)
        val safeChapter = currentChapterIndex.coerceIn(0, chapterWordCounts.lastIndex)
        val wordsBefore = chapterWordCounts.take(safeChapter).sum()
        val wordsInCurrent = (chapterWordCounts[safeChapter] * scrollFractionInChapter.coerceIn(0f, 1f)).toInt()
        return ((wordsBefore + wordsInCurrent).toFloat() / total * 100f).coerceIn(0f, 100f)
    }

    fun calculateCurrentStreak(activities: List<DailyActivityEntity>): Int {
        if (activities.isEmpty()) return 0
        val activeDates = activities
            .filter { it.readingTimeSeconds > 0 || it.wordsRead > 0 || it.vocabularyReviewed > 0 }
            .map { it.date }
            .toSet()
        if (activeDates.isEmpty()) return 0

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val today = sdf.format(cal.time)

        // Allow streak to continue if user hasn't read today yet but read yesterday
        if (today !in activeDates) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val yesterday = sdf.format(cal.time)
            if (yesterday !in activeDates) return 0
        }

        var streak = 0
        while (true) {
            val d = sdf.format(cal.time)
            if (d in activeDates) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    fun lastReadLabel(timestamp: Long): String {
        if (timestamp <= 0L) return "Not started"
        val diff = System.currentTimeMillis() - timestamp
        val mins = diff / 60_000L
        val hours = diff / 3_600_000L
        val days = diff / 86_400_000L
        return when {
            mins < 2 -> "Just now"
            mins < 60 -> "${mins}m ago"
            hours < 24 -> "${hours}h ago"
            days == 1L -> "Yesterday"
            days < 30 -> "${days}d ago"
            else -> GermanTextUtils.formatDateIso(timestamp)
        }
    }
}
