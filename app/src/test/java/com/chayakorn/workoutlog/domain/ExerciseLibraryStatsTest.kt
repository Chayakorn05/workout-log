package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkingSetRecordRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseLibraryStatsTest {

    private fun row(
        exerciseId: Long,
        sessionId: Long,
        sessionStartedAt: Long,
        weightKg: Double,
        reps: Int,
        setOrder: Int = 1,
        isWarmup: Boolean = false,
        sessionIsDeload: Boolean = false,
    ) = WorkingSetRecordRow(
        set = SetLog(
            id = sessionId * 100 + setOrder,
            sessionId = sessionId,
            exerciseId = exerciseId,
            setOrder = setOrder,
            isWarmup = isWarmup,
            weightKg = weightKg,
            reps = reps,
            loggedAt = sessionStartedAt + setOrder * 1_000L,
        ),
        exerciseName = "Ex $exerciseId",
        sessionStartedAt = sessionStartedAt,
        sessionIsDeload = sessionIsDeload,
    )

    @Test fun `empty or warmup-only history returns empty stats`() {
        assertTrue(ExerciseLibraryStats.compute(emptyList()).isEmpty())
        val warmups = listOf(row(1L, 1L, 1_000L, 60.0, 8, isWarmup = true))
        assertTrue(ExerciseLibraryStats.compute(warmups).isEmpty())
    }

    @Test fun `returns last working set of most recent session and all-time best non-deload e1RM`() {
        val rows = listOf(
            // รอบ 1 หนักกว่า: 90 kg × 6 (e1RM = 108)
            row(1L, sessionId = 1L, sessionStartedAt = 1_000L, weightKg = 90.0, reps = 6, setOrder = 1),
            // รอบ 2 ล่าสุด: เซ็ตสุดท้าย 80 kg × 8 (e1RM = 101.33)
            row(1L, sessionId = 2L, sessionStartedAt = 2_000L, weightKg = 80.0, reps = 10, setOrder = 1),
            row(1L, sessionId = 2L, sessionStartedAt = 2_000L, weightKg = 80.0, reps = 8, setOrder = 2),
        )
        val stat = ExerciseLibraryStats.compute(rows)[1L]!!
        assertEquals(80.0, stat.lastWeightKg!!, 1e-9)
        assertEquals(8, stat.lastReps)
        assertEquals(90.0 * (1 + 6 / 30.0), stat.bestE1rm!!, 1e-9)
    }

    @Test fun `excludes deload and over-12-rep sets from best e1RM while keeping last working set`() {
        val rows = listOf(
            // ท่า 1: มีเฉพาะรอบ deload -> มีค่าล่าสุด แต่ไม่มี bestE1rm
            row(1L, sessionId = 1L, sessionStartedAt = 1_000L, weightKg = 50.0, reps = 8, sessionIsDeload = true),
            // ท่า 2: มีเฉพาะเซ็ต > 12 ครั้ง -> มีค่าล่าสุด แต่ไม่มี bestE1rm
            row(2L, sessionId = 1L, sessionStartedAt = 1_000L, weightKg = 15.0, reps = 15),
        )
        val stats = ExerciseLibraryStats.compute(rows)
        assertEquals(50.0, stats[1L]!!.lastWeightKg!!, 1e-9)
        assertEquals(8, stats[1L]!!.lastReps)
        assertNull(stats[1L]!!.bestE1rm)

        assertEquals(15.0, stats[2L]!!.lastWeightKg!!, 1e-9)
        assertEquals(15, stats[2L]!!.lastReps)
        assertNull(stats[2L]!!.bestE1rm)
    }
}
