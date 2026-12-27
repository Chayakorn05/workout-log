package com.chayakorn.workoutlog.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/**
 * สร้างคำอธิบายกราฟภาษาไทยสำหรับโปรแกรมอ่านหน้าจอ (TalkBack)
 * รวมสาระสำคัญ: จำนวนจุด, ค่าเริ่ม, ค่าล่าสุด และค่าต่ำสุด–สูงสุด
 */
object ChartDescriptions {

    /** คำอธิบายกราฟแนวโน้มของท่า (e1RM / น้ำหนัก / Volume) */
    fun exerciseTrend(
        metric: ExerciseMetric,
        points: List<TrendPoint>,
        goalWeightKg: Double? = null,
    ): String {
        if (points.isEmpty()) return ""
        val latest = formatExerciseValue(metric, points.last().value)
        val base = if (points.size == 1) {
            "กราฟแนวโน้ม ${metric.label} 1 รอบ ค่า $latest กิโลกรัม"
        } else {
            val start = formatExerciseValue(metric, points.first().value)
            val min = formatExerciseValue(metric, points.minOf { it.value })
            val max = formatExerciseValue(metric, points.maxOf { it.value })
            "กราฟแนวโน้ม ${metric.label} ${points.size} รอบ เริ่ม $start ล่าสุด $latest กิโลกรัม ต่ำสุด $min สูงสุด $max"
        }
        return if (metric == ExerciseMetric.WEIGHT && goalWeightKg != null && goalWeightKg > 0.0) {
            "$base เป้า ${Format.kg(goalWeightKg)} กิโลกรัม"
        } else {
            base
        }
    }

    /** คำอธิบายกราฟแท่ง Volume รายสัปดาห์ */
    fun weeklyVolume(weeks: List<WeekVolume>): String =
        if (weeks.isEmpty()) "" else volumeBars(periodLabel = "รายสัปดาห์", unitLabel = "สัปดาห์", volumesKg = weeks.map { it.volumeKg }) + " (สัปดาห์นี้ยังไม่จบ)"

    /** คำอธิบายกราฟแท่ง Volume รายเดือน */
    fun monthlyVolume(months: List<MonthVolume>): String =
        if (months.isEmpty()) "" else volumeBars(periodLabel = "รายเดือน", unitLabel = "เดือน", volumesKg = months.map { it.volumeKg }) + " (เดือนนี้ยังไม่จบ)"

    /** คำอธิบายกราฟแท่ง Volume ตามช่วงเวลา */
    fun volumeBars(periodLabel: String, unitLabel: String, volumesKg: List<Double>): String {
        if (volumesKg.isEmpty()) return ""
        val maxStr = Format.volume(volumesKg.max())
        val latestStr = Format.volume(volumesKg.last())
        return "กราฟแท่ง Volume $periodLabel ${volumesKg.size} $unitLabel สูงสุด $maxStr กิโลกรัม ล่าสุด $latestStr"
    }

    /** คำอธิบายกราฟแนวโน้มน้ำหนักตัว */
    fun bodyWeightTrend(points: List<BodyWeightChartPoint>): String {
        if (points.isEmpty()) return ""
        val latest = Format.kg(points.last().weightKg)
        if (points.size == 1) {
            return "กราฟแนวโน้มน้ำหนักตัว 1 วัน ค่า $latest กิโลกรัม"
        }
        val start = Format.kg(points.first().weightKg)
        val min = Format.kg(points.minOf { it.weightKg })
        val max = Format.kg(points.maxOf { it.weightKg })
        return "กราฟแนวโน้มน้ำหนักตัว ${points.size} วัน เริ่ม $start ล่าสุด $latest กิโลกรัม ต่ำสุด $min สูงสุด $max"
    }

    /** คำอธิบายกราฟแนวโน้มสัดส่วนร่างกาย */
    fun measurementTrend(typeLabel: String, points: List<TrendPoint>): String {
        if (points.isEmpty()) return ""
        val latest = Format.kg(points.last().value)
        if (points.size == 1) {
            return "กราฟแนวโน้ม$typeLabel 1 วัน ค่า $latest เซนติเมตร"
        }
        val start = Format.kg(points.first().value)
        val min = Format.kg(points.minOf { it.value })
        val max = Format.kg(points.maxOf { it.value })
        return "กราฟแนวโน้ม$typeLabel ${points.size} วัน เริ่ม $start ล่าสุด $latest เซนติเมตร ต่ำสุด $min สูงสุด $max"
    }

    /** แปลงเพซ (วินาทีต่อกิโลเมตร) เป็นคำอ่านภาษาไทย เช่น "5 นาที 53 วินาทีต่อกิโลเมตร" */
    fun formatPaceThai(secondsPerKm: Int): String =
        "${formatPaceDuration(secondsPerKm)}ต่อกิโลเมตร"

    /** คำอธิบายกราฟแนวโน้มเพซหรือความเร็วคาร์ดิโอ */
    fun paceTrend(typeName: String, points: List<PacePoint>, useSpeed: Boolean = false): String {
        if (points.isEmpty()) return ""
        if (useSpeed) {
            val latest = formatSpeed(points.last().speedKmh)
            if (points.size == 1) {
                return "กราฟแนวโน้มความเร็ว $typeName 1 ครั้ง ค่า $latest กิโลเมตรต่อชั่วโมง"
            }
            val start = formatSpeed(points.first().speedKmh)
            val fastest = formatSpeed(points.maxOf { it.speedKmh })
            val slowest = formatSpeed(points.minOf { it.speedKmh })
            return "กราฟแนวโน้มความเร็ว $typeName ${points.size} ครั้ง เริ่ม $start ล่าสุด $latest กิโลเมตรต่อชั่วโมง เร็วสุด $fastest ช้าสุด $slowest"
        }
        val latest = formatPaceThai(points.last().secondsPerKm)
        if (points.size == 1) {
            return "กราฟแนวโน้มเพซ $typeName 1 ครั้ง ค่า $latest"
        }
        val start = formatPaceDuration(points.first().secondsPerKm)
        val fastest = formatPaceDuration(points.minOf { it.secondsPerKm })
        val slowest = formatPaceDuration(points.maxOf { it.secondsPerKm })
        return "กราฟแนวโน้มเพซ $typeName ${points.size} ครั้ง เริ่ม $start ล่าสุด $latest เร็วสุด $fastest ช้าสุด $slowest"
    }

    /** คำอธิบายกราฟแท่งพลังงานรายวัน (เวท + คาร์ดิโอ) */
    fun weeklyEnergy(days: List<DayEnergy>): String {
        if (days.isEmpty()) return ""
        val total = days.sumOf { it.strengthKcal }.roundToInt() + days.sumOf { it.cardioKcal }.roundToInt() // ปัดแยกให้ตรงกับยอดบนการ์ด
        if (total == 0) {
            return if (days.any { it.missingWeight }) {
                "กราฟแท่งพลังงานรายวัน ${days.size} วัน มีการซ้อมแต่ยังไม่มีน้ำหนักตัว จึงประมาณแคลอรีไม่ได้"
            } else {
                "กราฟแท่งพลังงานรายวัน ${days.size} วัน ยังไม่มีข้อมูล"
            }
        }
        val max = days.maxOf { it.totalKcal }.roundToInt()
        val lastActive = days.lastOrNull { it.totalKcal.roundToInt() > 0 }
            ?: days.last { it.totalKcal > 0.0 }
        val lastActiveDay = thaiDayName(LocalDate.ofEpochDay(lastActive.epochDay).dayOfWeek)
        val lastActiveKcal = lastActive.totalKcal.roundToInt()
        return "กราฟแท่งพลังงานรายวัน ${days.size} วัน รวม ${Format.grouped(total.toLong())} กิโลแคลอรี สูงสุด ${Format.grouped(max.toLong())} ล่าสุดวัน$lastActiveDay ${Format.grouped(lastActiveKcal.toLong())}"
    }

    private fun thaiDayName(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "จันทร์"
        DayOfWeek.TUESDAY -> "อังคาร"
        DayOfWeek.WEDNESDAY -> "พุธ"
        DayOfWeek.THURSDAY -> "พฤหัสบดี"
        DayOfWeek.FRIDAY -> "ศุกร์"
        DayOfWeek.SATURDAY -> "เสาร์"
        DayOfWeek.SUNDAY -> "อาทิตย์"
    }

    /** คำอธิบายกราฟแท่งนาทีคาร์ดิโอรายสัปดาห์ */
    fun cardioWeeklyMinutes(weeks: List<CardioWeek>, goalMinutes: Int = 0): String {
        if (weeks.isEmpty()) return ""
        val max = weeks.maxOf { it.minutes }
        val latest = weeks.last().minutes
        val base = "กราฟแท่งนาทีคาร์ดิโอ ${weeks.size} สัปดาห์ สูงสุด ${Format.grouped(max.toLong())} นาที ล่าสุด ${Format.grouped(latest.toLong())}"
        val withGoal = if (goalMinutes > 0) "$base เป้า ${Format.grouped(goalMinutes.toLong())} นาที" else base
        return "$withGoal (สัปดาห์นี้ยังไม่จบ)"
    }

    private fun formatSpeed(kmh: Double): String = String.format(Locale.ROOT, "%.1f", kmh)

    private fun formatExerciseValue(metric: ExerciseMetric, value: Double): String = when (metric) {
        ExerciseMetric.E1RM -> Format.kg(Math.round(value * 10) / 10.0)
        ExerciseMetric.WEIGHT -> Format.kg(value)
        ExerciseMetric.VOLUME -> Format.volume(value)
    }

    private fun formatPaceDuration(secondsPerKm: Int): String {
        val safe = secondsPerKm.coerceAtLeast(0)
        val minutes = safe / 60
        val seconds = safe % 60
        return when {
            minutes > 0 && seconds > 0 -> "$minutes นาที $seconds วินาที"
            minutes > 0 -> "$minutes นาที"
            else -> "$seconds วินาที"
        }
    }
}
