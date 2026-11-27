package com.chayakorn.workoutlog.data

import androidx.room.Embedded
import androidx.room.Relation

/** ท่าในตาราง + ข้อมูลท่าเต็ม (ใช้แสดงหน้า Active Workout / Routines) */
data class RoutineExerciseWithExercise(
    @Embedded val routineExercise: RoutineExercise,
    @Relation(parentColumn = "exerciseId", entityColumn = "id")
    val exercise: Exercise,
) {
    /** ค่าเพิ่มน้ำหนักที่ใช้จริง: ค่าในตาราง ถ้าไม่มีใช้ค่ามาตรฐานของท่า */
    val incrementKg: Double
        get() = routineExercise.incrementKgOverride ?: exercise.defaultIncrementKg
}

/** เซ็ต + กลุ่มกล้ามเนื้อของท่า + เวลาเริ่มรอบ (ใช้นับ Effective Sets รายสัปดาห์) */
data class SetWithGroup(
    @Embedded val set: SetLog,
    val primaryGroup: MuscleGroup,
    val secondaryGroup: MuscleGroup?,
    val sessionStartedAt: Long,
)
