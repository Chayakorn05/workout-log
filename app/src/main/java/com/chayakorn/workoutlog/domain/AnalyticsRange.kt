package com.chayakorn.workoutlog.domain

import java.time.Instant
import java.time.ZoneId

/** ตัวเลือกช่วงเวลาหลักของหน้า Analytics (ใช้กับสรุปภาพรวม, กราฟรายท่า และแท็บ Volume) */
enum class AnalyticsRange(
    val label: String,
    val weeks: Int?,
    val overline: String,
) {
    MONTHS_3("3 เดือน", 13, "3 เดือนล่าสุด"),
    MONTHS_6("6 เดือน", 26, "6 เดือนล่าสุด"),
    ALL("ทั้งหมด", null, "ทั้งหมด");

    /**
     * เวลาเริ่มต้นของช่วง (วันจันทร์ 00:00 ของ [weeks] - 1 สัปดาห์ก่อนสัปดาห์ปัจจุบัน)
     * คืน null เมื่อเป็น [ALL]
     */
    fun startMillis(
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val w = weeks ?: return null
        val currentWeek = Weeks.weekOf(nowMillis, zone)
        val currentMonday = Instant.ofEpochMilli(currentWeek.startMillis).atZone(zone).toLocalDate()
        return currentMonday.minusWeeks((w - 1).toLong())
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    }
}
