package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog

/** ชนิดของสถิติใหม่ (PR) ที่ทำลายได้ในเซ็ตนั้น */
enum class PrKind { E1RM, WEIGHT, REPS }

/** ผลลัพธ์เมื่อเซ็ตทำลายสถิติเดิมของท่าเดียวกัน */
data class PrHit(
    val kind: PrKind,
    val deltaE1rm: Double? = null,
    val deltaWeightKg: Double? = null,
    val deltaReps: Int? = null,
)

/**
 * ตัวติดตามสถิติส่วนตัว (PR) ของท่าฝึก 1 ท่าจาก working set ของรอบปกติเท่านั้น
 * (ผู้เรียกต้องกรองเซ็ต warm-up และรอบ deload ออกก่อนป้อน)
 *
 * กติกา:
 * - เรียก [startSession] เมื่อขึ้นรอบใหม่ เพื่อจำฐาน ณ ต้นรอบ
 * - รอบแรกสุดของท่า (ยังไม่มีฐานเดิม) ไม่ถือเป็น PR ทำหน้าที่สร้างฐานเท่านั้น
 * - ถ้าเซ็ตคำนวณ e1RM ได้ (≤ 12 ครั้ง, น้ำหนัก > 0) และมีฐาน e1RM เดิมแล้ว → เทียบด้วย e1RM
 * - นอกนั้น (เซ็ต > 12 ครั้ง หรือยังไม่เคยมี e1RM ให้เทียบ) → เทียบด้วยน้ำหนักสูงสุด หรือครั้งที่มากขึ้นที่น้ำหนักสูงสุดเดิม
 */
class PrTracker {

    var bestE1rm: Double? = null
        private set
    var maxWeight: Double? = null
        private set
    var repsAtMaxWeight: Int = 0
        private set

    private var hasBaseline: Boolean = false
    private var hasE1rmBaseline: Boolean = false

    /** บันทึกสถานะฐาน ณ ต้นรอบใหม่ */
    fun startSession() {
        hasBaseline = maxWeight != null
        hasE1rmBaseline = bestE1rm != null
    }

    /**
     * ประเมินว่าเซ็ตนี้ทำลายสถิติเดิมหรือไม่ แล้วอัปเดตสถิติสะสมเสมอ
     * @return [PrHit] ถ้าทำลายสถิติ, null ถ้าไม่ทำลายหรือยังไม่มีฐานเดิม
     */
    fun offer(set: SetLog): PrHit? {
        if (set.isWarmup) return null
        val e1rm = WorkoutMath.e1rm(set)

        val hit: PrHit? = if (!hasBaseline) {
            null
        } else if (e1rm != null && hasE1rmBaseline) {
            val prev = bestE1rm!!
            if (e1rm > prev + EPSILON) {
                PrHit(kind = PrKind.E1RM, deltaE1rm = e1rm - prev)
            } else {
                null
            }
        } else {
            val prevWeight = maxWeight!!
            when {
                set.weightKg > prevWeight -> PrHit(
                    kind = PrKind.WEIGHT,
                    deltaWeightKg = set.weightKg - prevWeight,
                )
                set.weightKg == prevWeight && set.reps > repsAtMaxWeight -> PrHit(
                    kind = PrKind.REPS,
                    deltaReps = set.reps - repsAtMaxWeight,
                )
                else -> null
            }
        }

        if (e1rm != null) {
            val curBest = bestE1rm
            if (curBest == null || e1rm > curBest) {
                bestE1rm = e1rm
            }
        }

        val curWeight = maxWeight
        if (curWeight == null || set.weightKg > curWeight) {
            maxWeight = set.weightKg
            repsAtMaxWeight = set.reps
        } else if (set.weightKg == curWeight && set.reps > repsAtMaxWeight) {
            repsAtMaxWeight = set.reps
        }

        return hit
    }

    private companion object {
        const val EPSILON = 1e-9
    }
}
