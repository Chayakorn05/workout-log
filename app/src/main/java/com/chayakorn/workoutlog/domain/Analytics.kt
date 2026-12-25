package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.SetWithGroup
import com.chayakorn.workoutlog.data.SetWithSessionTime
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** ตัวชี้วัดที่แสดงบนกราฟแนวโน้มของแต่ละท่า */
enum class ExerciseMetric(val label: String) {
    E1RM("e1RM"),
    WEIGHT("น้ำหนัก"),
    VOLUME("Volume"),
}

/** 1 จุดบนกราฟแนวโน้มรายรอบของท่า (ใช้ได้ทั้ง e1RM, น้ำหนัก, Volume และเพซ) */
data class TrendPoint(
    val sessionStartedAt: Long,
    val value: Double,
    /** เซ็ตที่เป็นตัวแทนของจุดนี้ (null สำหรับ Volume หรือเพซ) */
    val set: SetLog?,
    /** จำนวน working set ของท่านี้ในรอบนั้น */
    val setCount: Int,
)

/** สถานะเทียบกับเป้า 10–20 Effective Sets ต่อสัปดาห์ */
enum class VolumeStatus(val label: String) {
    BELOW("ต่ำกว่าเป้า"),
    WITHIN("ตามเป้า"),
    ABOVE("เกินเป้า"),
}

data class MuscleVolume(val group: MuscleGroup, val effectiveSets: Double) {
    val status: VolumeStatus
        get() = when {
            effectiveSets < Analytics.WEEKLY_TARGET_MIN -> VolumeStatus.BELOW
            effectiveSets > Analytics.WEEKLY_TARGET_MAX -> VolumeStatus.ABOVE
            else -> VolumeStatus.WITHIN
        }
}

/** ยอดรวม Volume และจำนวนรอบใน 1 สัปดาห์ */
data class WeekVolume(
    val weekStartMillis: Long,
    val volumeKg: Double,
    val sessions: Int,
)

/** ยอดรวม Volume และจำนวนรอบใน 1 เดือน */
data class MonthVolume(
    val month: YearMonth,
    val volumeKg: Double,
    val sessions: Int,
)

/** ตรรกะหน้า Analytics (requirement ข้อ 3.6) */
object Analytics {

    const val WEEKLY_TARGET_MIN = 10.0
    const val WEEKLY_TARGET_MAX = 20.0

    /** จำนวนสัปดาห์สูงสุดที่ช่วง "ทั้งหมด" ยังแสดงแท่ง Volume เป็นรายสัปดาห์ (เกินกว่านี้รวมเป็นรายเดือน) */
    const val ALL_VOLUME_MAX_WEEKS = 26

    /** เซ็ตที่ท่านั้นเป็นกลุ่มรอง นับเป็นครึ่งเซ็ต */
    const val SECONDARY_WEIGHT = 0.5

    /**
     * แปลงเซ็ตทั้งหมดของท่าเป็นจุดบนกราฟ (1 จุดต่อรอบ, จัดกลุ่มด้วย sessionId) เรียงตามเวลา
     * ไม่นับเซ็ต warm-up และรอบ deload
     * - [ExerciseMetric.E1RM]: เซ็ตที่ให้ e1RM สูงสุดของรอบ (ข้ามรอบที่ไม่มีเซ็ตคำนวณ e1RM ได้)
     * - [ExerciseMetric.WEIGHT]: เซ็ตที่หนักที่สุดของรอบ (น้ำหนักเท่ากันเลือกจำนวนครั้งมากกว่า)
     * - [ExerciseMetric.VOLUME]: ผลรวม (น้ำหนัก × ครั้ง) ของ working sets ในรอบนั้น (set = null)
     */
    fun exerciseTrend(
        rows: List<SetWithSessionTime>,
        metric: ExerciseMetric,
    ): List<TrendPoint> {
        val working = rows.filter { !it.set.isWarmup && !it.sessionIsDeload }
        if (working.isEmpty()) return emptyList()

        return working
            .groupBy { it.set.sessionId }
            .entries
            .mapNotNull { (sessionId, sessionRows) ->
                val ordered = sessionRows.sortedWith(
                    compareBy<SetWithSessionTime>({ it.set.setOrder }, { it.set.loggedAt }, { it.set.id })
                )
                val time = ordered.first().sessionStartedAt
                val count = ordered.size
                val point = when (metric) {
                    ExerciseMetric.E1RM -> ordered
                        .mapNotNull { row -> WorkoutMath.e1rm(row.set)?.let { it to row.set } }
                        .maxByOrNull { it.first }
                        ?.let { (e1rm, set) -> TrendPoint(time, e1rm, set, count) }

                    ExerciseMetric.WEIGHT -> ordered
                        .maxWithOrNull(compareBy<SetWithSessionTime>({ it.set.weightKg }, { it.set.reps }))
                        ?.let { best -> TrendPoint(time, best.set.weightKg, best.set, count) }

                    ExerciseMetric.VOLUME -> TrendPoint(
                        sessionStartedAt = time,
                        value = WorkoutMath.totalVolume(ordered.map { it.set }),
                        set = null,
                        setCount = count,
                    )
                }
                point?.let { sessionId to it }
            }
            .sortedWith(compareBy<Pair<Long, TrendPoint>>({ it.second.sessionStartedAt }, { it.first }))
            .map { it.second }
    }

    /** คำนวณจุดกราฟทั้ง 3 ตัวชี้วัดของท่าเดียวกัน */
    fun exerciseTrends(rows: List<SetWithSessionTime>): Map<ExerciseMetric, List<TrendPoint>> =
        ExerciseMetric.entries.associateWith { exerciseTrend(rows, it) }

    /**
     * เลือกตัวชี้วัดที่แสดงจริงบนกราฟ:
     * ใช้ค่าที่ผู้ใช้เลือก (null = [ExerciseMetric.E1RM]) แต่ถ้าเป็น E1RM และไม่มีจุด e1RM → เปลี่ยนเป็น [ExerciseMetric.WEIGHT]
     */
    fun effectiveExerciseMetric(
        requested: ExerciseMetric?,
        trends: Map<ExerciseMetric, List<TrendPoint>>,
    ): ExerciseMetric {
        val preferred = requested ?: ExerciseMetric.E1RM
        return if (preferred == ExerciseMetric.E1RM && trends[ExerciseMetric.E1RM].isNullOrEmpty()) {
            ExerciseMetric.WEIGHT
        } else {
            preferred
        }
    }

    /** การเปลี่ยนแปลงของค่าจากจุดแรกถึงจุดล่าสุด (null ถ้ามีไม่ถึง 2 จุด) */
    fun trendChange(points: List<TrendPoint>): Double? =
        if (points.size < 2) null else points.last().value - points.first().value

    /**
     * Effective Sets ต่อกลุ่มกล้ามเนื้อ: กลุ่มหลัก = 1 เซ็ต, กลุ่มรอง = 0.5 เซ็ต
     * @param alwaysShow กลุ่มที่ต้องแสดงแม้เป็น 0 (เช่น กลุ่มที่อยู่ในตารางหลัก)
     * ผลลัพธ์เรียงตามลำดับใน enum MuscleGroup
     */
    fun weeklyEffectiveSets(rows: List<SetWithGroup>, alwaysShow: Set<MuscleGroup> = emptySet()): List<MuscleVolume> {
        val totals = mutableMapOf<MuscleGroup, Double>()
        rows.filter { WorkoutMath.isEffective(it.set) }.forEach { row ->
            totals.merge(row.primaryGroup, 1.0, Double::plus)
            row.secondaryGroup?.takeIf { it != row.primaryGroup }?.let { totals.merge(it, SECONDARY_WEIGHT, Double::plus) }
        }
        return MuscleGroup.entries
            .filter { it in alwaysShow || (totals[it] ?: 0.0) > 0 }
            .map { MuscleVolume(it, totals[it] ?: 0.0) }
    }

    /**
     * Volume รายสัปดาห์ย้อนหลัง [weeks] สัปดาห์ล่าสุด เรียงเก่า→ใหม่ (สัปดาห์นี้อยู่ท้าย)
     * รวมสัปดาห์ที่ไม่มีข้อมูลเป็น 0 ไม่นับ warm-up และนับจำนวน sessionId ที่ต่างกันในแต่ละสัปดาห์
     */
    fun weeklyVolume(
        rows: List<SetWithGroup>,
        weeks: Int,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<WeekVolume> {
        if (weeks <= 0) return emptyList()
        val currentStart = Weeks.weekOf(nowMillis, zone).startMillis
        val currentMonday = Instant.ofEpochMilli(currentStart).atZone(zone).toLocalDate()
        val workingByWeek = rows
            .filter { !it.set.isWarmup }
            .groupBy { Weeks.weekOf(it.sessionStartedAt, zone).startMillis }
        return (weeks - 1 downTo 0).map { offset ->
            val weekStart = currentMonday.minusWeeks(offset.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
            val weekRows = workingByWeek[weekStart].orEmpty()
            WeekVolume(
                weekStartMillis = weekStart,
                volumeKg = WorkoutMath.totalVolume(weekRows.map { it.set }),
                sessions = weekRows.map { it.set.sessionId }.distinct().size,
            )
        }
    }

    /**
     * Volume รายเดือนตั้งแต่เดือนแรกที่มีข้อมูลจนถึงเดือนของ [nowMillis] เรียงเก่า→ใหม่
     * รวมเดือนที่ไม่มีข้อมูลเป็น 0 ไม่นับ warm-up และนับจำนวน sessionId ที่ต่างกันในแต่ละเดือน
     */
    fun monthlyVolume(
        rows: List<SetWithGroup>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<MonthVolume> {
        val working = rows.filter { !it.set.isWarmup }
        if (working.isEmpty()) return emptyList()
        val workingByMonth = working.groupBy {
            YearMonth.from(Instant.ofEpochMilli(it.sessionStartedAt).atZone(zone))
        }
        val firstMonth = workingByMonth.keys.min()
        val lastMonth = maxOf(
            YearMonth.from(Instant.ofEpochMilli(nowMillis).atZone(zone)),
            workingByMonth.keys.max(),
        )
        val result = mutableListOf<MonthVolume>()
        var cursor = firstMonth
        while (!cursor.isAfter(lastMonth)) {
            val monthRows = workingByMonth[cursor].orEmpty()
            result += MonthVolume(
                month = cursor,
                volumeKg = WorkoutMath.totalVolume(monthRows.map { it.set }),
                sessions = monthRows.map { it.set.sessionId }.distinct().size,
            )
            cursor = cursor.plusMonths(1)
        }
        return result
    }

    /** ค่าเฉลี่ย Volume ต่อสัปดาห์ในช่วง [lookback] สัปดาห์ก่อนหน้าสัปดาห์ล่าสุด (null ถ้าไม่มีข้อมูลก่อนหน้าหรือเป็น 0) */
    fun previousWeeksAverage(weeks: List<WeekVolume>, lookback: Int = 4): Double? {
        if (weeks.size < 2 || lookback <= 0) return null
        val prev = weeks.dropLast(1).takeLast(lookback)
        val avg = prev.sumOf { it.volumeKg } / prev.size
        return avg.takeIf { it > 0.0 }
    }

    /** เปอร์เซ็นต์เปลี่ยนแปลงของสัปดาห์ล่าสุดเทียบค่าเฉลี่ย [lookback] สัปดาห์ก่อนหน้า (null ถ้าไม่มีข้อมูลก่อนหน้า) */
    fun weeklyVolumeChangePercent(weeks: List<WeekVolume>, lookback: Int = 4): Double? {
        val avg = previousWeeksAverage(weeks, lookback) ?: return null
        return ((weeks.last().volumeKg - avg) / avg) * 100.0
    }

    /** ค่าเฉลี่ย Volume ต่อเดือนในช่วง [lookback] เดือนก่อนหน้าเดือนล่าสุด (null ถ้าไม่มีข้อมูลก่อนหน้าหรือเป็น 0) */
    fun previousMonthsAverage(months: List<MonthVolume>, lookback: Int = 4): Double? {
        if (months.size < 2 || lookback <= 0) return null
        val prev = months.dropLast(1).takeLast(lookback)
        val avg = prev.sumOf { it.volumeKg } / prev.size
        return avg.takeIf { it > 0.0 }
    }

    /** เปอร์เซ็นต์เปลี่ยนแปลงของเดือนล่าสุดเทียบค่าเฉลี่ย [lookback] เดือนก่อนหน้า (null ถ้าไม่มีข้อมูลก่อนหน้า) */
    fun monthlyVolumeChangePercent(months: List<MonthVolume>, lookback: Int = 4): Double? {
        val avg = previousMonthsAverage(months, lookback) ?: return null
        return ((months.last().volumeKg - avg) / avg) * 100.0
    }
}
