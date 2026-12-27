package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutMathTest {

    @Test fun `e1rm uses Epley formula`() {
        assertEquals(80.0, WorkoutMath.e1rm(60.0, 10)!!, 1e-9)   // 60 × (1 + 10/30)
        assertEquals(100.0 + 100.0 / 30, WorkoutMath.e1rm(100.0, 1)!!, 1e-9)  // ≈ 103.33
    }

    @Test fun `e1rm only for 1 to 12 reps and positive weight`() {
        assertEquals(56.0, WorkoutMath.e1rm(40.0, 12)!!, 1e-9)   // 40 × (1 + 12/30)
        assertNull(WorkoutMath.e1rm(40.0, 13))
        assertNull(WorkoutMath.e1rm(40.0, 0))
        assertNull(WorkoutMath.e1rm(0.0, 10))
    }

    @Test fun `e1rm ignores warm-up`() {
        assertNull(WorkoutMath.e1rm(warmup(40.0, 5)))
        assertEquals(70.0, WorkoutMath.bestE1rm(listOf(warmup(100.0, 5), working(60.0, 5)))!!, 1e-9)
    }

    @Test fun `total volume counts working sets only`() {
        val sets = listOf(warmup(20.0, 10), working(60.0, 8), working(62.5, 6))
        assertEquals(60.0 * 8 + 62.5 * 6, WorkoutMath.totalVolume(sets), 1e-9)
        assertEquals(2, WorkoutMath.workingSetCount(sets))
    }

    @Test fun `effective set needs RIR at most 3 and not warm-up`() {
        assertTrue(WorkoutMath.isEffective(working(60.0, 8, rir = 3.0)))
        assertTrue(WorkoutMath.isEffective(working(60.0, 8, rir = 0.0)))
        assertFalse(WorkoutMath.isEffective(working(60.0, 8, rir = 4.0)))
        assertFalse(WorkoutMath.isEffective(working(60.0, 8, rir = null)))
        assertFalse(WorkoutMath.isEffective(warmup(20.0, 10)))
    }

    @Test fun `max weight ignores warm-up`() {
        assertEquals(60.0, WorkoutMath.maxWeight(listOf(warmup(100.0, 1), working(60.0, 8)))!!, 1e-9)
        assertNull(WorkoutMath.maxWeight(listOf(warmup(100.0, 1))))
    }

    @Test fun `missingRirCount counts only working sets with null RIR`() {
        val sets = listOf(
            warmup(20.0, 10),
            working(60.0, 8, rir = null),
            working(60.0, 8, rir = 2.0),
            working(60.0, 7, rir = null),
        )
        assertEquals(2, WorkoutMath.missingRirCount(sets))
        assertEquals(0, WorkoutMath.missingRirCount(emptyList()))
        assertEquals(0, WorkoutMath.missingRirCount(listOf(warmup(20.0, 10), working(60.0, 8, rir = 0.0))))
    }
}
