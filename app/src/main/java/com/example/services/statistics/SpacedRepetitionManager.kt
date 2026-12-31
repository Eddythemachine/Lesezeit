package com.example.services.statistics

import com.example.data.entities.VocabularyWordEntity
import kotlin.math.roundToInt

enum class ReviewRating(val label: String, val quality: Int, val hint: String) {
    AGAIN("Again", 1, "< 10m"),
    HARD("Hard", 3, "1d"),
    GOOD("Good", 4, "3d+"),
    EASY("Easy", 5, "7d+"),
}

object SpacedRepetitionManager {

    private const val MINUTE_MS = 60_000L
    private const val DAY_MS = 86_400_000L

    fun applyReview(
        word: VocabularyWordEntity,
        rating: ReviewRating,
        nowMillis: Long = System.currentTimeMillis(),
    ): VocabularyWordEntity {
        val oldEase = word.easeFactor.coerceIn(1.3f, 3.5f)
        val newIntervalDays: Int
        val newReps: Int
        val newEase: Float
        val nextReviewAt: Long
        val newStatus: String

        when (rating) {
            ReviewRating.AGAIN -> {
                newIntervalDays = 0
                newReps = 0
                newEase = (oldEase - 0.2f).coerceAtLeast(1.3f)
                nextReviewAt = nowMillis + 5 * MINUTE_MS
                newStatus = "LEARNING"
            }

            ReviewRating.HARD -> {
                newReps = word.repetitionCount + 1
                newIntervalDays = when {
                    word.intervalDays <= 0 -> 1
                    else -> (word.intervalDays * 1.2f).roundToInt().coerceAtLeast(1)
                }
                newEase = (oldEase - 0.14f).coerceAtLeast(1.3f)
                nextReviewAt = nowMillis + newIntervalDays * DAY_MS
                newStatus = if (newIntervalDays >= 14) "LEARNED" else "REVIEWING"
            }

            ReviewRating.GOOD -> {
                newReps = word.repetitionCount + 1
                newIntervalDays = when (word.repetitionCount) {
                    0 -> 1
                    1 -> 4
                    else -> (word.intervalDays * oldEase).roundToInt().coerceAtLeast(2)
                }
                newEase = oldEase
                nextReviewAt = nowMillis + newIntervalDays * DAY_MS
                newStatus = if (newIntervalDays >= 21) "LEARNED" else "REVIEWING"
            }

            ReviewRating.EASY -> {
                newReps = word.repetitionCount + 1
                newIntervalDays = when (word.repetitionCount) {
                    0 -> 4
                    1 -> 8
                    else -> (word.intervalDays * oldEase * 1.3f).roundToInt().coerceAtLeast(4)
                }
                newEase = (oldEase + 0.15f).coerceAtMost(3.5f)
                nextReviewAt = nowMillis + newIntervalDays * DAY_MS
                newStatus = if (newIntervalDays >= 14) "LEARNED" else "REVIEWING"
            }
        }

        return word.copy(
            intervalDays = newIntervalDays,
            easeFactor = newEase,
            repetitionCount = newReps,
            nextReviewDate = nextReviewAt,
            reviewStatus = newStatus,
        )
    }

    fun previewIntervalLabel(word: VocabularyWordEntity, rating: ReviewRating): String {
        val simulated = applyReview(word, rating)
        return when {
            simulated.intervalDays == 0 -> "5m"
            simulated.intervalDays == 1 -> "1d"
            simulated.intervalDays < 30 -> "${simulated.intervalDays}d"
            else -> "${(simulated.intervalDays / 30f).roundToInt().coerceAtLeast(1)}mo"
        }
    }
}
