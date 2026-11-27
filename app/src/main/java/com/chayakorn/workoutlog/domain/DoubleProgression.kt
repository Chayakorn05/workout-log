package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.RoutineExerciseWithExercise
import com.chayakorn.workoutlog.data.SetLog
import kotlin.math.roundToLong

/** เป้าหมายของท่าในตาราง ที่ใช้ตัดสินว่าควรเพิ่มน้ำหนักไหม */
data class ProgressionTarget(
    val targetSets: Int,
    val minReps: Int,
    val maxReps: Int,
    val targetRir: Double,
    val incrementKg: Double,
) {
    companion object {
        fun from(item: RoutineExerciseWithExercise) = ProgressionTarget(
            targetSets = item.routineExercise.targetSets,
            minReps = item.routineExercise.minReps,
            maxReps = item.routineExercise.maxReps,
            targetRir = item.routineExercise.targetRir,
            incrementKg = item.incrementKg,
        )
    }
}

sealed interface ProgressionAdvice {
    /** ยังไม่เคยเล่นท่านี้ (หรือรอบล่าสุดมีแต่ Warm-up) */
    data object NoHistory : ProgressionAdvice

    data class IncreaseWeight(
        val currentWeightKg: Double,
        val newWeightKg: Double,
        val newTargetReps: Int,
    ) : ProgressionAdvice

    data class KeepWeight(val currentWeightKg: Double) : ProgressionAdvice
}

/**
 * ระบบแนะนำ Double Progression (requirement ข้อ 4.1)
 *
 * ผ่านเกณฑ์เพิ่มน้ำหนักเมื่อรอบล่าสุดของท่านี้:
 *  - มี Working Sets อย่างน้อยเท่าจำนวนเซ็ตเป้าหมาย
 *  - ทุก Working Set ทำได้ครั้ง >= maxReps
 *  - ทุก Working Set มี RIR <= targetRir (ต้องระบุ RIR ด้วย)
 * น้ำหนักฐาน = น้ำหนักสูงสุดของ Working Sets ในรอบนั้น
 */
object DoubleProgression {

    fun advise(lastSessionSets: List<SetLog>, target: ProgressionTarget): ProgressionAdvice {
        val working = lastSessionSets.filter { !it.isWarmup }
        if (working.isEmpty()) return ProgressionAdvice.NoHistory

        val currentWeight = working.maxOf { it.weightKg }
        val passed = working.size >= target.targetSets &&
            working.all { it.reps >= target.maxReps } &&
            working.all { it.rir != null && it.rir <= target.targetRir }

        return if (passed) {
            ProgressionAdvice.IncreaseWeight(
                currentWeightKg = currentWeight,
                newWeightKg = roundKg(currentWeight + target.incrementKg),
                newTargetReps = target.minReps,
            )
        } else {
            ProgressionAdvice.KeepWeight(currentWeight)
        }
    }

    /** ข้อความแนะนำตาม requirement  คืน null ถ้าไม่มีประวัติ */
    fun message(advice: ProgressionAdvice): String? = when (advice) {
        ProgressionAdvice.NoHistory -> null
        is ProgressionAdvice.IncreaseWeight ->
            "พร้อมเพิ่มน้ำหนักเป็น ${Format.kg(advice.newWeightKg)} kg (เป้าใหม่: ${advice.newTargetReps} ครั้ง)"
        is ProgressionAdvice.KeepWeight ->
            "คงน้ำหนักเดิม พยายามเพิ่มให้ได้อย่างน้อย +1 ครั้ง"
    }

    /** ปัดเป็นทศนิยม 2 ตำแหน่ง กันเลขเพี้ยนจาก floating point เช่น 62.50000001 */
    private fun roundKg(kg: Double): Double = (kg * 100).roundToLong() / 100.0
}
