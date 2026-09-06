package com.day.songcollection.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AchievementCalculatorTest {

    private fun approx(a: Double, b: Double, eps: Double = 0.0001): Boolean {
        return abs(a - b) <= eps
    }

    @Test
    fun testEnumerateBreakSplits() {
        val matrix = MatrixInput(
            tap = RowJudgmentCounts(cp = 5),
            hold = RowJudgmentCounts(cp = 3),
            slide = RowJudgmentCounts(cp = 2),
            touch = RowJudgmentCounts(cp = 1),
            breakRow = RowJudgmentCounts(cp = 0, pf = 3, gr = 2)
        )
        val counts = NoteCounts(tap = 5, hold = 3, slide = 2, touch = 1, breakCount = 5)
        val total = AchievementCalculator.calcTotal(counts)
        val results = AchievementCalculator.enumerateBreakSplits(matrix, total, counts.breakCount)

        // pfTotal=3 -> 4, grTotal=2 -> 6 -> 24 combos
        assertEquals(24, results.size)
        assertTrue(results.all { it.split.pf075 + it.split.pf050 == 3 })
        assertTrue(results.all { it.split.gr2000 + it.split.gr1500 + it.split.gr1250 == 2 })
    }

    @Test
    fun testAchievementFormula() {
        val singleBreakMatrix = MatrixInput(
            breakRow = RowJudgmentCounts(cp = 1)
        )
        val total = AchievementCalculator.calcTotal(NoteCounts(breakCount = 1))
        val split = BreakSplit(0, 0, 0, 0, 0)
        val ach = AchievementCalculator.calcAchievement(singleBreakMatrix, split, total, 1)
        assertTrue(approx(101.0, ach))

        val pf075Matrix = MatrixInput(
            breakRow = RowJudgmentCounts(cp = 0, pf = 1)
        )
        val achPf = AchievementCalculator.calcAchievement(
            pf075Matrix,
            BreakSplit(1, 0, 0, 0, 0),
            total,
            1
        )
        assertTrue(approx(100.75, achPf))
    }

    @Test
    fun testTapGreatTolerance() {
        val counts = NoteCounts(tap = 500, hold = 50, slide = 40, touch = 20, breakCount = 30)
        val total = AchievementCalculator.calcTotal(counts)
        val res = AchievementCalculator.calcTapGreatTolerance(100.9999, total)
        assertTrue(res.achievable)
        assertTrue(res.tolerance > 0)
    }

    @Test
    fun testVerifyAchievement() {
        val counts = NoteCounts(tap = 500, hold = 50, slide = 40, touch = 20, breakCount = 30)
        val precomp = AchievementCalculator.buildBreakPrecomp(counts.breakCount)
        assertTrue(AchievementCalculator.verifyAchievement(101.0000, counts, precomp))
        assertFalse(AchievementCalculator.verifyAchievement(101.5000, counts, precomp))
    }
}
