package com.day.songcollection.calculator

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

enum class NoteType(val label: String) {
    TAP("TAP"),
    HOLD("HOLD"),
    SLIDE("SLIDE"),
    TOUCH("TOUCH"),
    BREAK("BREAK")
}

enum class JudgmentType {
    PERFECT, GREAT, GOOD, MISS
}

enum class CalcMode(val code: String, val label: String) {
    THEORY_LOSS("101-", "101- 理论倒扣"),
    MAX_LOSS("100-", "100- 满分倒扣"),
    ADDITIVE("0+", "0+ 累加得分")
}

data class NoteCounts(
    val tap: Int = 0,
    val hold: Int = 0,
    val slide: Int = 0,
    val touch: Int = 0,
    val breakCount: Int = 0
) {
    val totalNotes: Int get() = tap + hold + slide + touch + breakCount
}

data class RowJudgmentCounts(
    val cp: Int = 0,
    val pf: Int = 0,
    val gr: Int = 0,
    val gd: Int = 0,
    val ms: Int = 0
) {
    val total: Int get() = cp + pf + gr + gd + ms
}

data class MatrixInput(
    val tap: RowJudgmentCounts = RowJudgmentCounts(),
    val hold: RowJudgmentCounts = RowJudgmentCounts(),
    val slide: RowJudgmentCounts = RowJudgmentCounts(),
    val touch: RowJudgmentCounts = RowJudgmentCounts(),
    val breakRow: RowJudgmentCounts = RowJudgmentCounts()
)

data class BreakSplit(
    val pf075: Int,
    val pf050: Int,
    val gr2000: Int,
    val gr1500: Int,
    val gr1250: Int
)

data class CalcResult(
    val achievement: Double,
    val split: BreakSplit
)

data class TapGreatTolerance(
    val tolerance: Int,
    val achievable: Boolean
)

data class BreakToleranceResult(
    val achievable: Boolean,
    val text: String
)

class BreakPrecomp(val min: LongArray, val max: LongArray)

object AchievementCalculator {

    val BASIC_PERFECT = mapOf(
        NoteType.TAP to 1.0,
        NoteType.HOLD to 2.0,
        NoteType.SLIDE to 3.0,
        NoteType.TOUCH to 1.0,
        NoteType.BREAK to 5.0
    )

    val BASIC_GREAT = mapOf(
        NoteType.TAP to 0.8,
        NoteType.HOLD to 1.6,
        NoteType.SLIDE to 2.4,
        NoteType.TOUCH to 0.8
    )
    val BREAK_GREAT = listOf(4.0, 3.0, 2.5)

    val BASIC_GOOD = mapOf(
        NoteType.TAP to 0.5,
        NoteType.HOLD to 1.0,
        NoteType.SLIDE to 1.5,
        NoteType.TOUCH to 0.5,
        NoteType.BREAK to 2.0
    )

    const val BREAK_BONUS_CP = 1.0
    val BREAK_BONUS_PF = listOf(0.75, 0.5)
    const val BREAK_BONUS_GR = 0.4
    const val BREAK_BONUS_GD = 0.3

    fun calcTotal(counts: NoteCounts): Double {
        return counts.tap * 1.0 +
            counts.hold * 2.0 +
            counts.slide * 3.0 +
            counts.touch * 1.0 +
            counts.breakCount * 5.0
    }

    private fun formatPct(value: Double): String {
        return if (value.isFinite()) String.format(Locale.US, "%.4f%%", value) else "-"
    }

    fun calculateCell(
        note: NoteType,
        judgment: JudgmentType,
        mode: CalcMode,
        totalWeight: Double,
        breakNum: Int
    ): List<String> {
        if (totalWeight <= 0.0 || (note == NoteType.BREAK && breakNum <= 0)) {
            return listOf("-")
        }

        fun lossBase() = (5.0 / totalWeight) * 100.0

        if (note == NoteType.BREAK && judgment == JudgmentType.PERFECT) {
            val critical = BREAK_BONUS_CP / breakNum
            return when (mode) {
                CalcMode.MAX_LOSS -> listOf(
                    formatPct(critical),
                    formatPct(BREAK_BONUS_PF[0] / breakNum),
                    formatPct(critical - BREAK_BONUS_PF[1] / breakNum)
                )
                CalcMode.THEORY_LOSS -> listOf(
                    formatPct(0.0),
                    formatPct(BREAK_BONUS_PF[0] / breakNum - critical),
                    formatPct(BREAK_BONUS_PF[1] / breakNum - critical)
                )
                CalcMode.ADDITIVE -> {
                    val base = lossBase()
                    listOf(
                        formatPct(base + critical),
                        formatPct(base + BREAK_BONUS_PF[0] / breakNum),
                        formatPct(base + BREAK_BONUS_PF[1] / breakNum)
                    )
                }
            }
        }

        if (note == NoteType.BREAK && judgment == JudgmentType.GREAT) {
            return BREAK_GREAT.map { v ->
                val percentage = (v / totalWeight) * 100.0 + BREAK_BONUS_GR / breakNum
                if (mode == CalcMode.ADDITIVE) {
                    formatPct(percentage)
                } else {
                    val critLoss = if (mode == CalcMode.THEORY_LOSS) BREAK_BONUS_CP / breakNum else 0.0
                    formatPct(percentage - lossBase() - critLoss)
                }
            }
        }

        var v = when (judgment) {
            JudgmentType.PERFECT -> BASIC_PERFECT[note] ?: 0.0
            JudgmentType.GREAT -> BASIC_GREAT[note] ?: 0.0
            JudgmentType.GOOD -> BASIC_GOOD[note] ?: 0.0
            JudgmentType.MISS -> 0.0
        }
        var bonus = if (note == NoteType.BREAK) {
            if (judgment == JudgmentType.GOOD) BREAK_BONUS_GD else 0.0
        } else 0.0

        if (mode != CalcMode.ADDITIVE) {
            val perfectVal = BASIC_PERFECT[note] ?: 0.0
            when (judgment) {
                JudgmentType.PERFECT -> v = 0.0
                JudgmentType.GREAT -> v = perfectVal - (BASIC_GREAT[note] ?: 0.0)
                JudgmentType.GOOD -> {
                    v = perfectVal - (BASIC_GOOD[note] ?: 0.0)
                    if (note == NoteType.BREAK) {
                        bonus = if (mode == CalcMode.THEORY_LOSS) BREAK_BONUS_CP - BREAK_BONUS_GD else -BREAK_BONUS_GD
                    }
                }
                JudgmentType.MISS -> {
                    v = perfectVal
                    if (note == NoteType.BREAK && mode == CalcMode.THEORY_LOSS) {
                        bonus = BREAK_BONUS_CP
                    }
                }
            }
        }

        var percentage = (v / totalWeight) * 100.0
        if (note == NoteType.BREAK) {
            percentage += bonus / breakNum
        }

        val displayVal = if (mode == CalcMode.ADDITIVE) percentage else -percentage
        return listOf(formatPct(displayVal))
    }

    fun calcAchievement(
        matrix: MatrixInput,
        split: BreakSplit,
        totalWeight: Double,
        breakNum: Int
    ): Double {
        if (totalWeight <= 0.0 || breakNum <= 0) return 0.0

        var baseScore = 0.0
        val nonBreakRows = listOf(
            Triple(matrix.tap, 1.0, Pair(0.8, 0.5)),
            Triple(matrix.hold, 2.0, Pair(1.6, 1.0)),
            Triple(matrix.slide, 3.0, Pair(2.4, 1.5)),
            Triple(matrix.touch, 1.0, Pair(0.8, 0.5))
        )
        for ((row, pW, grGd) in nonBreakRows) {
            baseScore += (row.cp + row.pf) * pW + row.gr * grGd.first + row.gd * grGd.second
        }

        val bRow = matrix.breakRow
        baseScore += bRow.cp * 5.0 +
            split.pf075 * 5.0 +
            split.pf050 * 5.0 +
            split.gr2000 * 4.0 +
            split.gr1500 * 3.0 +
            split.gr1250 * 2.5 +
            bRow.gd * 2.0 +
            bRow.ms * 0.0

        val baseAch = (baseScore / totalWeight) * 100.0
        val bonusAch = (bRow.cp * BREAK_BONUS_CP +
            split.pf075 * BREAK_BONUS_PF[0] +
            split.pf050 * BREAK_BONUS_PF[1] +
            (split.gr2000 + split.gr1500 + split.gr1250) * BREAK_BONUS_GR +
            bRow.gd * BREAK_BONUS_GD) / breakNum

        return Math.round((baseAch + bonusAch) * 10000.0) / 10000.0
    }

    fun enumerateBreakSplits(
        matrix: MatrixInput,
        totalWeight: Double,
        breakNum: Int
    ): List<CalcResult> {
        val pfTotal = matrix.breakRow.pf
        val grTotal = matrix.breakRow.gr
        val results = mutableListOf<CalcResult>()

        for (pf075 in 0..pfTotal) {
            val pf050 = pfTotal - pf075
            for (gr2000 in 0..grTotal) {
                for (gr1500 in 0..(grTotal - gr2000)) {
                    val gr1250 = grTotal - gr2000 - gr1500
                    val split = BreakSplit(pf075, pf050, gr2000, gr1500, gr1250)
                    val ach = calcAchievement(matrix, split, totalWeight, breakNum)
                    results.add(CalcResult(ach, split))
                }
            }
        }
        return results
    }

    fun sortByTarget(results: List<CalcResult>, target: Double): List<CalcResult> {
        return results.sortedBy { kotlin.math.abs(it.achievement - target) }
    }

    fun calcTapGreatTolerance(startingAch: Double, totalWeight: Double): TapGreatTolerance {
        if (totalWeight <= 0.0 || startingAch <= 100.5) {
            return TapGreatTolerance(0, false)
        }

        var k = max(0, floor(((startingAch - 100.5) * totalWeight) / 20.0).toInt())

        while (true) {
            val nextK = k + 1
            val nextAch = Math.round((startingAch - (nextK * 0.2 / totalWeight) * 100.0) * 10000.0) / 10000.0
            if (nextAch > 100.5) {
                k = nextK
            } else {
                break
            }
        }

        while (k > 0) {
            val currentAch = Math.round((startingAch - (k * 0.2 / totalWeight) * 100.0) * 10000.0) / 10000.0
            if (currentAch > 100.5) {
                break
            }
            k--
        }

        val finalAch = Math.round((startingAch - (k * 0.2 / totalWeight) * 100.0) * 10000.0) / 10000.0
        return if (finalAch > 100.5) {
            TapGreatTolerance(k, true)
        } else {
            TapGreatTolerance(0, false)
        }
    }

    fun calcBreakMatrixTolerance(counts: NoteCounts, matrix: MatrixInput): BreakToleranceResult {
        val t = calcTotal(counts)
        val bNum = counts.breakCount
        if (t <= 0 || bNum <= 0) {
            return BreakToleranceResult(false, "不可达成 (无 BREAK 物量)")
        }

        var nonBreakScore = 0.0
        nonBreakScore += (matrix.tap.cp + matrix.tap.pf) * 1.0 + matrix.tap.gr * 0.8 + matrix.tap.gd * 0.5
        nonBreakScore += (matrix.hold.cp + matrix.hold.pf) * 2.0 + matrix.hold.gr * 1.6 + matrix.hold.gd * 1.0
        nonBreakScore += (matrix.slide.cp + matrix.slide.pf) * 3.0 + matrix.slide.gr * 2.4 + matrix.slide.gd * 1.5
        nonBreakScore += (matrix.touch.cp + matrix.touch.pf) * 1.0 + matrix.touch.gr * 0.8 + matrix.touch.gd * 0.5

        val bRow = matrix.breakRow
        val breakBaseBest = bRow.cp * 5.0 + bRow.pf * 5.0 + bRow.gr * 4.0 + bRow.gd * 2.0
        val bonusBest = (bRow.cp * 1.0 + bRow.pf * 0.75 + bRow.gr * 0.4 + bRow.gd * 0.3) / bNum
        val achBest = Math.round(((nonBreakScore + breakBaseBest) / t * 100.0 + bonusBest) * 10000.0) / 10000.0
        val tolBest = calcTapGreatTolerance(achBest, t)

        val breakBaseWorst = bRow.cp * 5.0 + bRow.pf * 5.0 + bRow.gr * 2.5 + bRow.gd * 2.0
        val bonusWorst = (bRow.cp * 1.0 + bRow.pf * 0.50 + bRow.gr * 0.4 + bRow.gd * 0.3) / bNum
        val achWorst = Math.round(((nonBreakScore + breakBaseWorst) / t * 100.0 + bonusWorst) * 10000.0) / 10000.0
        val tolWorst = calcTapGreatTolerance(achWorst, t)

        if (!tolBest.achievable && !tolWorst.achievable) {
            return BreakToleranceResult(false, "不可达成 (达成率 ≤ 100.5000%)")
        }

        if (tolBest.tolerance == tolWorst.tolerance) {
            return BreakToleranceResult(true, "允许 ${tolBest.tolerance} 个粉 Tap")
        }

        return BreakToleranceResult(true, "允许 ${tolWorst.tolerance} ~ ${tolBest.tolerance} 个粉 Tap")
    }

    private fun gcd(a: Long, b: Long): Long {
        var x = a
        var y = b
        while (y != 0L) {
            val t = y
            y = x % y
            x = t
        }
        return x
    }

    private fun lcm(a: Long, b: Long): Long {
        if (a == 0L || b == 0L) return 0L
        return (a / gcd(a, b)) * b
    }

    fun buildBreakPrecomp(breakNum: Int): BreakPrecomp {
        val size = breakNum * 20 + 1
        val bpMin = LongArray(size) { Long.MAX_VALUE }
        val bpMax = LongArray(size) { -1L }

        for (s in 0..breakNum) {
            for (gr in 0..(breakNum - s)) {
                val bbGrMin = gr * 50L
                val bbGrMax = gr * 80L
                for (gd in 0..(breakNum - s - gr)) {
                    val bp20Base = 10L * s + 8L * gr + 6L * gd
                    val bb20Base = 100L * s + 40L * gd
                    val curMin = bb20Base + bbGrMin
                    val curMax = bb20Base + bbGrMax
                    var extra5 = 0L
                    while (extra5 <= 10L * s) {
                        val bp20 = (bp20Base + extra5).toInt()
                        if (bp20 > breakNum * 20) break
                        if (curMin < bpMin[bp20]) bpMin[bp20] = curMin
                        if (curMax > bpMax[bp20]) bpMax[bp20] = curMax
                        extra5 += 5L
                    }
                }
            }
        }
        return BreakPrecomp(bpMin, bpMax)
    }

    fun verifyAchievement(
        achievement: Double,
        counts: NoteCounts,
        precomp: BreakPrecomp = buildBreakPrecomp(counts.breakCount)
    ): Boolean {
        val total = counts.tap + counts.hold * 2L + counts.slide * 3L + counts.touch + counts.breakCount * 5L
        val breakNum = counts.breakCount.toLong()
        if (total == 0L || breakNum == 0L) return false

        val aN = (achievement * 10000.0).roundToLong()
        val denom = lcm(total, breakNum * 20L)
        val c1 = 5L * denom / total
        val c2 = denom / (breakNum * 20L)

        val kLo = ceil((2.0 * aN - 1.0) * denom / 20000.0).toLong()
        val kHi = ceil((aN + 1.0) * denom / 10000.0).toLong() - 1L

        val maxNB20 = counts.tap * 20L + counts.hold * 40L + counts.slide * 60L + counts.touch * 20L
        val maxBase20 = breakNum * 100L + maxNB20

        for (bp20 in 0..(counts.breakCount * 20)) {
            val numLo = max(0L, kLo - bp20 * c2)
            val numHi = kHi - bp20 * c2
            if (numHi < 0L) break

            val startNum = ceil(numLo.toDouble() / c1).toLong() * c1
            if (startNum > numHi) continue

            val bbLoBp = precomp.min[bp20]
            val bbHiBp = precomp.max[bp20]
            if (bbHiBp < 0L) continue

            var num = startNum
            while (num <= numHi) {
                val baseScore20 = num / c1
                if (baseScore20 > maxBase20) break

                val bbLo = max(max(0L, baseScore20 - maxNB20), bbLoBp)
                val bbHi = min(min(baseScore20, breakNum * 100L), bbHiBp)
                if (bbLo <= bbHi) {
                    val bb20Start = ceil(bbLo.toDouble() / 10.0).toLong() * 10L
                    if (bb20Start <= bbHi) {
                        var bb20 = bb20Start
                        while (bb20 <= bbHi) {
                            val nb20 = (baseScore20 - bb20).toInt()
                            if (canNonBreakReach(nb20, counts.tap, counts.hold, counts.slide, counts.touch)) {
                                return true
                            }
                            bb20 += 10L
                        }
                    }
                }
                num += c1
            }
        }
        return false
    }

    private data class Loss(val gr: Int, val gd: Int, val ms: Int)

    private fun canNonBreakReach(s: Int, tap: Int, hold: Int, slide: Int, touch: Int): Boolean {
        if (s < 0) return false
        val ns = intArrayOf(tap, hold, slide, touch)
        val perfectW = intArrayOf(20, 40, 60, 20)
        val maxS = intArrayOf(tap * 20, hold * 40, slide * 60, touch * 20)
        val losses = arrayOf(
            Loss(4, 10, 20),
            Loss(8, 20, 40),
            Loss(12, 30, 60),
            Loss(4, 10, 20)
        )
        var remaining = s

        for (i in 0..3) {
            val n = ns[i]
            val max = maxS[i]
            val loss = losses[i]

            var laterMax = 0
            for (j in (i + 1)..3) {
                laterMax += maxS[j]
            }

            val minContrib = max(0, remaining - laterMax)
            val maxContrib = min(max, remaining)
            if (minContrib > maxContrib) return false

            val maxScore = n * perfectW[i]
            val minLoss = maxScore - maxContrib
            val maxLoss = maxScore - minContrib
            if (minLoss > n * loss.ms) return false

            val g = gcdInt(gcdInt(loss.gr, loss.gd), loss.ms)
            val startLoss = ceil(minLoss.toDouble() / g).toInt() * g
            val endLoss = min(maxLoss, n * loss.ms)
            if (startLoss > endLoss) return false

            var foundLoss = -1
            for (lv in startLoss..endLoss step g) {
                if (canDecomposeLoss(lv, n, loss.gr, loss.gd, loss.ms)) {
                    foundLoss = lv
                    break
                }
            }
            if (foundLoss < 0) return false
            remaining -= (maxScore - foundLoss)
        }
        return remaining == 0
    }

    private fun canDecomposeLoss(lossTotal: Int, maxCount: Int, gr: Int, gd: Int, ms: Int): Boolean {
        val maxMS = min(lossTotal / ms, maxCount)
        for (c in maxMS downTo 0) {
            val rem1 = lossTotal - c * ms
            val maxGD = min(rem1 / gd, maxCount - c)
            for (b in maxGD downTo 0) {
                val rem2 = rem1 - b * gd
                if (rem2 % gr != 0) continue
                val a = rem2 / gr
                if (a in 0..(maxCount - c - b)) return true
            }
        }
        return false
    }

    private fun gcdInt(a: Int, b: Int): Int {
        var x = a
        var y = b
        while (y != 0) {
            val t = y
            y = x % y
            x = t
        }
        return x
    }
}
