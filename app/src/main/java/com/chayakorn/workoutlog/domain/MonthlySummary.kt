package com.chayakorn.workoutlog.domain

import kotlin.math.roundToLong
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.ExerciseGoal
import com.chayakorn.workoutlog.data.WorkingSetRecordRow
import com.chayakorn.workoutlog.data.WorkoutSession
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

/** ท่าที่ e1RM สูงสุดในเดือนนี้ดีขึ้นกว่าดีที่สุดก่อนต้นเดือน */
data class ExerciseImprovement(
    val exerciseId: Long,
    val exerciseName: String,
    val previousE1rm: Double,
    val newE1rm: Double,
)

/** เป้าน้ำหนักที่ถึงเป้าเป็นครั้งแรกในเดือนนั้น */
data class MonthlyGoalReached(
    val exerciseId: Long,
    val exerciseName: String,
    val weightKg: Double,
    val reps: Int,
)

/** ตัวเลขรวมของ 1 เดือน (หรือช่วงวันที่เทียบเท่า) */
data class MonthTotals(
    val sessions: Int,
    val volumeKg: Double,
    val prCount: Int,
    val cardioMinutes: Int,
)

/** สรุปผลการซ้อมรายเดือน พร้อมการเทียบกับเดือนก่อนหน้า */
data class MonthlySummary(
    val month: YearMonth,
    val isCurrentMonth: Boolean,
    val current: MonthTotals,
    val previous: MonthTotals?,
    val previousMonth: YearMonth,
    val comparedThroughDay: Int?,
    val volumeChangePercent: Int?,
    val improvements: List<ExerciseImprovement>,
    val goalsReached: List<MonthlyGoalReached>,
) {
    val isEmpty: Boolean
        get() = current.sessions == 0 &&
            current.volumeKg == 0.0 &&
            current.prCount == 0 &&
            current.cardioMinutes == 0 &&
            improvements.isEmpty() &&
            goalsReached.isEmpty()
}

/** ตรรกะสรุปรายเดือน (ฟังก์ชันล้วน รองรับข้อมูลหลักหมื่นเซ็ตได้เร็ว) */
object MonthlySummaries {

    private const val MAX_IMPROVEMENTS = 3

    fun build(
        month: YearMonth,
        workingSets: List<WorkingSetRecordRow>,
        finishedSessions: List<WorkoutSession>,
        cardioLogs: List<CardioLog>,
        goals: List<ExerciseGoal>,
        exerciseNames: Map<Long, String>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): MonthlySummary {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val currentMonth = YearMonth.from(today)
        val isCurrentMonth = month == currentMonth
        val previousMonth = month.minusMonths(1)

        val monthStart = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val monthEnd = if (isCurrentMonth) {
            today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        } else {
            month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        }

        val comparedThroughDay: Int? = if (isCurrentMonth) {
            minOf(today.dayOfMonth, previousMonth.lengthOfMonth())
        } else {
            null
        }
        val prevStart = previousMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val prevEnd = if (comparedThroughDay != null) {
            previousMonth.atDay(comparedThroughDay).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        } else {
            monthStart
        }

        val working = workingSets.filter { !it.set.isWarmup }
        val nonDeloadWorking = working.filter { !it.sessionIsDeload }
        val finishedOnly = finishedSessions.filter { it.endedAt != null }

        val currentSessions = finishedOnly.count { it.startedAt >= monthStart && it.startedAt < monthEnd }
        var currentVolume = 0.0
        var prevVolume = 0.0
        for (row in working) {
            val t = row.sessionStartedAt
            if (t >= monthStart && t < monthEnd) {
                currentVolume += row.set.weightKg * row.set.reps
            } else if (t >= prevStart && t < prevEnd) {
                prevVolume += row.set.weightKg * row.set.reps
            }
        }
        val currentPrCount = AnalyticsSummary.countPrEvents(nonDeloadWorking, monthStart, monthEnd)
        val currentCardioMinutes = CardioStats.totalMinutes(
            cardioLogs.filter { it.startedAt >= monthStart && it.startedAt < monthEnd }
        )
        val currentTotals = MonthTotals(
            sessions = currentSessions,
            volumeKg = currentVolume,
            prCount = currentPrCount,
            cardioMinutes = currentCardioMinutes,
        )

        val hasHistoryBeforePrevEnd = finishedOnly.any { it.startedAt < prevEnd } ||
            cardioLogs.any { it.startedAt < prevEnd }

        val previousTotals = if (!hasHistoryBeforePrevEnd) {
            null
        } else {
            val prevSessions = finishedOnly.count { it.startedAt >= prevStart && it.startedAt < prevEnd }
            val prevPrCount = AnalyticsSummary.countPrEvents(nonDeloadWorking, prevStart, prevEnd)
            val prevCardioMinutes = CardioStats.totalMinutes(
                cardioLogs.filter { it.startedAt >= prevStart && it.startedAt < prevEnd }
            )
            MonthTotals(
                sessions = prevSessions,
                volumeKg = prevVolume,
                prCount = prevPrCount,
                cardioMinutes = prevCardioMinutes,
            )
        }

        val volumeChangePercent = if (previousTotals == null || previousTotals.volumeKg <= 0.0) {
            null
        } else {
            (((currentTotals.volumeKg - previousTotals.volumeKg) / previousTotals.volumeKg) * 100.0).roundToInt()
        }

        // คำนวณ improvements และ goalsReached ในรอบเดียวแบบ O(N)
        val bestBeforeByEx = HashMap<Long, Double>()
        val bestInMonthByEx = HashMap<Long, Double>()
        val nameByEx = HashMap<Long, String>()
        val goalByEx = goals.associateBy { it.exerciseId }
        val firstReachedByEx = HashMap<Long, Long>()

        for (row in nonDeloadWorking) {
            val exId = row.set.exerciseId
            val t = row.sessionStartedAt
            if (!nameByEx.containsKey(exId)) {
                nameByEx[exId] = row.exerciseName
            }

            val e1rm = WorkoutMath.e1rm(row.set)
            if (e1rm != null) {
                if (t < monthStart) {
                    val prev = bestBeforeByEx[exId]
                    if (prev == null || e1rm > prev) bestBeforeByEx[exId] = e1rm
                } else if (t < monthEnd) {
                    val cur = bestInMonthByEx[exId]
                    if (cur == null || e1rm > cur) bestInMonthByEx[exId] = e1rm
                }
            }

            val goal = goalByEx[exId]
            if (goal != null && row.set.reps >= goal.reps && row.set.weightKg >= goal.weightKg) {
                val curReached = firstReachedByEx[exId]
                if (curReached == null || t < curReached) {
                    firstReachedByEx[exId] = t
                }
            }
        }

        val improvements = bestInMonthByEx.entries.mapNotNull { (exId, newE1rm) ->
            val prevE1rm = bestBeforeByEx[exId] ?: return@mapNotNull null
            if (prevE1rm <= 0.0 || (newE1rm * 10).roundToLong() <= (prevE1rm * 10).roundToLong()) return@mapNotNull null
            val name = exerciseNames[exId] ?: nameByEx[exId].orEmpty()
            ExerciseImprovement(
                exerciseId = exId,
                exerciseName = name,
                previousE1rm = prevE1rm,
                newE1rm = newE1rm,
            )
        }
            .sortedByDescending { (it.newE1rm - it.previousE1rm) / it.previousE1rm }
            .take(MAX_IMPROVEMENTS)

        val goalsReached = goals.mapNotNull { goal ->
            val reachedAt = firstReachedByEx[goal.exerciseId] ?: return@mapNotNull null
            if (reachedAt < monthStart || reachedAt >= monthEnd) return@mapNotNull null
            val name = exerciseNames[goal.exerciseId] ?: nameByEx[goal.exerciseId].orEmpty()
            MonthlyGoalReached(
                exerciseId = goal.exerciseId,
                exerciseName = name,
                weightKg = goal.weightKg,
                reps = goal.reps,
            )
        }

        return MonthlySummary(
            month = month,
            isCurrentMonth = isCurrentMonth,
            current = currentTotals,
            previous = previousTotals,
            previousMonth = previousMonth,
            comparedThroughDay = comparedThroughDay,
            volumeChangePercent = volumeChangePercent,
            improvements = improvements,
            goalsReached = goalsReached,
        )
    }

    /** ตั้งแต่เดือนแรกที่มีการซ้อมหรือคาร์ดิโอถึงเดือนปัจจุบัน เรียงเก่าไปใหม่ไม่ข้ามเดือน */
    fun availableMonths(
        finishedSessions: List<WorkoutSession>,
        cardioLogs: List<CardioLog>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<YearMonth> {
        val currentMonth = YearMonth.from(Instant.ofEpochMilli(nowMillis).atZone(zone))
        var earliestMillis: Long? = null
        for (s in finishedSessions) {
            if (s.endedAt != null && (earliestMillis == null || s.startedAt < earliestMillis)) {
                earliestMillis = s.startedAt
            }
        }
        for (c in cardioLogs) {
            if (earliestMillis == null || c.startedAt < earliestMillis) {
                earliestMillis = c.startedAt
            }
        }
        val firstMonth = earliestMillis
            ?.let { YearMonth.from(Instant.ofEpochMilli(it).atZone(zone)) }
            ?.takeIf { !it.isAfter(currentMonth) }
            ?: return listOf(currentMonth)

        val months = mutableListOf<YearMonth>()
        var cursor = firstMonth
        while (!cursor.isAfter(currentMonth)) {
            months += cursor
            cursor = cursor.plusMonths(1)
        }
        return months
    }

    /** วันที่ 1–7 ของเดือน คืนเดือนก่อนถ้าเดือนก่อนมีกิจกรรมอย่างน้อย 1 และยังไม่เคยดู/ปิดการ์ด */
    fun homeCardMonth(
        nowMillis: Long,
        seenMonth: String?,
        finishedSessions: List<WorkoutSession>,
        cardioLogs: List<CardioLog>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): YearMonth? {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        if (today.dayOfMonth !in 1..7) return null

        val previousMonth = YearMonth.from(today).minusMonths(1)
        if (seenMonth == previousMonth.toString()) return null

        val prevStart = previousMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val prevEnd = previousMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val hasActivity = finishedSessions.any {
            it.endedAt != null && it.startedAt >= prevStart && it.startedAt < prevEnd
        } || cardioLogs.any {
            it.startedAt >= prevStart && it.startedAt < prevEnd
        }
        return if (hasActivity) previousMonth else null
    }
}
