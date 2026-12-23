package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.SetWithSessionTime

/** ข้อมูลสรุป 1 รอบที่จบแล้วของท่าหนึ่ง (รวมรอบ deload) */
data class RecentSession(
    val sessionId: Long,
    val startedAt: Long,
    val isDeload: Boolean,
    val sets: List<SetLog>,
    val volumeKg: Double,
)

/** สถิติ PR และรอบล่าสุดของท่าหนึ่ง (ไม่นับ warm-up; PR ไม่นับ deload) */
data class ExerciseHistory(
    val records: ExerciseRecords = ExerciseRecords(),
    val recent: List<RecentSession> = emptyList(),
) {
    companion object {
        fun from(rows: List<SetWithSessionTime>, limit: Int = 5): ExerciseHistory {
            val working = rows.filter { !it.set.isWarmup }
            if (working.isEmpty()) return ExerciseHistory()

            val records = ExerciseRecords.from(working)
            val recent = if (limit <= 0) {
                emptyList()
            } else {
                working
                    .groupBy { it.set.sessionId }
                    .map { (sessionId, sessionRows) ->
                        val sortedSets = sessionRows
                            .sortedWith(compareBy<SetWithSessionTime>({ it.set.setOrder }, { it.set.loggedAt }, { it.set.id }))
                            .map { it.set }
                        val first = sessionRows.first()
                        RecentSession(
                            sessionId = sessionId,
                            startedAt = first.sessionStartedAt,
                            isDeload = first.sessionIsDeload,
                            sets = sortedSets,
                            volumeKg = WorkoutMath.totalVolume(sortedSets),
                        )
                    }
                    .sortedWith(compareByDescending<RecentSession> { it.startedAt }.thenByDescending { it.sessionId })
                    .take(limit)
            }

            return ExerciseHistory(records = records, recent = recent)
        }
    }
}
