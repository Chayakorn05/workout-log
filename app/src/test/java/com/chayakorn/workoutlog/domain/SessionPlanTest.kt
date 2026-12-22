package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SessionExercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionPlanTest {

    private fun change(
        exerciseId: Long,
        replaces: Long? = null,
        addedAt: Long = 1_000L,
        targetSets: Int = 3,
    ) = SessionExercise(
        sessionId = 1L,
        exerciseId = exerciseId,
        replacesExerciseId = replaces,
        targetSets = targetSets,
        minReps = 8,
        maxReps = 12,
        targetRir = 2.0,
        restSeconds = 90,
        addedAt = addedAt,
    )

    @Test fun `normal routine preserves order and numbers positions 1 to n`() {
        val plan = SessionPlan.build(
            routineExerciseIds = listOf(10L, 20L, 30L),
            changes = emptyList(),
            exerciseIdsWithData = setOf(10L),
        )

        assertEquals(listOf(10L, 20L, 30L), plan.map { it.exerciseId })
        assertEquals(listOf(1, 2, 3), plan.map { it.position })
        assertTrue(plan.all { it.source == PlannedExerciseSource.ROUTINE && !it.isSuperseded && !it.isAdded })
    }

    @Test fun `swap without logged sets or drafts hides old exercise and places replacement in same slot`() {
        val plan = SessionPlan.build(
            routineExerciseIds = listOf(10L, 20L, 30L),
            changes = listOf(change(exerciseId = 40L, replaces = 20L)),
            exerciseIdsWithData = setOf(10L),
        )

        assertEquals(listOf(10L, 40L, 30L), plan.map { it.exerciseId })
        assertEquals(listOf(1, 2, 3), plan.map { it.position })
        val swapped = plan[1]
        assertEquals(PlannedExerciseSource.CHANGE, swapped.source)
        assertFalse(swapped.isSuperseded)
        assertFalse(swapped.isAdded)
    }

    @Test fun `swap with sets or drafts keeps superseded exercise before replacement`() {
        val plan = SessionPlan.build(
            routineExerciseIds = listOf(10L, 20L, 30L),
            changes = listOf(change(exerciseId = 40L, replaces = 20L)),
            exerciseIdsWithData = setOf(20L),
        )

        assertEquals(listOf(10L, 20L, 40L, 30L), plan.map { it.exerciseId })
        assertEquals(listOf(1, 2, 3, 4), plan.map { it.position })
        assertTrue(plan[1].isSuperseded)
        assertEquals(PlannedExerciseSource.ROUTINE, plan[1].source)
        assertFalse(plan[2].isSuperseded)
        assertEquals(PlannedExerciseSource.CHANGE, plan[2].source)
    }

    @Test fun `chain A to B to C keeps ordering with and without intermediate data`() {
        // ทั้ง A และ B มีเซ็ต/draft -> แสดง A(superseded), B(superseded), C แล้วต่อด้วย D
        val fullChain = SessionPlan.build(
            routineExerciseIds = listOf(1L, 9L),
            changes = listOf(
                change(exerciseId = 2L, replaces = 1L, addedAt = 100L),
                change(exerciseId = 3L, replaces = 2L, addedAt = 200L),
            ),
            exerciseIdsWithData = setOf(1L, 2L),
        )
        assertEquals(listOf(1L, 2L, 3L, 9L), fullChain.map { it.exerciseId })
        assertEquals(listOf(1, 2, 3, 4), fullChain.map { it.position })
        assertEquals(listOf(true, true, false, false), fullChain.map { it.isSuperseded })

        // B ไม่มีข้อมูล (ถูกข้าม) แต่ C ยังต้องอยู่ในตำแหน่งต่อจาก A ไม่หลุดไปท้ายสุด
        val skippedMiddle = SessionPlan.build(
            routineExerciseIds = listOf(1L, 9L),
            changes = listOf(
                change(exerciseId = 2L, replaces = 1L, addedAt = 100L),
                change(exerciseId = 3L, replaces = 2L, addedAt = 200L),
            ),
            exerciseIdsWithData = setOf(1L),
        )
        assertEquals(listOf(1L, 3L, 9L), skippedMiddle.map { it.exerciseId })
        assertEquals(listOf(1, 2, 3), skippedMiddle.map { it.position })
        assertTrue(skippedMiddle[0].isSuperseded)
        assertFalse(skippedMiddle[1].isSuperseded)
    }

    @Test fun `added exercises appear after routine ordered by addedAt followed by orphans`() {
        val plan = SessionPlan.build(
            routineExerciseIds = listOf(1L, 2L),
            changes = listOf(
                change(exerciseId = 20L, replaces = null, addedAt = 300L),
                change(exerciseId = 10L, replaces = null, addedAt = 100L),
                change(exerciseId = 15L, replaces = 10L, addedAt = 200L),
            ),
            exerciseIdsWithData = setOf(10L, 99L),
        )

        // 1, 2 -> ท่าเพิ่ม 10 (superseded) ตามด้วยตัวแทน 15 -> ท่าเพิ่ม 20 -> orphan 99
        assertEquals(listOf(1L, 2L, 10L, 15L, 20L, 99L), plan.map { it.exerciseId })
        assertEquals(listOf(1, 2, 3, 4, 5, 6), plan.map { it.position })
        assertTrue(plan[2].isAdded)
        assertTrue(plan[2].isSuperseded)
        assertFalse(plan[3].isAdded)
        assertTrue(plan[4].isAdded)
        assertEquals(PlannedExerciseSource.ORPHAN, plan[5].source)
        assertNull(plan[5].change)
    }

    @Test fun `change pointing to missing exercise falls back to end like added and is not lost`() {
        val plan = SessionPlan.build(
            routineExerciseIds = listOf(1L),
            changes = listOf(
                change(exerciseId = 50L, replaces = null, addedAt = 200L),
                change(exerciseId = 40L, replaces = 999L, addedAt = 100L),
            ),
            exerciseIdsWithData = emptySet(),
        )

        assertEquals(listOf(1L, 40L, 50L), plan.map { it.exerciseId })
        assertEquals(listOf(1, 2, 3), plan.map { it.position })
        assertFalse(plan[1].isAdded)
        assertTrue(plan[2].isAdded)
    }

    @Test fun `cycles and duplicate references terminate and emit each exerciseId at most once`() {
        // โซ่วนที่เชื่อมจากตาราง: 1 -> 2 -> 1
        val routineCycle = SessionPlan.build(
            routineExerciseIds = listOf(1L),
            changes = listOf(
                change(exerciseId = 2L, replaces = 1L, addedAt = 100L),
                change(exerciseId = 1L, replaces = 2L, addedAt = 200L),
            ),
            exerciseIdsWithData = setOf(1L, 2L),
        )
        assertEquals(listOf(1L, 2L), routineCycle.map { it.exerciseId })
        assertEquals(routineCycle.size, routineCycle.map { it.exerciseId }.distinct().size)

        // โซ่วนลอย (2 <-> 3) + self-loop (4 -> 4)
        val disconnectedCycle = SessionPlan.build(
            routineExerciseIds = listOf(1L),
            changes = listOf(
                change(exerciseId = 2L, replaces = 3L, addedAt = 100L),
                change(exerciseId = 3L, replaces = 2L, addedAt = 200L),
                change(exerciseId = 4L, replaces = 4L, addedAt = 300L),
            ),
            exerciseIdsWithData = setOf(2L, 3L, 4L),
        )
        assertEquals(listOf(1L, 2L, 3L, 4L), disconnectedCycle.map { it.exerciseId })
        assertEquals(listOf(1, 2, 3, 4), disconnectedCycle.map { it.position })
    }
}
