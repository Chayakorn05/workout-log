package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.RoutineExerciseWithExercise
import com.chayakorn.workoutlog.data.SetLog

/** 1 รายการใน Smart Progression Alert บนหน้า Home */
data class ProgressionAlert(
    val exerciseId: Long,
    val exerciseName: String,
    val advice: ProgressionAdvice.IncreaseWeight,
) {
    val message: String get() = DoubleProgression.message(advice)!!
}

object ProgressionAlerts {

    /**
     * ท่าในตารางที่ผ่านเกณฑ์เพิ่มน้ำหนักในรอบถัดไป เรียงตามลำดับในตาราง
     * lastSessionSets: exerciseId -> เซ็ตของรอบล่าสุดที่จบแล้ว (ไม่มี key = ยังไม่เคยเล่น)
     */
    fun build(
        items: List<RoutineExerciseWithExercise>,
        lastSessionSets: Map<Long, List<SetLog>>,
    ): List<ProgressionAlert> = items
        .sortedBy { it.routineExercise.position }
        .mapNotNull { item ->
            val sets = lastSessionSets[item.exercise.id].orEmpty()
            val advice = DoubleProgression.advise(sets, ProgressionTarget.from(item))
            (advice as? ProgressionAdvice.IncreaseWeight)?.let { ProgressionAlert(item.exercise.id, item.exercise.name, it) }
        }
}
