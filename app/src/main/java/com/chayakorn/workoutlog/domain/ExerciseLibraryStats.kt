package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.WorkingSetRecordRow

/** สถิติย่อของท่าฝึก 1 ท่าสำหรับแสดงในหน้าคลังท่า */
data class ExerciseLibraryStat(
    val lastWeightKg: Double?,
    val lastReps: Int?,
    val bestE1rm: Double?,
)

/** คำนวณสถิติล่าสุดและ e1RM สูงสุดตลอดกาลของแต่ละท่าจาก working sets ในรอบที่จบแล้ว */
object ExerciseLibraryStats {

    fun compute(rows: List<WorkingSetRecordRow>): Map<Long, ExerciseLibraryStat> {
        val working = rows.filter { !it.set.isWarmup }
        if (working.isEmpty()) return emptyMap()

        return working.groupBy { it.set.exerciseId }.mapValues { (_, exerciseRows) ->
            val lastRow = exerciseRows.maxWithOrNull(
                compareBy<WorkingSetRecordRow>(
                    { it.sessionStartedAt },
                    { it.set.sessionId },
                    { it.set.setOrder },
                    { it.set.loggedAt },
                    { it.set.id },
                )
            )
            val bestE1rm = exerciseRows
                .asSequence()
                .filter { !it.sessionIsDeload }
                .mapNotNull { WorkoutMath.e1rm(it.set) }
                .maxOrNull()

            ExerciseLibraryStat(
                lastWeightKg = lastRow?.set?.weightKg,
                lastReps = lastRow?.set?.reps,
                bestE1rm = bestE1rm,
            )
        }
    }
}
