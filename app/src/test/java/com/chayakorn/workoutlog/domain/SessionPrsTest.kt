package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionPrsTest {

    private fun set(
        id: Long,
        exerciseId: Long = 1L,
        sessionId: Long = 10L,
        setOrder: Int = 1,
        weightKg: Double = 60.0,
        reps: Int = 8,
        isWarmup: Boolean = false,
    ) = SetLog(
        id = id,
        sessionId = sessionId,
        exerciseId = exerciseId,
        setOrder = setOrder,
        isWarmup = isWarmup,
        weightKg = weightKg,
        reps = reps,
        loggedAt = sessionId * 1_000L + setOrder,
    )

    @Test fun `first session of an exercise produces no PR`() {
        val current = listOf(
            set(id = 1L, exerciseId = 1L, weightKg = 100.0, reps = 5, setOrder = 1),
            set(id = 2L, exerciseId = 1L, weightKg = 110.0, reps = 5, setOrder = 2),
        )
        val result = SessionPrs.findPrSetIds(
            isDeload = false,
            currentSets = current,
            earlierWorkingSets = emptyList(),
        )
        assertTrue(result.isEmpty())
    }

    @Test fun `deload session produces no PRs even when beating earlier e1RM`() {
        val earlier = listOf(set(id = 1L, sessionId = 1L, weightKg = 60.0, reps = 8))
        val current = listOf(set(id = 2L, sessionId = 2L, weightKg = 90.0, reps = 8))
        val result = SessionPrs.findPrSetIds(
            isDeload = true,
            currentSets = current,
            earlierWorkingSets = earlier,
        )
        assertTrue(result.isEmpty())
    }

    @Test fun `at most one PR badge per exercise picking the best set and earliest on tie`() {
        val earlier = listOf(set(id = 1L, exerciseId = 1L, sessionId = 1L, weightKg = 60.0, reps = 10)) // e1RM 80
        val current = listOf(
            set(id = 10L, exerciseId = 1L, sessionId = 2L, setOrder = 1, weightKg = 65.0, reps = 10), // e1RM 86.67
            set(id = 11L, exerciseId = 1L, sessionId = 2L, setOrder = 2, weightKg = 70.0, reps = 10), // e1RM 93.33 (best)
            set(id = 12L, exerciseId = 1L, sessionId = 2L, setOrder = 3, weightKg = 70.0, reps = 10), // tie -> ignored
            set(id = 20L, exerciseId = 2L, sessionId = 2L, setOrder = 1, weightKg = 80.0, reps = 8),  // first session for ex 2
        )
        val result = SessionPrs.findPrSetIds(
            isDeload = false,
            currentSets = current,
            earlierWorkingSets = earlier,
        )
        assertEquals(setOf(11L), result)
    }

    @Test fun `ignores ties, warmups, and lighter high-rep sets`() {
        val earlier = listOf(
            set(id = 1L, exerciseId = 1L, sessionId = 1L, weightKg = 60.0, reps = 10), // e1RM 80, maxWeight 60
        )
        val current = listOf(
            set(id = 10L, exerciseId = 1L, sessionId = 2L, setOrder = 1, weightKg = 100.0, reps = 5, isWarmup = true),
            set(id = 11L, exerciseId = 1L, sessionId = 2L, setOrder = 2, weightKg = 60.0, reps = 10), // tie
            set(id = 12L, exerciseId = 1L, sessionId = 2L, setOrder = 3, weightKg = 50.0, reps = 15), // เบากว่า maxWeight เดิม
        )
        val result = SessionPrs.findPrSetIds(
            isDeload = false,
            currentSets = current,
            earlierWorkingSets = earlier,
        )
        assertTrue(result.isEmpty())
    }

    @Test fun `counts weight and reps PRs for high-rep exercises picking last hit`() {
        val earlier = listOf(
            set(id = 1L, exerciseId = 1L, sessionId = 1L, weightKg = 5.0, reps = 15),
            set(id = 2L, exerciseId = 2L, sessionId = 1L, weightKg = 20.0, reps = 15),
        )
        val current = listOf(
            set(id = 10L, exerciseId = 1L, sessionId = 2L, setOrder = 1, weightKg = 5.0, reps = 16), // hit 1
            set(id = 11L, exerciseId = 1L, sessionId = 2L, setOrder = 2, weightKg = 5.0, reps = 18), // hit 2 (สุดท้าย)
            set(id = 12L, exerciseId = 1L, sessionId = 2L, setOrder = 3, weightKg = 5.0, reps = 18), // tie
            set(id = 20L, exerciseId = 2L, sessionId = 2L, setOrder = 1, weightKg = 25.0, reps = 10), // weight PR
        )
        val result = SessionPrs.findPrSetIds(
            isDeload = false,
            currentSets = current,
            earlierWorkingSets = earlier,
        )
        assertEquals(setOf(11L, 20L), result)
    }
}
