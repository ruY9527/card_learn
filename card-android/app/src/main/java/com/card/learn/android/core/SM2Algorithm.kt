package com.card.learn.android.core

import kotlin.math.roundToInt
import java.util.Calendar
import java.util.Date

data class SM2Result(
    val interval: Int,
    val easeFactor: Double,
    val repetitions: Int,
    val nextReviewDate: Date
)

enum class ReviewQuality(val value: Int, val label: String) {
    BLACKOUT(0, "忘记"),
    INCORRECT_EASY_RECALL(1, "模糊"),
    INCORRECT_RECALL(2, "困难"),
    CORRECT_DIFFICULT(3, "犹豫"),
    CORRECT_HESITANT(4, "想起"),
    PERFECT(5, "完美");

    val simplified: SimplifiedQuality
        get() = when (this) {
            BLACKOUT, INCORRECT_EASY_RECALL -> SimplifiedQuality.FORGOT
            INCORRECT_RECALL -> SimplifiedQuality.HARD
            CORRECT_DIFFICULT -> SimplifiedQuality.HESITANT
            CORRECT_HESITANT, PERFECT -> SimplifiedQuality.PERFECT
        }
}

enum class SimplifiedQuality(val value: Int, val label: String) {
    FORGOT(0, "忘记"),
    HARD(2, "困难"),
    HESITANT(3, "犹豫"),
    PERFECT(5, "完美");

    val quality: ReviewQuality
        get() = when (this) {
            FORGOT -> ReviewQuality.BLACKOUT
            HARD -> ReviewQuality.INCORRECT_RECALL
            HESITANT -> ReviewQuality.CORRECT_DIFFICULT
            PERFECT -> ReviewQuality.PERFECT
        }
}

object SM2Algorithm {
    fun initial(): SM2Result = SM2Result(
        interval = 1,
        easeFactor = 2.5,
        repetitions = 0,
        nextReviewDate = Date()
    )

    fun calculate(quality: ReviewQuality, previous: SM2Result? = null): SM2Result {
        val result = previous ?: initial()
        val q = quality.value.toDouble()

        var newEF = result.easeFactor + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))
        newEF = maxOf(1.3, newEF)

        val newInterval: Int
        val newReps: Int

        if (quality.value >= 3) {
            when (result.repetitions) {
                0 -> newInterval = 1
                1 -> newInterval = 6
                // 与后端 SM-2 一致：四舍五入而非截断取整。
                else -> newInterval = (result.interval * newEF).roundToInt()
            }
            newReps = result.repetitions + 1
        } else {
            newInterval = 1
            newReps = 0
        }

        val calendar = Calendar.getInstance()
        calendar.time = Date()
        calendar.add(Calendar.DAY_OF_YEAR, newInterval)

        return SM2Result(
            interval = newInterval,
            easeFactor = newEF,
            repetitions = newReps,
            nextReviewDate = calendar.time
        )
    }

    fun formatNextReview(result: SM2Result): String {
        val days = result.interval
        return when {
            days == 0 -> "今天"
            days == 1 -> "明天"
            days < 7 -> "${days}天后"
            days < 30 -> "${days / 7}周后"
            else -> "${days / 30}个月后"
        }
    }
}
