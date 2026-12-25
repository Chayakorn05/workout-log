package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.ExerciseGoal
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.SetWithSessionTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseGoalsTest {

    private fun row(
        exerciseId: Long = 1L,
        sessionStartedAt: Long,
        weightKg: Double,
        reps: Int,
        isWarmup: Boolean = false,
        sessionIsDeload: Boolean = false,
        id: Long = sessionStartedAt,
    ) = SetWithSessionTime(
        set = SetLog(
            id = id,
            sessionId = sessionStartedAt,
            exerciseId = exerciseId,
            setOrder = 1,
            isWarmup = isWarmup,
            weightKg = weightKg,
            reps = reps,
            loggedAt = sessionStartedAt,
        ),
        sessionStartedAt = sessionStartedAt,
        sessionIsDeload = sessionIsDeload,
    )

    @Test
    fun `no qualifying sets returns null best and zero fraction`() {
        val goal = ExerciseGoal(exerciseId = 1L, weightKg = 100.0, reps = 8)
        val rows = listOf(
            row(sessionStartedAt = 1000L, weightKg = 110.0, reps = 7), // reps น้อยกว่าเป้า
            row(sessionStartedAt = 2000L, weightKg = 100.0, reps = 8, isWarmup = true),
            row(sessionStartedAt = 3000L, weightKg = 100.0, reps = 8, sessionIsDeload = true),
            row(exerciseId = 2L, sessionStartedAt = 4000L, weightKg = 120.0, reps = 10),
        )
        val p = ExerciseGoals.progress(goal, rows)
        assertNull(p.bestWeightKg)
        assertNull(p.bestReps)
        assertEquals(100.0, p.remainingKg, 1e-9)
        assertEquals(0f, p.fraction, 1e-6f)
        assertNull(p.reachedAt)
        assertFalse(p.isReached)
    }

    @Test
    fun `best picks heaviest set with reps at least goal and breaks ties by most reps`() {
        val goal = ExerciseGoal(exerciseId = 1L, weightKg = 100.0, reps = 8)
        val rows = listOf(
            row(sessionStartedAt = 1000L, weightKg = 70.0, reps = 12, id = 1),
            row(sessionStartedAt = 2000L, weightKg = 80.0, reps = 8, id = 2),
            row(sessionStartedAt = 3000L, weightKg = 80.0, reps = 10, id = 3),
            row(sessionStartedAt = 4000L, weightKg = 95.0, reps = 5, id = 4), // ไม่นับเพราะ reps < 8
        )
        val p = ExerciseGoals.progress(goal, rows)
        assertEquals(80.0, p.bestWeightKg!!, 1e-9)
        assertEquals(10, p.bestReps)
        assertEquals(20.0, p.remainingKg, 1e-9)
        assertEquals(0.8f, p.fraction, 1e-6f)
        assertNull(p.reachedAt)
        assertFalse(p.isReached)
    }

    @Test
    fun `reachedAt uses earliest session meeting weight and reps excluding warmup and deload`() {
        val goal = ExerciseGoal(exerciseId = 1L, weightKg = 100.0, reps = 5)
        val rows = listOf(
            row(sessionStartedAt = 1000L, weightKg = 105.0, reps = 5, isWarmup = true),
            row(sessionStartedAt = 2000L, weightKg = 105.0, reps = 5, sessionIsDeload = true),
            row(sessionStartedAt = 5000L, weightKg = 110.0, reps = 6),
            row(sessionStartedAt = 3000L, weightKg = 100.0, reps = 5), // เร็วที่สุดที่เป็นเซ็ตจริง
        )
        val p = ExerciseGoals.progress(goal, rows)
        assertEquals(110.0, p.bestWeightKg!!, 1e-9)
        assertEquals(6, p.bestReps)
        assertEquals(0.0, p.remainingKg, 1e-9)
        assertEquals(1f, p.fraction, 1e-6f)
        assertEquals(3000L, p.reachedAt)
        assertTrue(p.isReached)
    }
}
