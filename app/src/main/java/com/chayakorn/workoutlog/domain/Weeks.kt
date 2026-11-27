package com.chayakorn.workoutlog.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** ช่วงเวลา [startMillis, endMillis) */
data class TimeRange(val startMillis: Long, val endMillis: Long)

/** สัปดาห์เริ่มวันจันทร์ 00:00 ตามเวลาเครื่อง */
object Weeks {

    fun weekOf(timeMillis: Long, zone: ZoneId = ZoneId.systemDefault()): TimeRange {
        val monday = Instant.ofEpochMilli(timeMillis).atZone(zone).toLocalDate()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val start = monday.atStartOfDay(zone)
        return TimeRange(start.toInstant().toEpochMilli(), start.plusWeeks(1).toInstant().toEpochMilli())
    }
}
