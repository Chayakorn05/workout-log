package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.SetWithSessionTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseHistoryTest {

    private fun row(
        sessionId: Long,
        startedAt: Long,
        weightKg: Double,
        reps: Int,
        setOrder: Int = 1,
        rir: Double? = 2.0,
        isWarmup: Boolean = false,
        isDeload: Boolean = false,
    ) = SetWithSessionTime(
        set = SetLog(
            id = sessionId * 100 + setOrder,
            sessionId = sessionId,
            exerciseId = 1L,
            setOrder = setOrder,
            isWarmup = isWarmup,
            weightKg = weightKg,
            reps = reps,
            rir = rir,
            loggedAt = startedAt + setOrder * 1_000L,
        ),
        sessionStartedAt = startedAt,
        sessionIsDeload = isDeload,
    )

    @Test fun `empty rows return empty records and recent`() {
        val history = ExerciseHistory.from(emptyList())
        assertTrue(history.recent.isEmpty())
        assertNull(history.records.maxWeight)
        assertNull(history.records.bestE1rm)
        assertNull(history.records.mostReps)
        assertNull(history.records.bestSessionVolume)
    }

    @Test fun `recent sessions sorted newest first and limited to 5 with sets ordered by setOrder`() {
        val rows = buildList {
            for (s in 1L..7L) {
                add(row(sessionId = s, startedAt = s * 10_000L, weightKg = 50.0 + s, reps = 8, setOrder = 2))
                add(row(sessionId = s, startedAt = s * 10_000L, weightKg = 45.0 + s, reps = 10, setOrder = 1))
            }
        }

        val history = ExerciseHistory.from(rows)
        assertEquals(listOf(7L, 6L, 5L, 4L, 3L), history.recent.map { it.sessionId })
        assertEquals(listOf(1, 2), history.recent.first().sets.map { it.setOrder })
        assertEquals(52.0 * 10 + 57.0 * 8, history.recent.first().volumeKg, 1e-9)
    }

    @Test fun `two sessions with same startedAt are not merged`() {
        val rows = listOf(
            row(sessionId = 10L, startedAt = 50_000L, weightKg = 60.0, reps = 8, setOrder = 1),
            row(sessionId = 20L, startedAt = 50_000L, weightKg = 65.0, reps = 6, setOrder = 1),
        )

        val history = ExerciseHistory.from(rows)
        assertEquals(2, history.recent.size)
        assertEquals(setOf(10L, 20L), history.recent.map { it.sessionId }.toSet())
    }

    @Test fun `deload session appears in recent but is excluded from records`() {
        val rows = listOf(
            row(sessionId = 1L, startedAt = 10_000L, weightKg = 60.0, reps = 8, isDeload = false),
            row(sessionId = 2L, startedAt = 20_000L, weightKg = 90.0, reps = 10, isDeload = true),
        )

        val history = ExerciseHistory.from(rows)
        assertEquals(listOf(2L, 1L), history.recent.map { it.sessionId })
        assertTrue(history.recent[0].isDeload)
        assertFalse(history.recent[1].isDeload)
        assertEquals(60.0, history.records.maxWeight?.value ?: 0.0, 1e-9)
    }

    @Test fun `warmup sets are excluded from recent, volume, and records`() {
        val rows = listOf(
            row(sessionId = 1L, startedAt = 10_000L, weightKg = 100.0, reps = 20, setOrder = 1, isWarmup = true),
            row(sessionId = 2L, startedAt = 20_000L, weightKg = 20.0, reps = 10, setOrder = 1, isWarmup = true),
            row(sessionId = 2L, startedAt = 20_000L, weightKg = 60.0, reps = 8, setOrder = 2, isWarmup = false),
        )

        val history = ExerciseHistory.from(rows)
        assertEquals(1, history.recent.size)
        assertEquals(2L, history.recent.single().sessionId)
        assertEquals(listOf(60.0), history.recent.single().sets.map { it.weightKg })
        assertEquals(480.0, history.recent.single().volumeKg, 1e-9)
        assertEquals(60.0, history.records.maxWeight?.value ?: 0.0, 1e-9)
    }

    @Test fun `high limit returns all sessions beyond default 5 sorted newest first`() {
        val rows = (1L..18L).map { s ->
            row(sessionId = s, startedAt = s * 10_000L, weightKg = 50.0 + s, reps = 8)
        }

        val history = ExerciseHistory.from(rows, limit = Int.MAX_VALUE)
        assertEquals(18, history.recent.size)
        assertEquals((18L downTo 1L).toList(), history.recent.map { it.sessionId })
    }
}
