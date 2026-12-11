package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SummaryComparisonTest {

    private fun workingSet(
        exerciseId: Long,
        weightKg: Double,
        reps: Int,
        order: Int = 1,
    ) = SetLog(
        sessionId = 10L,
        exerciseId = exerciseId,
        setOrder = order,
        isWarmup = false,
        weightKg = weightKg,
        reps = reps,
        rir = 2.0,
    )

    @Test fun `volumeChangePercent calculates delta and returns null when missing or zero`() {
        assertEquals(20.0, SessionSummaries.volumeChangePercent(1200.0, 1000.0)!!, 1e-9)
        assertEquals(-10.0, SessionSummaries.volumeChangePercent(900.0, 1000.0)!!, 1e-9)
        assertEquals(0.0, SessionSummaries.volumeChangePercent(1000.0, 1000.0)!!, 1e-9)
        assertNull(SessionSummaries.volumeChangePercent(1000.0, null))
        assertNull(SessionSummaries.volumeChangePercent(1000.0, 0.0))
    }

    @Test fun `build populates exerciseCount, routineName, and volumeChangePercent`() {
        val sets = listOf(
            workingSet(exerciseId = 1L, weightKg = 60.0, reps = 10, order = 1),
            workingSet(exerciseId = 2L, weightKg = 100.0, reps = 6, order = 1),
        )
        val exercises = listOf(
            ExerciseInfo(id = 1L, name = "Bench Press", position = 1),
            ExerciseInfo(id = 2L, name = "RDL", position = 2),
        )
        val summary = SessionSummaries.build(
            startedAt = 1_000L,
            endedAt = 61_000L,
            sets = sets,
            exercises = exercises,
            history = emptyMap(),
            routineName = "Full Body",
            previousVolumeKg = 1_000.0,
        )

        assertEquals("Full Body", summary.routineName)
        assertEquals(2, summary.exerciseCount)
        assertEquals(2, summary.workingSets)
        assertEquals(1200.0, summary.totalVolumeKg, 1e-9)
        assertEquals(20.0, summary.volumeChangePercent!!, 1e-9)
    }
}
