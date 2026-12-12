package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog

/** ข้อมูลท่าที่ใช้สรุปผล  position/target = null ถ้าท่านั้นไม่อยู่ในตาราง */
data class ExerciseInfo(
    val id: Long,
    val name: String,
    val position: Int? = null,
    val target: ProgressionTarget? = null,
)

data class NamedRecord(val exerciseName: String, val record: PersonalRecord)

data class Recommendation(val exerciseName: String, val advice: ProgressionAdvice) {
    val message: String? get() = DoubleProgression.message(advice)
    val isIncrease: Boolean get() = advice is ProgressionAdvice.IncreaseWeight
}

/** ผลสรุปหลังจบคาบ (requirement ข้อ 3.3) */
data class SessionSummary(
    val durationMillis: Long,
    val totalVolumeKg: Double,
    val workingSets: Int,
    val records: List<NamedRecord>,
    val recommendations: List<Recommendation>,
    val exerciseCount: Int = 0,
    val routineName: String = "",
    val previousVolumeKg: Double? = null,
    val isDeload: Boolean = false,
) {
    val volumeChangePercent: Double?
        get() = SessionSummaries.volumeChangePercent(totalVolumeKg, previousVolumeKg)
}

object SessionSummaries {

    /**
     * เปอร์เซ็นต์ความต่างของ Volume เทียบกับรอบก่อนหน้าของตารางเดียวกัน
     * คืน null เมื่อไม่มีรอบก่อนหน้า หรือรอบก่อนหน้ามี Volume <= 0
     */
    fun volumeChangePercent(currentVolumeKg: Double, previousVolumeKg: Double?): Double? {
        if (previousVolumeKg == null || previousVolumeKg <= 0.0) return null
        return ((currentVolumeKg - previousVolumeKg) / previousVolumeKg) * 100.0
    }

    /**
     * @param sets เซ็ตทั้งหมดของรอบนี้
     * @param history exerciseId -> Working sets ของรอบก่อนๆ (ไม่รวมรอบนี้) สำหรับหา PR
     */
    fun build(
        startedAt: Long,
        endedAt: Long,
        sets: List<SetLog>,
        exercises: List<ExerciseInfo>,
        history: Map<Long, List<SetLog>>,
        routineName: String = "",
        previousVolumeKg: Double? = null,
        isDeload: Boolean = false,
    ): SessionSummary {
        val setsByExercise = sets.groupBy { it.exerciseId }
        val ordered = exercises
            .filter { setsByExercise.containsKey(it.id) }
            .sortedWith(compareBy<ExerciseInfo> { it.position ?: Int.MAX_VALUE }.thenBy { it.name })

        val records = if (isDeload) {
            emptyList()
        } else {
            ordered.flatMap { ex ->
                PersonalRecords.find(ex.id, history[ex.id].orEmpty(), setsByExercise[ex.id].orEmpty())
                    .map { NamedRecord(ex.name, it) }
            }
        }

        val recommendations = if (isDeload) {
            emptyList()
        } else {
            ordered.mapNotNull { ex ->
                val target = ex.target ?: return@mapNotNull null
                val advice = DoubleProgression.advise(setsByExercise[ex.id].orEmpty(), target)
                if (advice == ProgressionAdvice.NoHistory) null else Recommendation(ex.name, advice)
            }.sortedByDescending { it.isIncrease } // ท่าที่ควรเพิ่มน้ำหนักขึ้นก่อน
        }

        return SessionSummary(
            durationMillis = (endedAt - startedAt).coerceAtLeast(0),
            totalVolumeKg = WorkoutMath.totalVolume(sets),
            workingSets = WorkoutMath.workingSetCount(sets),
            records = records,
            recommendations = recommendations,
            exerciseCount = ordered.size,
            routineName = routineName,
            previousVolumeKg = previousVolumeKg,
            isDeload = isDeload,
        )
    }
}
