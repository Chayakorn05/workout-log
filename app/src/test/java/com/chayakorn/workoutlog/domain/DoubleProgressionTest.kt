package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DoubleProgressionTest {

    // เหมือน Incline Bench Press: 2 เซ็ต × 8–10 ครั้ง, RIR 1.5, +2.5 kg
    private val target = ProgressionTarget(targetSets = 2, minReps = 8, maxReps = 10, targetRir = 1.5, incrementKg = 2.5)

    @Test fun `increase when all working sets hit max reps at target RIR`() {
        val advice = DoubleProgression.advise(listOf(working(60.0, 10, 1.0), working(60.0, 10, 0.0)), target)
        assertEquals(ProgressionAdvice.IncreaseWeight(60.0, 62.5, 8), advice)
        assertEquals("พร้อมเพิ่มน้ำหนักเป็น 62.5 kg (เป้าใหม่: 8 ครั้ง)", DoubleProgression.message(advice))
    }

    @Test fun `keep when one set misses max reps`() {
        val advice = DoubleProgression.advise(listOf(working(60.0, 10, 1.0), working(60.0, 9, 1.0)), target)
        assertEquals(ProgressionAdvice.KeepWeight(60.0), advice)
        assertEquals("คงน้ำหนักเดิม พยายามเพิ่มให้ได้อย่างน้อย +1 ครั้ง", DoubleProgression.message(advice))
    }

    @Test fun `keep when RIR is above target`() {
        // target 1.5: RIR 2 ยังเหลือแรงเกินเป้า
        val advice = DoubleProgression.advise(listOf(working(60.0, 10, 2.0), working(60.0, 10, 1.0)), target)
        assertEquals(ProgressionAdvice.KeepWeight(60.0), advice)
    }

    @Test fun `keep when RIR not recorded`() {
        val advice = DoubleProgression.advise(listOf(working(60.0, 10, null), working(60.0, 10, 1.0)), target)
        assertEquals(ProgressionAdvice.KeepWeight(60.0), advice)
    }

    @Test fun `keep when fewer working sets than target`() {
        val advice = DoubleProgression.advise(listOf(working(60.0, 12, 0.0)), target)
        assertEquals(ProgressionAdvice.KeepWeight(60.0), advice)
    }

    @Test fun `warm-up sets are ignored`() {
        val sets = listOf(warmup(30.0, 5), warmup(45.0, 3), working(60.0, 10, 1.0), working(60.0, 10, 1.0))
        assertEquals(ProgressionAdvice.IncreaseWeight(60.0, 62.5, 8), DoubleProgression.advise(sets, target))
    }

    @Test fun `no history when only warm-up or empty`() {
        assertEquals(ProgressionAdvice.NoHistory, DoubleProgression.advise(emptyList(), target))
        assertEquals(ProgressionAdvice.NoHistory, DoubleProgression.advise(listOf(warmup(20.0, 10)), target))
        assertNull(DoubleProgression.message(ProgressionAdvice.NoHistory))
    }

    @Test fun `base weight is heaviest working set`() {
        val advice = DoubleProgression.advise(listOf(working(62.5, 10, 1.0), working(60.0, 11, 1.0)), target)
        assertEquals(ProgressionAdvice.IncreaseWeight(62.5, 65.0, 8), advice)
    }

    @Test fun `lower body increment of 5 kg and RIR 0_5 target`() {
        val lateral = ProgressionTarget(2, 12, 15, targetRir = 0.5, incrementKg = 5.0)
        assertEquals(
            ProgressionAdvice.IncreaseWeight(100.0, 105.0, 12),
            DoubleProgression.advise(listOf(working(100.0, 15, 0.0), working(100.0, 15, 0.0)), lateral)
        )
        // RIR 1 > 0.5 -> ยังไม่ผ่าน
        assertEquals(
            ProgressionAdvice.KeepWeight(100.0),
            DoubleProgression.advise(listOf(working(100.0, 15, 1.0), working(100.0, 15, 0.0)), lateral)
        )
    }

    @Test fun `new weight has no floating point noise`() {
        val t = target.copy(incrementKg = 0.1)
        val advice = DoubleProgression.advise(listOf(working(0.2, 10, 0.0), working(0.2, 10, 0.0)), t)
        assertEquals(ProgressionAdvice.IncreaseWeight(0.2, 0.3, 8), advice)
    }
}
