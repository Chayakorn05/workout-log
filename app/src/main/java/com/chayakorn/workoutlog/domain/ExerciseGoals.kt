package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.ExerciseGoal
import com.chayakorn.workoutlog.data.SetWithSessionTime
import kotlin.math.max

/** ความคืบหน้าของเป้าน้ำหนักและจำนวนครั้งสำหรับท่าฝึก 1 ท่า */
data class ExerciseGoalProgress(
    val goal: ExerciseGoal,
    val bestWeightKg: Double?,
    val bestReps: Int?,
    val remainingKg: Double,
    val fraction: Float,
    val reachedAt: Long?,
) {
    val isReached: Boolean get() = reachedAt != null
}

/** ตรรกะคำนวณความคืบหน้าเป้าน้ำหนักต่อท่า (ฟังก์ชันล้วน ทดสอบได้) */
object ExerciseGoals {
    const val MAX_WEIGHT_KG = 1000.0
    const val MAX_REPS = 100

    /**
     * คำนวณความคืบหน้าของ [goal] จาก [rows]
     * นับเฉพาะ working set (ไม่ใช่ warm-up) ของรอบที่ไม่ใช่ deload
     */
    fun progress(goal: ExerciseGoal, rows: List<SetWithSessionTime>): ExerciseGoalProgress {
        var bestWeight: Double? = null
        var bestReps: Int? = null
        var reachedAt: Long? = null

        for (row in rows) {
            val set = row.set
            if (set.isWarmup || row.sessionIsDeload) continue
            if (set.exerciseId != goal.exerciseId) continue
            if (set.reps < goal.reps) continue

            val curWeight = bestWeight
            val curReps = bestReps
            if (curWeight == null || set.weightKg > curWeight || (set.weightKg == curWeight && set.reps > (curReps ?: 0))) {
                bestWeight = set.weightKg
                bestReps = set.reps
            }

            if (set.weightKg >= goal.weightKg) {
                val curReached = reachedAt
                if (curReached == null || row.sessionStartedAt < curReached) {
                    reachedAt = row.sessionStartedAt
                }
            }
        }

        val currentBest = bestWeight ?: 0.0
        val remainingKg = max(0.0, goal.weightKg - currentBest)
        val fraction = if (goal.weightKg > 0.0) {
            (currentBest / goal.weightKg).coerceIn(0.0, 1.0).toFloat()
        } else {
            0f
        }

        return ExerciseGoalProgress(
            goal = goal,
            bestWeightKg = bestWeight,
            bestReps = bestReps,
            remainingKg = remainingKg,
            fraction = fraction,
            reachedAt = reachedAt,
        )
    }
}
