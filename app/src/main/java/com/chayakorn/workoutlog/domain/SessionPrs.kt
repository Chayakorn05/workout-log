package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog

/**
 * คำนวณว่าเซ็ตใดในรอบการซ้อมเป็น PR โดยใช้กติกาจาก [PrTracker] ตรงกับ [HomeStats.latestPr] และ [AnalyticsSummary]:
 * - รอบ deload ไม่มี PR
 * - รอบแรกสุดของท่า (ยังไม่มี working set ในรอบปกติก่อนหน้า) ไม่มี PR
 * - เซ็ต warm-up ไม่นับเป็น PR
 * - ได้สูงสุด 1 ป้าย PR ต่อ 1 ท่าต่อ 1 รอบ (เลือกเซ็ตที่ทำลายสถิติครั้งสุดท้ายในรอบ เรียงตาม setOrder, loggedAt, id)
 */
object SessionPrs {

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
                val earlier = earlierByExercise[exerciseId].orEmpty()
                if (earlier.isEmpty()) return@forEach

                val tracker = PrTracker()
                earlier.forEach { tracker.offer(it) }
                tracker.startSession()

                var prSetId: Long? = null
                exerciseSets
                    .sortedWith(compareBy<SetLog>({ it.setOrder }, { it.loggedAt }, { it.id }))
                    .forEach { set ->
                        if (tracker.offer(set) != null) {
                            prSetId = set.id
                        }
                    }
                if (prSetId != null) {
                    prSetIds += prSetId!!
                }
            }
        return prSetIds
    }
}
