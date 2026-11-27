package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.RoutineExercise
import com.chayakorn.workoutlog.data.RoutineExerciseWithExercise
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressionAlertsTest {

    private fun item(id: Long, position: Int, name: String, increment: Double = 2.5, override: Double? = null) =
        RoutineExerciseWithExercise(
            RoutineExercise(
                id = id, routineId = 1, exerciseId = id, position = position,
                targetSets = 2, minReps = 8, maxReps = 10, targetRir = 1.5, restSeconds = 120,
                incrementKgOverride = override,
            ),
            Exercise(
                id = id, name = name, targetMuscle = "", primaryGroup = MuscleGroup.CHEST,
                defaultIncrementKg = increment, defaultRestSeconds = 120,
            ),
        )

    private val passed = listOf(working(60.0, 10, 1.0), working(60.0, 10, 1.0))
    private val failed = listOf(working(60.0, 10, 1.0), working(60.0, 8, 1.0))

    @Test fun `only exercises that passed appear, in routine order`() {
        val items = listOf(item(1, 3, "C"), item(2, 1, "A"), item(3, 2, "B"), item(4, 4, "D"))
        val alerts = ProgressionAlerts.build(items, mapOf(1L to passed, 2L to passed, 3L to failed))
        assertEquals(listOf("A", "C"), alerts.map { it.exerciseName })
        assertEquals("พร้อมเพิ่มน้ำหนักเป็น 62.5 kg (เป้าใหม่: 8 ครั้ง)", alerts.first().message)
    }

    @Test fun `routine override of increment wins over exercise default`() {
        val alerts = ProgressionAlerts.build(listOf(item(1, 1, "A", increment = 2.5, override = 1.25)), mapOf(1L to passed))
        assertEquals(61.25, alerts.single().advice.newWeightKg, 1e-9)
    }
}
