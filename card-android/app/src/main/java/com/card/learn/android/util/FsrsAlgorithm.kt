package com.card.learn.android.util

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * v1.9 FSRS-4.5 核心记忆算法（Kotlin，与后端 FsrsAlgorithm.java 17 维默认权重完全一致）
 */
object FsrsAlgorithm {
    private val W = doubleArrayOf(
        0.4872, 1.4003, 3.7145, 13.8206,
        5.1618, 1.2298, 0.8975, 0.031,
        1.6474, 0.1367, 1.0461, 2.1072,
        0.0793, 0.3246, 1.587, 0.2272, 2.8755
    )
    private const val FACTOR = 19.0 / 81.0
    private const val DECAY = -0.5

    data class FsrsResult(
        val stability: Double,
        val difficulty: Double,
        val retrievability: Double,
        val intervalDays: Int,
        val nextState: String
    )

    fun clampRetention(r: Double): Double = max(0.80, min(0.95, r))

    fun retrievability(elapsedDays: Double, stability: Double): Double =
        (1.0 + FACTOR * max(0.0, elapsedDays) / max(0.1, stability)).pow(DECAY)

    fun nextInterval(stability: Double, desiredRetention: Double = 0.90): Int {
        val r = clampRetention(desiredRetention)
        val raw = (max(0.1, stability) / FACTOR) * (r.pow(1.0 / DECAY) - 1.0)
        return max(1, min(365, raw.roundToInt()))
    }

    fun review(
        currentStability: Double?,
        currentDifficulty: Double?,
        elapsedDays: Double,
        grade: Int,
        desiredRetention: Double = 0.90
    ): FsrsResult {
        val g = max(1, min(4, grade))
        val targetR = clampRetention(desiredRetention)
        if (currentStability == null || currentStability <= 0.0 || currentDifficulty == null || currentDifficulty <= 0.0) {
            val initS = max(0.1, W[g - 1])
            val initD = max(1.0, min(10.0, W[4] - (g - 3) * W[5]))
            val interval = if (g == 1) 1 else nextInterval(initS, targetR)
            return FsrsResult(initS, initD, 1.0, interval, if (g == 1) "LEARNING" else "REVIEW")
        }
        val s = max(0.1, currentStability)
        val d = max(1.0, min(10.0, currentDifficulty))
        val r = retrievability(elapsedDays, s)
        val d0Good = max(1.0, min(10.0, W[4]))
        val nextD = max(1.0, min(10.0, W[7] * d0Good + (1.0 - W[7]) * (d - W[6] * (g - 3))))
        return if (g == 1) {
            val decayed = W[11] * nextD.pow(-W[12]) * ((s + 1.0).pow(W[13]) - 1.0) * exp(W[14] * (1.0 - r))
            FsrsResult(max(0.1, min(s, decayed)), nextD, r, 1, "RELEARNING")
        } else {
            val hardPenalty = if (g == 2) W[15] else 1.0
            val easyBonus = if (g == 4) W[16] else 1.0
            val growth = exp(W[8]) * (11.0 - nextD) * s.pow(-W[9]) * (exp(W[10] * (1.0 - r)) - 1.0) * hardPenalty * easyBonus
            val nextS = max(0.1, s * (growth + 1.0))
            FsrsResult(nextS, nextD, r, nextInterval(nextS, targetR), "REVIEW")
        }
    }
}
