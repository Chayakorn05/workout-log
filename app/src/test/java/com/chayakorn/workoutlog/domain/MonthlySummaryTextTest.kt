package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class MonthlySummaryTextTest {

    private fun summary(
        month: YearMonth = YearMonth.of(2026, 12),
        isCurrentMonth: Boolean = true,
        current: MonthTotals = MonthTotals(13, 12_500.0, 9, 120),
        previous: MonthTotals? = MonthTotals(12, 11_500.0, 9, 150),
        comparedThroughDay: Int? = 25,
        volumeChangePercent: Int? = 8,
    ) = MonthlySummary(
        month = month,
        isCurrentMonth = isCurrentMonth,
        current = current,
        previous = previous,
        previousMonth = month.minusMonths(1),
        comparedThroughDay = comparedThroughDay,
        volumeChangePercent = volumeChangePercent,
        improvements = emptyList(),
        goalsReached = emptyList(),
    )

    @Test
    fun `comparisonPeriod covers current month, day 1, finished month, and no previous`() {
        assertEquals(
            "ถึงวันนี้ · เทียบ 1–25 พ.ย.",
            MonthlySummaryText.comparisonPeriod(summary(isCurrentMonth = true, comparedThroughDay = 25)),
        )
        assertEquals(
            "ถึงวันนี้ · เทียบ 1 พ.ย.",
            MonthlySummaryText.comparisonPeriod(summary(isCurrentMonth = true, comparedThroughDay = 1)),
        )
        assertEquals(
            "เทียบทั้งเดือน พ.ย.",
            MonthlySummaryText.comparisonPeriod(summary(isCurrentMonth = false, comparedThroughDay = null)),
        )
        assertEquals(
            "ยังไม่มีเดือนก่อนให้เทียบ",
            MonthlySummaryText.comparisonPeriod(summary(previous = null, volumeChangePercent = null)),
        )
    }

    @Test
    fun `countDelta handles increase, decrease with typographic minus, same, and null previous`() {
        val nov = YearMonth.of(2026, 11)
        assertEquals(DeltaText("+1 จาก พ.ย.", true), MonthlySummaryText.countDelta(13, 12, nov))
        assertEquals(DeltaText("−30 จาก พ.ย.", false), MonthlySummaryText.countDelta(120, 150, nov))
        assertEquals(DeltaText("เท่าเดิม", false), MonthlySummaryText.countDelta(9, 9, nov))
        assertNull(MonthlySummaryText.countDelta(5, null, nov))
    }

    @Test
    fun `volumeDelta handles positive, negative, zero, empty previous, and null previous`() {
        assertEquals(DeltaText("+8% จาก พ.ย.", true), MonthlySummaryText.volumeDelta(summary(volumeChangePercent = 8)))
        assertEquals(DeltaText("−5% จาก พ.ย.", false), MonthlySummaryText.volumeDelta(summary(volumeChangePercent = -5)))
        assertEquals(DeltaText("เท่าเดิม", false), MonthlySummaryText.volumeDelta(summary(volumeChangePercent = 0)))
        assertEquals(
            DeltaText("พ.ย. ไม่มีข้อมูล", false),
            MonthlySummaryText.volumeDelta(
                summary(previous = MonthTotals(0, 0.0, 0, 0), volumeChangePercent = null)
            ),
        )
        assertNull(MonthlySummaryText.volumeDelta(summary(previous = null, volumeChangePercent = null)))
    }

    @Test
    fun `homeCardTitle and homeCardSubtitle format with percent and fallback number`() {
        assertEquals("สรุปธันวาคมพร้อมแล้ว", MonthlySummaryText.homeCardTitle(YearMonth.of(2026, 12)))
        assertEquals(
            "ซ้อม 13 ครั้ง · Volume +8% · PR 9 ครั้ง",
            MonthlySummaryText.homeCardSubtitle(summary(volumeChangePercent = 8)),
        )
        assertEquals(
            "ซ้อม 13 ครั้ง · Volume −12% · PR 9 ครั้ง",
            MonthlySummaryText.homeCardSubtitle(summary(volumeChangePercent = -12)),
        )
        assertEquals(
            "ซ้อม 13 ครั้ง · Volume 12,500 kg · PR 9 ครั้ง",
            MonthlySummaryText.homeCardSubtitle(summary(volumeChangePercent = null)),
        )
    }

    @Test
    fun `improvementDetail and goalReachedDetail format accurately`() {
        assertEquals(
            "e1RM 68.7 → 72.2 kg",
            MonthlySummaryText.improvementDetail(ExerciseImprovement(1L, "RDL", 68.66, 72.24)),
        )
        assertEquals(
            "100 kg × 8",
            MonthlySummaryText.goalReachedDetail(MonthlyGoalReached(2L, "Leg Press", 100.0, 8)),
        )
    }

    @Test
    fun `resolveMonth handles invalid value and clamps out of range`() {
        val available = listOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11), YearMonth.of(2026, 12))
        val fallback = YearMonth.of(2026, 12)

        assertEquals(YearMonth.of(2026, 11), MonthlySummaryText.resolveMonth("2026-11", available, fallback))
        assertEquals(YearMonth.of(2026, 12), MonthlySummaryText.resolveMonth("bad-value", available, fallback))
        assertEquals(YearMonth.of(2026, 10), MonthlySummaryText.resolveMonth("2025-01", available, fallback))
        assertEquals(YearMonth.of(2026, 12), MonthlySummaryText.resolveMonth("2027-03", available, fallback))
        assertTrue(MonthlySummaryText.volumeDelta(summary(volumeChangePercent = 1))!!.isIncrease)
        assertFalse(MonthlySummaryText.volumeDelta(summary(volumeChangePercent = 0))!!.isIncrease)
    }

    @Test
    fun `homeCardSubtitle shows cardio minutes when the month had only cardio`() {
        val text = MonthlySummaryText.homeCardSubtitle(summary(current = MonthTotals(0, 0.0, 0, 90), volumeChangePercent = -100))
        assertEquals("คาร์ดิโอ 90 นาที", text)
    }
}
