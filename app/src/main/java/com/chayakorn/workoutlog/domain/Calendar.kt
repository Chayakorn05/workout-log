package com.chayakorn.workoutlog.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** สถานะรายวันในแถบสัปดาห์ จ–อา */
data class WeekDayStatus(
    val date: LocalDate,
    val shortLabel: String,
    val isTrained: Boolean,
    val isToday: Boolean,
)

/** ตรรกะปฏิทินประวัติการซ้อมและการนับสัปดาห์ซ้อมต่อเนื่อง (ฟังก์ชันล้วน ทดสอบได้) */
object Calendar {

    private val THAI_SHORT_DAYS = listOf("จ", "อ", "พ", "พฤ", "ศ", "ส", "อา")

    /**
     * สร้างช่องตารางรายเดือนเริ่มจากวัน [firstDay] (ค่าเริ่มต้นวันจันทร์)
     * ช่องว่างก่อนวันที่ 1 และหลังวันสุดท้ายของเดือนเป็น null ความยาวเป็นพหุคูณของ 7 เสมอ
     */
    fun monthGrid(month: YearMonth, firstDay: DayOfWeek = DayOfWeek.MONDAY): List<LocalDate?> {
        val first = month.atDay(1)
        val leading = (first.dayOfWeek.value - firstDay.value + 7) % 7
        val days = month.lengthOfMonth()
        val trailing = (7 - (leading + days) % 7) % 7
        return buildList(leading + days + trailing) {
            repeat(leading) { add(null) }
            for (d in 1..days) add(month.atDay(d))
            repeat(trailing) { add(null) }
        }
    }

    /** นับจำนวนรอบซ้อมต่อวันตามโซนเวลาที่กำหนด */
    fun sessionsByDay(startTimes: List<Long>, zone: ZoneId = ZoneId.systemDefault()): Map<LocalDate, Int> =
        startTimes.groupingBy { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.eachCount()

    /** แถบ 7 วัน จ–อา ของสัปดาห์ที่มี [nowMillis] (ใช้ทั้ง Home และ widget) */
    fun weekStrip(
        startTimes: List<Long>,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<WeekDayStatus> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val trained = sessionsByDay(startTimes, zone).keys
        return THAI_SHORT_DAYS.mapIndexed { offset, label ->
            val date = monday.plusDays(offset.toLong())
            WeekDayStatus(date, label, isTrained = date in trained, isToday = date == today)
        }
    }

    /**
     * จำนวนสัปดาห์ (เริ่มวันจันทร์ตาม [Weeks.weekOf]) ที่ซ้อมติดต่อกันอย่างน้อยสัปดาห์ละ 1 ครั้ง
     * นับย้อนจากสัปดาห์นี้; ถ้าสัปดาห์นี้ยังไม่มีให้เริ่มนับจากสัปดาห์ที่แล้ว (ยังไม่ขาด)
     * ถ้าสัปดาห์ที่แล้วก็ไม่มี คืนค่า 0
     */
    fun weeklyStreak(
        startTimes: List<Long>,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Int {
        if (startTimes.isEmpty()) return 0
        val activeWeeks = startTimes.mapTo(mutableSetOf()) { Weeks.weekOf(it, zone).startMillis }
        val thisWeek = Weeks.weekOf(nowMillis, zone).startMillis
        val lastWeek = Weeks.weekOf(thisWeek - 1L, zone).startMillis

        var cursor = when {
            thisWeek in activeWeeks -> thisWeek
            lastWeek in activeWeeks -> lastWeek
            else -> return 0
        }
        var count = 0
        while (cursor in activeWeeks) {
            count++
            cursor = Weeks.weekOf(cursor - 1L, zone).startMillis
        }
        return count
    }
}
