package com.chayakorn.workoutlog.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Month
import java.time.YearMonth
import kotlin.math.abs

/** ข้อความส่วนเทียบกับเดือนก่อน และสถานะว่าเพิ่มขึ้นหรือไม่ (เพื่อเลือกสีเน้น) */
data class DeltaText(
    val text: String,
    val isIncrease: Boolean,
)

/** ฟังก์ชันล้วนสำหรับสร้างข้อความแสดงผลในหน้าสรุปรายเดือนและการ์ดบนหน้า Home */
object MonthlySummaryText {

    private const val MINUS = "−"

    fun fullThaiMonthName(month: YearMonth): String = when (month.month) {
        Month.JANUARY -> "มกราคม"
        Month.FEBRUARY -> "กุมภาพันธ์"
        Month.MARCH -> "มีนาคม"
        Month.APRIL -> "เมษายน"
        Month.MAY -> "พฤษภาคม"
        Month.JUNE -> "มิถุนายน"
        Month.JULY -> "กรกฎาคม"
        Month.AUGUST -> "สิงหาคม"
        Month.SEPTEMBER -> "กันยายน"
        Month.OCTOBER -> "ตุลาคม"
        Month.NOVEMBER -> "พฤศจิกายน"
        Month.DECEMBER -> "ธันวาคม"
    }

    fun shortThaiMonthName(month: YearMonth): String = when (month.month) {
        Month.JANUARY -> "ม.ค."
        Month.FEBRUARY -> "ก.พ."
        Month.MARCH -> "มี.ค."
        Month.APRIL -> "เม.ย."
        Month.MAY -> "พ.ค."
        Month.JUNE -> "มิ.ย."
        Month.JULY -> "ก.ค."
        Month.AUGUST -> "ส.ค."
        Month.SEPTEMBER -> "ก.ย."
        Month.OCTOBER -> "ต.ค."
        Month.NOVEMBER -> "พ.ย."
        Month.DECEMBER -> "ธ.ค."
    }

    /** บรรทัดช่วงเทียบใต้ชื่อเดือน */
    fun comparisonPeriod(summary: MonthlySummary): String {
        if (summary.previous == null) return "ยังไม่มีเดือนก่อนให้เทียบ"
        val prevShort = shortThaiMonthName(summary.previousMonth)
        return if (summary.isCurrentMonth && summary.comparedThroughDay != null) {
            val day = summary.comparedThroughDay
            if (day == 1) {
                "ถึงวันนี้ · เทียบ 1 $prevShort"
            } else {
                "ถึงวันนี้ · เทียบ 1–$day $prevShort"
            }
        } else {
            "เทียบทั้งเดือน $prevShort"
        }
    }

    /** บรรทัดเทียบของตัวเลขจำนวนเต็ม (ครั้ง, PR, นาที) — null เมื่อไม่มีเดือนก่อนให้เทียบ */
    fun countDelta(current: Int, previous: Int?, previousMonth: YearMonth): DeltaText? {
        if (previous == null) return null
        val diff = current - previous
        val prevShort = shortThaiMonthName(previousMonth)
        return when {
            diff > 0 -> DeltaText("+${Format.grouped(diff.toLong())} จาก $prevShort", isIncrease = true)
            diff < 0 -> DeltaText("$MINUS${Format.grouped(abs(diff.toLong()))} จาก $prevShort", isIncrease = false)
            else -> DeltaText("เท่าเดิม", isIncrease = false)
        }
    }

    /** บรรทัดเทียบของ Volume — null เมื่อไม่มีเดือนก่อนให้เทียบ */
    fun volumeDelta(summary: MonthlySummary): DeltaText? {
        val prev = summary.previous ?: return null
        val prevShort = shortThaiMonthName(summary.previousMonth)
        if (prev.volumeKg <= 0.0) {
            return DeltaText("$prevShort ไม่มีข้อมูล", isIncrease = false)
        }
        val pct = summary.volumeChangePercent ?: return DeltaText("$prevShort ไม่มีข้อมูล", isIncrease = false)
        return when {
            pct > 0 -> DeltaText("+$pct% จาก $prevShort", isIncrease = true)
            pct < 0 -> DeltaText("$MINUS${abs(pct)}% จาก $prevShort", isIncrease = false)
            else -> DeltaText("เท่าเดิม", isIncrease = false)
        }
    }

    /** หัวข้อของการ์ดแจ้งสรุปรายเดือนบนหน้า Home */
    fun homeCardTitle(month: YearMonth): String = "สรุป${fullThaiMonthName(month)}พร้อมแล้ว"

    /** บรรทัดรองของการ์ดบนหน้า Home เช่น "ซ้อม 13 ครั้ง · Volume +8% · PR 9 ครั้ง" */
    fun homeCardSubtitle(summary: MonthlySummary): String {
        // เดือนที่มีแต่คาร์ดิโอ ไม่ต้องโชว์เลข 0 ของเวท
        if (summary.current.sessions == 0 && summary.current.cardioMinutes > 0) {
            return "คาร์ดิโอ ${Format.grouped(summary.current.cardioMinutes.toLong())} นาที"
        }
        val volumePart = when (val pct = summary.volumeChangePercent) {
            null -> "Volume ${Format.volume(summary.current.volumeKg)} kg"
            in 1..Int.MAX_VALUE -> "Volume +$pct%"
            in Int.MIN_VALUE..-1 -> "Volume $MINUS${abs(pct)}%"
            else -> "Volume 0%"
        }
        return "ซ้อม ${Format.grouped(summary.current.sessions.toLong())} ครั้ง · $volumePart · PR ${Format.grouped(summary.current.prCount.toLong())} ครั้ง"
    }

    /** ข้อความ e1RM ก่อน/หลัง ปัด 1 ตำแหน่ง เช่น "e1RM 68.7 → 72.2 kg" */
    fun improvementDetail(item: ExerciseImprovement): String =
        "e1RM ${oneDecimal(item.previousE1rm)} → ${oneDecimal(item.newE1rm)} kg"

    /** ข้อความเป้าหมายที่ทำถึง เช่น "100 kg × 8" */
    fun goalReachedDetail(goal: MonthlyGoalReached): String =
        "${Format.kg(goal.weightKg)} kg × ${goal.reps}"

    /** แปลงค่า route argument "yyyy-MM" ให้เป็นเดือนที่อยู่ในช่วง availableMonths */
    fun resolveMonth(
        arg: String?,
        availableMonths: List<YearMonth>,
        fallback: YearMonth,
    ): YearMonth {
        val parsed = arg?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
        if (availableMonths.isEmpty()) return parsed ?: fallback
        val first = availableMonths.first()
        val last = availableMonths.last()
        return when {
            parsed == null -> last
            parsed.isBefore(first) -> first
            parsed.isAfter(last) -> last
            else -> parsed
        }
    }

    private fun oneDecimal(value: Double): String =
        BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).toPlainString()
}
