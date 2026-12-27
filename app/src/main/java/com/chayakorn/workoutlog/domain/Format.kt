package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog
import java.math.BigDecimal
import java.util.Locale

/** จัดรูปแบบตัวเลขสำหรับแสดงผล */
object Format {

    /** 60.0 -> "60", 62.5 -> "62.5", 61.25 -> "61.25" */
    fun kg(value: Double): String =
        BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    /** ใส่จุลภาคคั่นหลักพัน เช่น 13365 -> "13,365" */
    fun grouped(value: Long): String = String.format(Locale.US, "%,d", value)

    /** ยอดรวม Volume (ปัดเป็นจำนวนเต็ม + จุลภาคหลักพัน) เช่น 13365.4 -> "13,365" */
    fun volume(kg: Double): String = grouped(Math.round(kg))

    /** รูปแบบย่อสำหรับป้ายแกนกราฟ เช่น 500 -> "500", 2500 -> "2.5k", 12000 -> "12k" */
    fun compact(value: Double): String {
        val abs = kotlin.math.abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            abs >= 1_000_000.0 -> "$sign${compactDecimal(abs / 1_000_000.0)}M"
            abs >= 1_000.0 -> "$sign${compactDecimal(abs / 1_000.0)}k"
            else -> kg(value)
        }
    }

    private fun compactDecimal(value: Double): String =
        BigDecimal.valueOf(value).setScale(1, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    /** RIR: 2.0 -> "2", 1.5 -> "1.5", 3 ขึ้นไป -> "3+" (ตรงกับปุ่มเลือก 0/1/2/3+) */
    fun rir(value: Double): String = if (value >= 3.0) "3+" else kg(value)

    /** เวลานับถอยหลัง ปัดขึ้นเป็นวินาที: 90_000 -> "1:30", 400 -> "0:01" */
    fun countdown(millis: Long): String {
        val totalSec = (millis.coerceAtLeast(0) + 999) / 1000
        return String.format(Locale.ROOT, "%d:%02d", totalSec / 60, totalSec % 60)
    }

    /** ระยะเวลา: "45:09" หรือ "1:05:09" */
    fun duration(millis: Long): String {
        val totalSec = millis.coerceAtLeast(0) / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%02d:%02d", m, s)
    }

    /** ระยะเวลาเป็นคำภาษาไทย (ปัดเป็นนาทีใกล้สุด ให้ตรงกับหน้ารายละเอียดรอบ): "ไม่ถึง 1 นาที", "45 นาที", "1 ชม.", "1 ชม. 5 นาที" */
    fun durationWords(millis: Long): String {
        val totalMin = (millis.coerceAtLeast(0L) + 30_000L) / 60_000L
        if (totalMin < 1L) return "ไม่ถึง 1 นาที"
        val h = totalMin / 60L
        val m = totalMin % 60L
        return when {
            h == 0L -> "$m นาที"
            m == 0L -> "$h ชม."
            else -> "$h ชม. $m นาที"
        }
    }

    /** Ghost Text ของคอลัมน์ Previous เช่น "60kg x 8 @2RIR" */
    fun previous(set: SetLog): String = buildString {
        append(kg(set.weightKg)).append("kg x ").append(set.reps)
        set.rir?.let { append(" @").append(rir(it)).append("RIR") }
    }
}
