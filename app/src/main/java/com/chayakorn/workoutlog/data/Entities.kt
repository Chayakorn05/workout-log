package com.chayakorn.workoutlog.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * โครงสร้างข้อมูลแบ่งเป็น 2 ฝั่ง (ตาม requirement ข้อ 5):
 *   แม่แบบ   : Exercise, Routine, RoutineExercise  -> แก้ไขได้ตลอด
 *   ประวัติจริง : WorkoutSession, SetLog            -> สิ่งที่เล่นไปแล้ว ไม่ถูกกระทบเมื่อแก้แม่แบบ
 */

/** ท่าฝึก 1 ท่าในคลังท่า */
@Entity(
    tableName = "exercises",
    indices = [Index(value = ["name"], unique = true)]
)
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** ข้อความแสดงผล เช่น "Hamstrings & Glutes" */
    val targetMuscle: String,
    /** กลุ่มหลัก ใช้นับ Effective Sets */
    val primaryGroup: MuscleGroup,
    val secondaryGroup: MuscleGroup? = null,
    val equipment: String = "",
    /** ค่าเพิ่มน้ำหนักมาตรฐานต่อรอบ (ช่วงล่าง 5, ช่วงบน 2.5) */
    val defaultIncrementKg: Double,
    val defaultRestSeconds: Int,
    val formNotes: String = "",
    /** ซ่อนจากคลังท่าแทนการลบจริง เพื่อไม่ให้ประวัติเก่าหาย */
    val isArchived: Boolean = false,
)

/** ตารางฝึก เช่น "Full Body (Science-Based)" */
@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    /** ตารางหลักที่แสดงบนหน้า Home (ควรมีตัวเดียวที่เป็น true) */
    val isActive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** ลำดับในรอบการสลับตารางอัตโนมัติ (เริ่มที่ 1, null = ไม่อยู่ในรอบสลับ) */
    val rotationOrder: Int? = null,
)

/** ท่า 1 ท่าในตารางฝึก พร้อมเป้าหมายของท่านั้นในตารางนี้ */
@Entity(
    tableName = "routine_exercises",
    foreignKeys = [
        ForeignKey(Routine::class, ["id"], ["routineId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Exercise::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("routineId"), Index("exerciseId")]
)
data class RoutineExercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val exerciseId: Long,
    /** ลำดับในตาราง เริ่มที่ 1 */
    val position: Int,
    val targetSets: Int,
    val minReps: Int,
    val maxReps: Int,
    /** RIR เป้าหมาย เป็นทศนิยมได้ เช่น 1.5 */
    val targetRir: Double,
    val restSeconds: Int,
    /** null = ใช้ Exercise.defaultIncrementKg */
    val incrementKgOverride: Double? = null,
)

/** รอบการซ้อม 1 ครั้ง  endedAt = null แปลว่ายังซ้อมอยู่ (กู้คืนได้ถ้าแอปถูกปิดกลางคัน) */
@Entity(
    tableName = "workout_sessions",
    foreignKeys = [
        ForeignKey(Routine::class, ["id"], ["routineId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("routineId"), Index("startedAt")]
)
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long?,
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long? = null,
    val notes: String = "",
    @ColumnInfo(defaultValue = "0") val isDeload: Boolean = false,
)

/**
 * บันทึก 1 เซ็ต
 * exerciseId ใช้ RESTRICT: ห้ามลบท่าที่มีประวัติแล้ว (ให้ archive แทน)
 */
@Entity(
    tableName = "set_logs",
    foreignKeys = [
        ForeignKey(WorkoutSession::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Exercise::class, ["id"], ["exerciseId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("sessionId"), Index("exerciseId")]
)
data class SetLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    /** ลำดับเซ็ตภายในท่านั้นของรอบนี้ (นับรวม warm-up) เริ่มที่ 1 */
    val setOrder: Int,
    val isWarmup: Boolean = false,
    val weightKg: Double,
    val reps: Int,
    /** 0, 1, 2 หรือ 3 (= "3+")  null = ไม่ได้ระบุ */
    val rir: Double? = null,
    val note: String = "",
    val loggedAt: Long = System.currentTimeMillis(),
)

/**
 * ค่าที่ผู้ใช้กรอกในหน้า Active Workout ทุกแถว (รวมแถวที่ยังไม่ได้ติ๊ก)
 * บันทึกทุกครั้งที่แก้ไข เพื่อไม่ให้ข้อมูลหายเมื่อกด back หรือแอปถูกปิดกลางคัน (requirement ข้อ 7)
 * ถูกลบเมื่อจบหรือยกเลิกรอบ (และลบตามอัตโนมัติเมื่อรอบถูกลบ)
 */
@Entity(
    tableName = "set_drafts",
    primaryKeys = ["sessionId", "exerciseId", "position"],
    foreignKeys = [
        ForeignKey(WorkoutSession::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("sessionId")]
)
data class SetDraft(
    val sessionId: Long,
    val exerciseId: Long,
    /** ลำดับแถวในตารางของท่านั้น เริ่มที่ 0 */
    val position: Int,
    val isWarmup: Boolean,
    val weightText: String,
    val repsText: String,
    val rir: Double?,
    /** id ของ SetLog ถ้าแถวนี้ติ๊กจบแล้ว */
    val loggedSetId: Long?,
)

/**
 * การสลับท่าหรือเพิ่มท่าเฉพาะรอบซ้อมนี้ (ไม่แก้ตารางหลัก routine_exercises)
 * ถูกลบเมื่อจบรอบ (และลบตามอัตโนมัติเมื่อรอบหรือท่าถูกลบ)
 */
@Entity(
    tableName = "session_exercises",
    primaryKeys = ["sessionId", "exerciseId"],
    foreignKeys = [
        ForeignKey(WorkoutSession::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Exercise::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class SessionExercise(
    val sessionId: Long,
    val exerciseId: Long,
    /** id ของท่าเดิมที่ถูกสลับออก (null = ท่าที่เพิ่มเข้ามาใหม่ในรอบนี้) */
    val replacesExerciseId: Long? = null,
    val targetSets: Int,
    val minReps: Int,
    val maxReps: Int,
    val targetRir: Double,
    val restSeconds: Int,
    val addedAt: Long,
)

/**
 * บันทึกน้ำหนักตัวรายวัน (1 วันมีได้ 1 ค่า ตามดัชนี unique บน epochDay)
 */
@Entity(
    tableName = "body_weight_logs",
    indices = [Index(value = ["epochDay"], unique = true)],
)
data class BodyWeightLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** วันที่ตาม LocalDate.toEpochDay() ของเขตเวลาเครื่อง */
    val epochDay: Long,
    val weightKg: Double,
    val loggedAt: Long = System.currentTimeMillis(),
)

/** บันทึกกิจกรรมคาร์ดิโอ 1 ครั้ง */
@Entity(
    tableName = "cardio_logs",
    indices = [Index("startedAt")],
)
data class CardioLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: CardioType,
    val startedAt: Long,
    val durationSeconds: Int,
    val intensity: CardioIntensity,
    val distanceKm: Double? = null,
    val avgHeartRate: Int? = null,
    val machineKcal: Int? = null,
    val note: String = "",
    val loggedAt: Long = System.currentTimeMillis(),
)

/** เป้าน้ำหนักและจำนวนครั้งต่อท่า (1 ท่ามีได้ 1 เป้า) */
@Entity(
    tableName = "exercise_goals",
    foreignKeys = [
        ForeignKey(Exercise::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class ExerciseGoal(
    @PrimaryKey val exerciseId: Long,
    val weightKg: Double,
    val reps: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

/** บันทึกสัดส่วนร่างกาย (1 ประเภทต่อ 1 วัน ตามดัชนี unique บน (type, epochDay)) */
@Entity(
    tableName = "body_measurements",
    indices = [Index(value = ["type", "epochDay"], unique = true)],
)
data class BodyMeasurement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: MeasurementType,
    /** วันที่ตาม LocalDate.toEpochDay() ของเขตเวลาเครื่อง */
    val epochDay: Long,
    val valueCm: Double,
    val loggedAt: Long = System.currentTimeMillis(),
)
