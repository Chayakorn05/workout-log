package com.chayakorn.workoutlog.domain

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** กลุ่มของรอบซ้อมในเดือนเดียวกัน (หัวข้อในหน้า History) */
data class MonthGroup<T>(val month: YearMonth, val items: List<T>)

object HistoryGrouping {

    /** จัดกลุ่มตามเดือน คงลำดับเดิมของรายการ (ส่งมาเรียงใหม่สุดก่อน) */
    fun <T> byMonth(items: List<T>, zone: ZoneId = ZoneId.systemDefault(), timeOf: (T) -> Long): List<MonthGroup<T>> =
        items.groupBy { YearMonth.from(Instant.ofEpochMilli(timeOf(it)).atZone(zone)) }
            .map { (month, list) -> MonthGroup(month, list) }
}
