package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.WorkingSetRecordRow
import com.chayakorn.workoutlog.data.WorkoutSession
import java.time.Instant
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToLong

data class StrengthSignal(
    val stalledCount: Int,
    val eligibleCount: Int,
    val exampleExerciseNames: List<String>,
)

data class FatigueSignal(
    val previousWeekPercent: Int,
    val latestWeekPercent: Int,
)

data class DeloadAdvice(
    val shouldDeload: Boolean,
    val strengthSignal: StrengthSignal? = null,
    val fatigueSignal: FatigueSignal? = null,
) {
    fun reasons(): List<String> = buildList {
        strengthSignal?.let { s ->
            val examples = if (s.exampleExerciseNames.isNotEmpty()) {
                " (เช่น ${s.exampleExerciseNames.joinToString(", ")})"
            } else {
                ""
            }
            add("e1RM ไม่ขึ้น 2 สัปดาห์ใน ${s.stalledCount} จาก ${s.eligibleCount} ท่า$examples")
        }
        fatigueSignal?.let { f ->
            add("เซ็ตหนักกว่า RIR เป้า ${f.previousWeekPercent}% และ ${f.latestWeekPercent}% ใน 2 สัปดาห์ล่าสุด")
        }
    }
}

/**
 * ระบบตรวจจับความล้าสะสมและแนะนำสัปดาห์ Deload (ฟังก์ชันล้วน ทดสอบได้)
 */
object DeloadAdvisor {

    const val DELOAD_DAYS = 7L
    const val MIN_HISTORY_WEEKS = 6
    const val RECENT_DELOAD_GUARD_DAYS = 28L
    const val SNOOZE_DAYS = 7L
    const val DELOAD_WEIGHT_FACTOR = 0.6
    const val FALLBACK_INCREMENT_KG = 2.5
    const val MIN_STALLED_EXERCISES = 3
    const val MIN_RATED_SETS_PER_WEEK = 8
    const val FALLBACK_HARD_RIR = 0.5
    private const val EPSILON = 1e-9

    fun isDeloadActive(startEpochDay: Long?, todayEpochDay: Long): Boolean =
        startEpochDay != null && todayEpochDay in startEpochDay until (startEpochDay + DELOAD_DAYS)

    fun deloadDaysRemaining(startEpochDay: Long?, todayEpochDay: Long): Int =
        if (!isDeloadActive(startEpochDay, todayEpochDay)) 0
        else (startEpochDay!! + DELOAD_DAYS - todayEpochDay).toInt()

    /**
     * น้ำหนักแนะนำสำหรับสัปดาห์ deload:
     * ปัดลง previous × 0.6 ให้เป็นทวีคูณของ incrementKg (fallback 2.5; ไม่ต่ำกว่า incrementKg; คืน null เมื่อ previous เป็น null)
     */
    fun deloadWeight(previousWorkingKg: Double?, incrementKg: Double): Double? {
        if (previousWorkingKg == null) return null
        val step = if (incrementKg.isFinite() && incrementKg > 0.0) incrementKg else FALLBACK_INCREMENT_KG
        if (previousWorkingKg <= 0.0) return step
        val raw = previousWorkingKg * DELOAD_WEIGHT_FACTOR
        val multiples = floor((raw / step) + EPSILON).toLong().coerceAtLeast(1L)
        return ((multiples * step) * 100.0).roundToLong() / 100.0
    }

    /** จำนวนเซ็ตเป้าหมายสำหรับสัปดาห์ deload: ceil(targetSets / 2.0), อย่างน้อย 1 */
    fun deloadSets(targetSets: Int): Int = ceil(targetSets / 2.0).toInt().coerceAtLeast(1)

    fun advise(
        workingSets: List<WorkingSetRecordRow>,
        targetRirByRoutineExercise: Map<Pair<Long, Long>, Double>,
        finishedSessions: List<WorkoutSession>,
        deloadStartEpochDay: Long? = null,
        deloadSnoozeUntilEpochDay: Long? = null,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): DeloadAdvice {
        val todayEpochDay = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toEpochDay()

        // Guard (d): กำลังอยู่ในสัปดาห์ deload
        if (isDeloadActive(deloadStartEpochDay, todayEpochDay)) {
            return DeloadAdvice(shouldDeload = false)
        }
        // Guard (c): ผู้ใช้เลื่อนคำแนะนำไว้ยังไม่ถึงกำหนด
        if (deloadSnoozeUntilEpochDay != null && todayEpochDay < deloadSnoozeUntilEpochDay) {
            return DeloadAdvice(shouldDeload = false)
        }
        // Guard (b): เพิ่งเริ่มหรือมีรอบ deload ภายใน 28 วันล่าสุด
        if (deloadStartEpochDay != null &&
            deloadStartEpochDay <= todayEpochDay &&
            (todayEpochDay - deloadStartEpochDay) < RECENT_DELOAD_GUARD_DAYS
        ) {
            return DeloadAdvice(shouldDeload = false)
        }
        val finished = finishedSessions.filter { it.endedAt != null }
        val hasRecentDeloadSession = finished.any { s ->
            if (!s.isDeload) return@any false
            val day = Instant.ofEpochMilli(s.startedAt).atZone(zone).toLocalDate().toEpochDay()
            day <= todayEpochDay && (todayEpochDay - day) < RECENT_DELOAD_GUARD_DAYS
        }
        if (hasRecentDeloadSession) {
            return DeloadAdvice(shouldDeload = false)
        }

        val currentWeek = Weeks.weekOf(nowMillis, zone)
        val currentMonday = Instant.ofEpochMilli(currentWeek.startMillis).atZone(zone).toLocalDate()
        val w1Start = currentMonday.minusWeeks(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val w1End = currentWeek.startMillis
        val w2Start = currentMonday.minusWeeks(2).atStartOfDay(zone).toInstant().toEpochMilli()
        val w2End = w1Start
        val baselineStart = currentMonday.minusWeeks(6).atStartOfDay(zone).toInstant().toEpochMilli()
        val baselineEnd = w2Start

        // Guard (a): ประวัติซ้อมจริง (ไม่นับ deload และไม่นับสัปดาห์ปัจจุบันที่ยังไม่จบ) น้อยกว่า 6 สัปดาห์
        val distinctTrainingWeeks = finished
            .filter { !it.isDeload && it.startedAt < currentWeek.startMillis }
            .map { Weeks.weekOf(it.startedAt, zone).startMillis }
            .distinct()
            .size
        if (distinctTrainingWeeks < MIN_HISTORY_WEEKS) {
            return DeloadAdvice(shouldDeload = false)
        }

        val sessionById = finishedSessions.associateBy { it.id }
        val validCompletedRows = workingSets.filter { row ->
            if (row.set.isWarmup || row.sessionIsDeload) return@filter false
            val session = sessionById[row.set.sessionId]
            if (session != null && (session.isDeload || session.endedAt == null)) return@filter false
            row.sessionStartedAt < currentWeek.startMillis
        }

        val strengthSignal = evaluateStrength(
            rows = validCompletedRows,
            w1Start = w1Start,
            w1End = w1End,
            w2Start = w2Start,
            w2End = w2End,
            baselineStart = baselineStart,
            baselineEnd = baselineEnd,
        )

        val fatigueSignal = evaluateFatigue(
            rows = validCompletedRows,
            sessionById = sessionById,
            targetRirByRoutineExercise = targetRirByRoutineExercise,
            w1Start = w1Start,
            w1End = w1End,
            w2Start = w2Start,
            w2End = w2End,
        )

        return DeloadAdvice(
            shouldDeload = strengthSignal != null || fatigueSignal != null,
            strengthSignal = strengthSignal,
            fatigueSignal = fatigueSignal,
        )
    }

    private fun evaluateStrength(
        rows: List<WorkingSetRecordRow>,
        w1Start: Long,
        w1End: Long,
        w2Start: Long,
        w2End: Long,
        baselineStart: Long,
        baselineEnd: Long,
    ): StrengthSignal? {
        var eligibleCount = 0
        val stalledNames = mutableListOf<String>()

        rows.groupBy { it.set.exerciseId }.values.forEach { exRows ->
            val w1Best = exRows
                .filter { it.sessionStartedAt in w1Start until w1End }
                .mapNotNull { WorkoutMath.e1rm(it.set) }
                .maxOrNull() ?: return@forEach
            val w2Best = exRows
                .filter { it.sessionStartedAt in w2Start until w2End }
                .mapNotNull { WorkoutMath.e1rm(it.set) }
                .maxOrNull() ?: return@forEach
            val baselineBest = exRows
                .filter { it.sessionStartedAt in baselineStart until baselineEnd }
                .mapNotNull { WorkoutMath.e1rm(it.set) }
                .maxOrNull() ?: return@forEach

            eligibleCount++
            if (w1Best <= baselineBest + EPSILON && w2Best <= baselineBest + EPSILON) {
                stalledNames += exRows.first().exerciseName
            }
        }

        if (eligibleCount == 0 || stalledNames.size < MIN_STALLED_EXERCISES || stalledNames.size * 2 < eligibleCount) {
            return null
        }
        return StrengthSignal(
            stalledCount = stalledNames.size,
            eligibleCount = eligibleCount,
            exampleExerciseNames = stalledNames.take(3),
        )
    }

    private fun evaluateFatigue(
        rows: List<WorkingSetRecordRow>,
        sessionById: Map<Long, WorkoutSession>,
        targetRirByRoutineExercise: Map<Pair<Long, Long>, Double>,
        w1Start: Long,
        w1End: Long,
        w2Start: Long,
        w2End: Long,
    ): FatigueSignal? {
        fun harderPercent(start: Long, end: Long): Int? {
            val rated = rows.filter { it.sessionStartedAt in start until end && it.set.rir != null }
            if (rated.size < MIN_RATED_SETS_PER_WEEK) return null
            val harderCount = rated.count { row ->
                val rir = row.set.rir!!
                val routineId = sessionById[row.set.sessionId]?.routineId
                val targetRir = if (routineId != null) {
                    targetRirByRoutineExercise[routineId to row.set.exerciseId]
                } else {
                    null
                }
                if (targetRir != null) rir < targetRir else rir <= FALLBACK_HARD_RIR
            }
            if (harderCount * 100 < rated.size * 40) return null
            return ((harderCount * 100.0) / rated.size).roundToLong().toInt()
        }

        val prevWeekPct = harderPercent(w2Start, w2End) ?: return null
        val latestWeekPct = harderPercent(w1Start, w1End) ?: return null
        return FatigueSignal(previousWeekPercent = prevWeekPct, latestWeekPercent = latestWeekPct)
    }
}
