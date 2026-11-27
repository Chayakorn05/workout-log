package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog
import java.math.BigDecimal

/** จัดรูปแบบตัวเลขสำหรับแสดงผล */
object Format {

    /** 60.0 -> "60", 62.5 -> "62.5", 61.25 -> "61.25" */
    fun kg(value: Double): String =
        BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    /** RIR: 2.0 -> "2", 1.5 -> "1.5", 3 ขึ้นไป -> "3+" (ตรงกับปุ่มเลือก 0/1/2/3+) */
    fun rir(value: Double): String = if (value >= 3.0) "3+" else kg(value)

    /** Ghost Text ของคอลัมน์ Previous เช่น "60kg x 8 @2RIR" */
    fun previous(set: SetLog): String = buildString {
        append(kg(set.weightKg)).append("kg x ").append(set.reps)
        set.rir?.let { append(" @").append(rir(it)).append("RIR") }
    }
}
