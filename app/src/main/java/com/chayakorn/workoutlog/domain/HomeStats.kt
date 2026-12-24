package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.RoutineExercise
import com.chayakorn.workoutlog.data.RoutineExerciseWithExercise
import com.chayakorn.workoutlog.data.WorkoutSession
import com.chayakorn.workoutlog.data.WorkingSetRecordRow
import kotlin.math.roundToInt

/** สถิติส่วนตัวล่าสุดข้ามทุกท่า สำหรับแสดงในการ์ด PR ล่าสุดบนหน้า Home */
data class LatestPr(
    val exerciseId: Long,
    val exerciseName: String,
    val weightKg: Double,
    val reps: Int,
    val e1rm: Double,
    val deltaE1rm: Double,
    val sessionStartedAt: Long,
)

/** การคำนวณสถิติและค่าสรุปสำหรับหน้า Home (ฟังก์ชันล้วน ทดสอบได้) */
object HomeStats {

    private const val DEFAULT_WORK_SECONDS_PER_SET = 45
    private const val MAX_RECENT_SESSIONS_FOR_DURATION = 3
    private const val EPSILON = 1e-9

    /**
     * ประมาณระยะเวลาซ้อมของตาราง (นาที):
     * - ถ้ามีรอบที่จบแล้วของตารางนี้: กรองเฉพาะรอบปกติ (ไม่นับ deload) ที่จำนวน working set
     *   อยู่ในช่วง 80%–150% ของเป้าทั้งหมด (เมื่อมีเป้า > 0) เพื่อกันรอบที่จบก่อนครบหรือทำก่อนแก้ตารางทำให้เวลาเพี้ยน
     *   แล้วเฉลี่ย (endedAt - startedAt) จากไม่เกิน 3 รอบล่าสุด
     * - ถ้าไม่เหลือรอบที่ใช้ได้: รวม targetSets × (restSeconds + 45 วินาที) แล้วปัดเป็นทวีคูณของ 5 นาที
     */
    fun estimateDurationMinutes(
        routineId: Long,
        finishedSessions: List<WorkoutSession>,
        routineExercises: List<RoutineExercise>,
        workingSetsBySession: Map<Long, Int>,
    ): Int {
        val targetTotal = routineExercises.sumOf { it.targetSets.coerceAtLeast(0) }
        val recent = finishedSessions
            .asSequence()
            .filter { session ->
                if (session.routineId != routineId || session.isDeload || session.endedAt == null || session.endedAt <= session.startedAt) {
                    return@filter false
                }
                if (targetTotal <= 0) return@filter true
                val sets = workingSetsBySession[session.id] ?: 0
                sets.toLong() * 5L >= targetTotal.toLong() * 4L &&
                    sets.toLong() * 2L <= targetTotal.toLong() * 3L
            }
            .sortedByDescending { it.startedAt }
            .take(MAX_RECENT_SESSIONS_FOR_DURATION)
            .toList()

        if (recent.isNotEmpty()) {
            val avgMillis = recent.map { (it.endedAt!! - it.startedAt).toDouble() }.average()
            return (avgMillis / 60_000.0).roundToInt().coerceAtLeast(1)
        }

        val totalSeconds = routineExercises.sumOf {
            it.targetSets.coerceAtLeast(0) * (it.restSeconds.coerceAtLeast(0) + DEFAULT_WORK_SECONDS_PER_SET)
        }
        if (totalSeconds <= 0) return 0
        val minutes = totalSeconds / 60.0
        return ((minutes / 5.0).roundToInt() * 5).coerceAtLeast(5)
    }

    /** กลุ่มกล้ามเนื้อหลักที่ไม่ซ้ำกันของตาราง เรียงตามลำดับท่าในตาราง สูงสุด [maxCount] กลุ่ม */
    fun muscleGroups(
        items: List<RoutineExerciseWithExercise>,
        maxCount: Int = 3,
    ): List<MuscleGroup> =
        items.sortedBy { it.routineExercise.position }
            .map { it.exercise.primaryGroup }
            .distinct()
            .take(maxCount)

    private data class PrCandidate(
        val pr: LatestPr,
        val loggedAt: Long,
        val setOrder: Int,
        val setId: Long,
    )

    /**
     * หา PR ล่าสุดข้ามทุกท่าจาก working sets ของรอบที่จบแล้ว:
     * เซ็ตล่าสุด (ตามเวลาเริ่มรอบ) ที่ e1RM มากกว่าทุก working set ก่อนหน้าของท่าเดียวกันอย่างแท้จริง
     * โดยไม่นับรอบแรกสุดที่เล่นท่านั้น (รอบแรกสุดเป็นเพียงฐานเปรียบเทียบ)
     */
    fun latestPr(rows: List<WorkingSetRecordRow>): LatestPr? {
        val working = rows.filter { !it.set.isWarmup && !it.sessionIsDeload }
        if (working.isEmpty()) return null

        val candidates = mutableListOf<PrCandidate>()
        working.groupBy { it.set.exerciseId }.values.forEach { exerciseRows ->
            val sorted = exerciseRows.sortedWith(
                compareBy<WorkingSetRecordRow>(
                    { it.sessionStartedAt },
                    { it.set.sessionId },
                    { it.set.setOrder },
                    { it.set.loggedAt },
                    { it.set.id },
                )
            )
            val firstSessionId = sorted.first().set.sessionId
            var bestE1rmSoFar: Double? = null

            for (row in sorted) {
                val e1rm = WorkoutMath.e1rm(row.set) ?: continue
                if (row.set.sessionId == firstSessionId) {
                    if (bestE1rmSoFar == null || e1rm > bestE1rmSoFar) {
                        bestE1rmSoFar = e1rm
                    }
                } else {
                    val prev = bestE1rmSoFar
                    if (prev == null) {
                        bestE1rmSoFar = e1rm
                    } else if (e1rm > prev + EPSILON) {
                        candidates += PrCandidate(
                            pr = LatestPr(
                                exerciseId = row.set.exerciseId,
                                exerciseName = row.exerciseName,
                                weightKg = row.set.weightKg,
                                reps = row.set.reps,
                                e1rm = e1rm,
                                deltaE1rm = e1rm - prev,
                                sessionStartedAt = row.sessionStartedAt,
                            ),
                            loggedAt = row.set.loggedAt,
                            setOrder = row.set.setOrder,
                            setId = row.set.id,
                        )
                        bestE1rmSoFar = e1rm
                    }
                }
            }
        }

        return candidates.maxWithOrNull(
            compareBy<PrCandidate>(
                { it.pr.sessionStartedAt },
                { it.loggedAt },
                { it.setOrder },
                { it.setId },
            )
        )?.pr
    }
}
