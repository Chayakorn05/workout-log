package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog

/**
 * คำนวณว่าเซ็ตใดในรอบการซ้อมเป็น PR (e1RM ชนะทุก working set ก่อนหน้าของท่าเดียวกันในรอบปกติที่จบแล้ว)
 * กฎตรงกับ HomeStats.latestPr / PersonalRecords:
 * - รอบ deload ไม่มี PR
 * - รอบแรกสุดของท่า (ยังไม่มีสถิติ e1RM ในรอบปกติก่อนหน้า) ไม่มี PR
 * - เซ็ต warm-up และเซ็ตที่คำนวณ e1RM ไม่ได้ (เช่น > 12 ครั้ง) ไม่นับเป็น PR
 * - ได้สูงสุด 1 ป้าย PR ต่อ 1 ท่าต่อ 1 รอบ (เลือกเซ็ตที่ e1RM ดีที่สุดในรอบ; ถ้าเท่ากันเลือกเซ็ตแรก)
 */
object SessionPrs {

    private const val EPSILON = 1e-9

    fun findPrSetIds(
        isDeload: Boolean,
        currentSets: List<SetLog>,
        earlierWorkingSets: List<SetLog>,
    ): Set<Long> {
        if (isDeload || currentSets.isEmpty() || earlierWorkingSets.isEmpty()) return emptySet()

        val earlierByExercise = earlierWorkingSets
            .filter { !it.isWarmup }
            .groupBy { it.exerciseId }

        val prSetIds = HashSet<Long>()
        currentSets
            .filter { !it.isWarmup }
            .groupBy { it.exerciseId }
            .forEach { (exerciseId, exerciseSets) ->
                val prevBest = WorkoutMath.bestE1rm(earlierByExercise[exerciseId].orEmpty()) ?: return@forEach
                val bestSet = exerciseSets
                    .mapNotNull { set -> WorkoutMath.e1rm(set)?.let { e1rm -> set to e1rm } }
                    .filter { (_, e1rm) -> e1rm > prevBest + EPSILON }
                    .maxWithOrNull(
                        compareBy<Pair<SetLog, Double>> { it.second }
                            .thenByDescending { it.first.setOrder }
                            .thenByDescending { it.first.loggedAt }
                            .thenByDescending { it.first.id }
                    )
                    ?.first
                if (bestSet != null) {
                    prSetIds += bestSet.id
                }
            }
        return prSetIds
    }
}
