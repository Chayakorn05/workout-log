package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.SetWithSessionTime

/** สถิติสูงสุด 1 รายการ พร้อมเซ็ตและเวลาของรอบที่ทำได้ */
data class RecordEntry(
    val value: Double,
    val set: SetLog,
    val sessionStartedAt: Long,
)

/** สถิติส่วนตัวของท่าที่เลือก */
data class ExerciseRecords(
    val maxWeight: RecordEntry? = null,
    val bestE1rm: RecordEntry? = null,
    val mostReps: RecordEntry? = null,
    /** set = เซ็ตแรกของรอบนั้น, value = volume รวมของท่านี้ในรอบนั้น */
    val bestSessionVolume: RecordEntry? = null,
) {
    companion object {
        /**
         * คำนวณสถิติส่วนตัวจากรายการเซ็ตของท่า (ไม่นับ warm-up และรอบ deload)
         * กรณีค่าหลักเท่ากัน: maxWeight เลือกจำนวนครั้งมากกว่า, mostReps เลือกน้ำหนักมากกว่า,
         * ถ้ายังเท่ากันอีก (รวมถึง bestE1rm และ bestSessionVolume) เลือกอันที่เกิดก่อน
         */
        fun from(rows: List<SetWithSessionTime>): ExerciseRecords {
            val working = rows
                .filter { !it.set.isWarmup && !it.sessionIsDeload }
                .sortedWith(compareBy({ it.sessionStartedAt }, { it.set.setOrder }, { it.set.loggedAt }))
            if (working.isEmpty()) return ExerciseRecords()

            var maxWeight: RecordEntry? = null
            var bestE1rm: RecordEntry? = null
            var mostReps: RecordEntry? = null

            for (row in working) {
                val set = row.set
                if (
                    maxWeight == null ||
                    set.weightKg > maxWeight.value ||
                    (set.weightKg == maxWeight.value && set.reps > maxWeight.set.reps)
                ) {
                    maxWeight = RecordEntry(set.weightKg, set, row.sessionStartedAt)
                }
                WorkoutMath.e1rm(set)?.let { e1rm ->
                    if (bestE1rm == null || e1rm > bestE1rm.value) {
                        bestE1rm = RecordEntry(e1rm, set, row.sessionStartedAt)
                    }
                }
                val reps = set.reps.toDouble()
                if (
                    mostReps == null ||
                    set.reps > mostReps.set.reps ||
                    (set.reps == mostReps.set.reps && set.weightKg > mostReps.set.weightKg)
                ) {
                    mostReps = RecordEntry(reps, set, row.sessionStartedAt)
                }
            }

            var bestSessionVolume: RecordEntry? = null
            working.groupBy { it.set.sessionId to it.sessionStartedAt }.values.forEach { sessionRows ->
                val vol = WorkoutMath.totalVolume(sessionRows.map { it.set })
                val first = sessionRows.first()
                if (bestSessionVolume == null || vol > bestSessionVolume.value) {
                    bestSessionVolume = RecordEntry(vol, first.set, first.sessionStartedAt)
                }
            }

            return ExerciseRecords(
                maxWeight = maxWeight,
                bestE1rm = bestE1rm,
                mostReps = mostReps,
                bestSessionVolume = bestSessionVolume,
            )
        }
    }
}
