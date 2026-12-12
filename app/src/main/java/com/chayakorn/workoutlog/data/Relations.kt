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

/** ตารางฝึก + จำนวนท่า (หน้า Routines) */
data class RoutineSummary(
    @Embedded val routine: Routine,
    val exerciseCount: Int,
)

/** 1 รอบในหน้า History */
data class SessionListItem(
    @Embedded val session: WorkoutSession,
    val routineName: String?,
    val workingSets: Int,
    val exerciseCount: Int,
    val volumeKg: Double,
)

/** เซ็ต + ชื่อท่า (หน้ารายละเอียดประวัติ) */
data class SetWithExerciseName(
    @Embedded val set: SetLog,
    val exerciseName: String,
    val position: Int?,
)

/** เซ็ต + เวลาเริ่มรอบ (กราฟ e1RM) */
data class SetWithSessionTime(
    @Embedded val set: SetLog,
    val sessionStartedAt: Long,
    val sessionIsDeload: Boolean = false,
)

/** เซ็ต + ชื่อท่า + เวลาเริ่มรอบ (ใช้หา PR ล่าสุดข้ามทุกท่า) */
data class WorkingSetRecordRow(
    @Embedded val set: SetLog,
    val exerciseName: String,
    val sessionStartedAt: Long,
    val sessionIsDeload: Boolean = false,
)
