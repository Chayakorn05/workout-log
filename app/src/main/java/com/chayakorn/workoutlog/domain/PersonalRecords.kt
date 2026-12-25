package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog

enum class RecordType { MAX_WEIGHT, E1RM, REPS }

data class PersonalRecord(
    val exerciseId: Long,
    val type: RecordType,
    val newValue: Double,
    val previousValue: Double,
    val atWeightKg: Double? = null,
)

/**
 * หาสถิติใหม่ (New PR) ของท่าหนึ่งในรอบนี้ เทียบกับประวัติก่อนหน้าทั้งหมด
 * ไม่นับ Warm-up และจะนับเป็น PR ก็ต่อเมื่อมีสถิติเดิมให้เทียบ
 * (ครั้งแรกที่เล่นท่านั้นไม่ถือเป็น PR ไม่งั้นรอบแรกทุกท่าจะขึ้น PR หมด)
 * สำหรับท่าหรือเซ็ตที่ไม่มี e1RM (เช่น > 12 ครั้ง) หากทำจำนวนครั้งมากขึ้นที่น้ำหนักสูงสุดเดิม จะนับเป็น [RecordType.REPS]
 */
object PersonalRecords {

    fun find(exerciseId: Long, history: List<SetLog>, current: List<SetLog>): List<PersonalRecord> {
        val records = mutableListOf<PersonalRecord>()

        val prevWeight = WorkoutMath.maxWeight(history)
        val newWeight = WorkoutMath.maxWeight(current)
        if (prevWeight != null && newWeight != null && newWeight > prevWeight) {
            records += PersonalRecord(exerciseId, RecordType.MAX_WEIGHT, newWeight, prevWeight)
        }

        val prevE1rm = WorkoutMath.bestE1rm(history)
        val newE1rm = WorkoutMath.bestE1rm(current)
        if (prevE1rm != null && newE1rm != null && newE1rm > prevE1rm + 1e-9) {
            records += PersonalRecord(exerciseId, RecordType.E1RM, newE1rm, prevE1rm)
        }

        if (prevWeight != null && newWeight != null && newWeight == prevWeight) {
            val prevRepsAtMax = history
                .filter { !it.isWarmup && it.weightKg == prevWeight }
                .maxOfOrNull { it.reps }
            val bestCurrentAtMax = current
                .filter { !it.isWarmup && it.weightKg == newWeight }
                .maxByOrNull { it.reps }
            if (
                prevRepsAtMax != null &&
                bestCurrentAtMax != null &&
                bestCurrentAtMax.reps > prevRepsAtMax &&
                (WorkoutMath.e1rm(bestCurrentAtMax) == null || prevE1rm == null)
            ) {
                records += PersonalRecord(
                    exerciseId = exerciseId,
                    type = RecordType.REPS,
                    newValue = bestCurrentAtMax.reps.toDouble(),
                    previousValue = prevRepsAtMax.toDouble(),
                    atWeightKg = newWeight,
                )
            }
        }

        return records
    }
}
