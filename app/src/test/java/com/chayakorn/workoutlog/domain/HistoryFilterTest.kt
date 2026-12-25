package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SessionListItem
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryFilterTest {

    private fun sessionItem(id: Long, routineId: Long?, routineName: String?) = SessionListItem(
        session = WorkoutSession(id = id, routineId = routineId, startedAt = id * 1000L, endedAt = id * 1000L + 60_000L),
        routineName = routineName,
        workingSets = 3,
        exerciseCount = 2,
        volumeKg = 1000.0,
    )

    @Test fun `routineOptions sorts by name and includes deleted option when routineId is null`() {
        val options = HistoryFilter.routineOptions(
            listOf(
                sessionItem(1, 2, "Upper"),
                sessionItem(2, null, null),
                sessionItem(3, 1, "lower"),
                sessionItem(4, 2, "Upper"),
            )
        )
        assertEquals(
            listOf(
                RoutineOption(RoutineFilter.ById(1), "lower"),
                RoutineOption(RoutineFilter.ById(2), "Upper"),
                RoutineOption(RoutineFilter.Deleted, HistoryFilter.DELETED_ROUTINE_LABEL),
            ),
            options,
        )
    }

    @Test fun `matches applies AND for routine and exercise filters`() {
        val s1 = sessionItem(1, 10, "A")
        val s2 = sessionItem(2, 20, "B")
        val s3 = sessionItem(3, null, null)

        assertTrue(HistoryFilter.matches(s1, RoutineFilter.ById(10), setOf(1L, 2L)))
        assertFalse(HistoryFilter.matches(s2, RoutineFilter.ById(10), setOf(1L, 2L)))
        assertFalse(HistoryFilter.matches(s1, RoutineFilter.ById(10), setOf(2L)))
        assertTrue(HistoryFilter.matches(s3, RoutineFilter.Deleted, null))
        assertFalse(HistoryFilter.matches(s1, RoutineFilter.Deleted, null))
    }

    @Test fun `bestSet ignores warmup and picks highest e1RM`() {
        val best = HistoryFilter.bestSet(
            listOf(
                warmup(120.0, 5),
                working(80.0, 8, order = 1),   // e1RM 101.33
                working(82.5, 8, order = 2), // e1RM 104.5
                working(60.0, 12, order = 3),  // e1RM 84.0
            )
        )
        assertEquals(82.5, best!!.weightKg, 1e-9)
        assertEquals(8, best.reps)
    }

    @Test fun `bestSet breaks e1RM tie by heavier weight`() {
        // 100 * (1 + 6/30) = 120.0, 90 * (1 + 10/30) = 120.0
        val best = HistoryFilter.bestSet(
            listOf(
                working(90.0, 10, order = 1),
                working(100.0, 6, order = 2),
            )
        )
        assertEquals(100.0, best!!.weightKg, 1e-9)
        assertEquals(6, best.reps)
    }

    @Test fun `bestSet falls back to max weight then reps when no e1RM available`() {
        val weighted = HistoryFilter.bestSet(
            listOf(
                working(40.0, 15, order = 1),
                working(40.0, 18, order = 2),
                working(45.0, 13, order = 3),
            )
        )
        assertEquals(45.0, weighted!!.weightKg, 1e-9)
        assertEquals(13, weighted.reps)

        val bodyweight = HistoryFilter.bestSet(
            listOf(
                working(0.0, 10, order = 1),
                working(0.0, 12, order = 2),
            )
        )
        assertEquals(0.0, bodyweight!!.weightKg, 1e-9)
        assertEquals(12, bodyweight.reps)
        assertNull(HistoryFilter.bestSet(listOf(warmup(40.0, 5))))
    }

    @Test fun `formatBestSet handles weighted and bodyweight sets`() {
        assertEquals("Bench Press · ดีสุด 82.5 kg × 8", HistoryFilter.formatBestSet("Bench Press", working(82.5, 8)))
        assertEquals("Pull-up · ดีสุด 12 ครั้ง", HistoryFilter.formatBestSet("Pull-up", working(0.0, 12)))
    }

    @Test fun `resolve helpers clear stale selections`() {
        assertEquals(5L, HistoryFilter.resolveExerciseId(5L, setOf(1L, 5L)))
        assertNull(HistoryFilter.resolveExerciseId(9L, setOf(1L, 5L)))
        val opts = listOf(RoutineOption(RoutineFilter.ById(1), "A"))
        assertEquals(RoutineFilter.ById(1), HistoryFilter.resolveRoutineFilter(RoutineFilter.ById(1), opts))
        assertNull(HistoryFilter.resolveRoutineFilter(RoutineFilter.Deleted, opts))
        assertEquals(RoutineFilter.Deleted, RoutineFilter.fromKey(RoutineFilter.Deleted.toKey()))
        assertEquals(RoutineFilter.ById(42L), RoutineFilter.fromKey(RoutineFilter.ById(42L).toKey()))
    }

    @Test fun `bestSetsBySession groups sets by sessionId`() {
        val sets = listOf(
            SetLog(sessionId = 1, exerciseId = 1, setOrder = 1, isWarmup = false, weightKg = 60.0, reps = 8),
            SetLog(sessionId = 1, exerciseId = 1, setOrder = 2, isWarmup = false, weightKg = 65.0, reps = 8),
            SetLog(sessionId = 2, exerciseId = 1, setOrder = 1, isWarmup = false, weightKg = 70.0, reps = 5),
        )
        val map = HistoryFilter.bestSetsBySession(sets)
        assertEquals(65.0, map[1]!!.weightKg, 1e-9)
        assertEquals(70.0, map[2]!!.weightKg, 1e-9)
    }
}
