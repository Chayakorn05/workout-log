package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog

/**
 * สูตรคำนวณสถิติ (requirement ข้อ 4.2)
 * ทุกฟังก์ชันไม่นับเซ็ต Warm-up
 */
object WorkoutMath {

    /** e1RM คำนวณเฉพาะเซ็ตที่ทำได้ไม่เกินจำนวนครั้งนี้ (เกินนี้สูตร Epley คลาดเคลื่อนมาก) */
    const val E1RM_MAX_REPS = 12

    /** Effective Set = Working Set ที่ RIR <= ค่านี้ */
    const val EFFECTIVE_MAX_RIR = 3.0

    /** Epley: น้ำหนัก × (1 + ครั้ง / 30)  คืน null ถ้าคำนวณไม่ได้ (ครั้ง > 12, ครั้ง < 1, หรือไม่มีน้ำหนัก) */
    fun e1rm(weightKg: Double, reps: Int): Double? =
        if (reps in 1..E1RM_MAX_REPS && weightKg > 0) weightKg * (1 + reps / 30.0) else null

    fun e1rm(set: SetLog): Double? = if (set.isWarmup) null else e1rm(set.weightKg, set.reps)

    fun bestE1rm(sets: List<SetLog>): Double? = sets.mapNotNull { e1rm(it) }.maxOrNull()

    fun maxWeight(sets: List<SetLog>): Double? = sets.workingOnly().maxOfOrNull { it.weightKg }

    /** Total Volume = ผลรวม (น้ำหนัก × ครั้ง) ของ Working Sets */
    fun totalVolume(sets: List<SetLog>): Double = sets.workingOnly().sumOf { it.weightKg * it.reps }

    fun workingSetCount(sets: List<SetLog>): Int = sets.count { !it.isWarmup }

    /** RIR ที่ไม่ได้ระบุ (null) ไม่นับเป็น Effective */
    fun isEffective(set: SetLog): Boolean =
        !set.isWarmup && set.rir != null && set.rir <= EFFECTIVE_MAX_RIR

    fun effectiveSetCount(sets: List<SetLog>): Int = sets.count { isEffective(it) }

    /** จำนวน Working Set ที่ยังไม่ได้ระบุ RIR */
    fun missingRirCount(sets: List<SetLog>): Int = sets.count { !it.isWarmup && it.rir == null }

    private fun List<SetLog>.workingOnly() = filter { !it.isWarmup }
}
