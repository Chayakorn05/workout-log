package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class CalendarTest {

    private val bangkok: ZoneId = ZoneId.of("Asia/Bangkok")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 18, minute: Int = 0): Long =
        LocalDate.of(year, month, day).atTime(hour, minute).atZone(bangkok).toInstant().toEpochMilli()

    @Test fun `monthGrid when first day is Monday has no leading nulls`() {
        // มกราคม 2024: วันที่ 1 เป็นวันจันทร์ มี 31 วัน
        val grid = Calendar.monthGrid(YearMonth.of(2024, 1), DayOfWeek.MONDAY)
        assertEquals(0, grid.size % 7)
        assertEquals(35, grid.size)
        assertEquals(LocalDate.of(2024, 1, 1), grid.first())
        assertEquals(LocalDate.of(2024, 1, 31), grid[30])
        assertTrue(grid.subList(31, 35).all { it == null })
    }

    @Test fun `monthGrid when first day is Sunday has 6 leading nulls`() {
        // กันยายน 2024: วันที่ 1 เป็นวันอาทิตย์ มี 30 วัน
        val grid = Calendar.monthGrid(YearMonth.of(2024, 9), DayOfWeek.MONDAY)
        assertEquals(0, grid.size % 7)
        assertEquals(42, grid.size)
        assertTrue(grid.subList(0, 6).all { it == null })
        assertEquals(LocalDate.of(2024, 9, 1), grid[6])
        assertEquals(LocalDate.of(2024, 9, 30), grid[35])
        assertTrue(grid.subList(36, 42).all { it == null })
    }

    @Test fun `monthGrid handles leap year February with 29 days`() {
        // กุมภาพันธ์ 2024 (ปีอธิกสุรทิน): วันที่ 1 เป็นวันพฤหัส มี 29 วัน
        val grid = Calendar.monthGrid(YearMonth.of(2024, 2), DayOfWeek.MONDAY)
        assertEquals(0, grid.size % 7)
        assertEquals(35, grid.size)
        assertTrue(grid.subList(0, 3).all { it == null })
        assertEquals(LocalDate.of(2024, 2, 1), grid[3])
        assertEquals(LocalDate.of(2024, 2, 29), grid[31])
        assertNull(grid[32])
        assertEquals(29, grid.count { it != null })
    }

    @Test fun `sessionsByDay counts multiple sessions on the same day`() {
        val times = listOf(
            millis(2024, 5, 10, 7, 30),
            millis(2024, 5, 10, 19, 0),
            millis(2024, 5, 12, 0, 30), // 00:30 น. เวลาไทย (ยังเป็นวันก่อนหน้าใน UTC)
        )
        val counts = Calendar.sessionsByDay(times, bangkok)
        assertEquals(
            mapOf(
                LocalDate.of(2024, 5, 10) to 2,
                LocalDate.of(2024, 5, 12) to 1,
            ),
            counts,
        )
    }

    @Test fun `weeklyStreak returns 0 when no sessions`() {
        val now = millis(2024, 5, 15, 18, 0) // พุธสัปดาห์ 13–19 พ.ค. 2024
        assertEquals(0, Calendar.weeklyStreak(emptyList(), now, bangkok))
    }

    @Test fun `weeklyStreak counts consecutive weeks including this week`() {
        val now = millis(2024, 5, 15, 18, 0) // สัปดาห์นี้: 13–19 พ.ค.
        val times = listOf(
            millis(2024, 5, 14), // สัปดาห์นี้
            millis(2024, 5, 13), // สัปดาห์นี้ (รอบที่ 2 นับเป็น 1 สัปดาห์)
            millis(2024, 5, 8),  // สัปดาห์ที่แล้ว (6–12 พ.ค.)
            millis(2024, 5, 5),  // 2 สัปดาห์ก่อน (29 เม.ย.–5 พ.ค.)
            millis(2024, 4, 20), // ข้ามสัปดาห์ 22–28 เม.ย. -> หยุดนับ
        )
        assertEquals(3, Calendar.weeklyStreak(times, now, bangkok))
    }

    @Test fun `weeklyStreak starts from last week if this week has no sessions yet`() {
        val now = millis(2024, 5, 15, 18, 0) // สัปดาห์นี้ (13–19 พ.ค.) ยังไม่ได้ซ้อม
        val times = listOf(
            millis(2024, 5, 11), // สัปดาห์ที่แล้ว (6–12 พ.ค.)
            millis(2024, 5, 1),  // 2 สัปดาห์ก่อน (29 เม.ย.–5 พ.ค.)
        )
        assertEquals(2, Calendar.weeklyStreak(times, now, bangkok))
    }

    @Test fun `weeklyStreak stops on gap and returns 0 when last week is also missed`() {
        val now = millis(2024, 5, 15, 18, 0)
        // มีสัปดาห์นี้ แต่ขาดสัปดาห์ที่แล้ว -> นับแค่ 1
        val gapAfterThisWeek = listOf(
            millis(2024, 5, 14),
            millis(2024, 5, 2),
        )
        assertEquals(1, Calendar.weeklyStreak(gapAfterThisWeek, now, bangkok))

        // ขาดทั้งสัปดาห์นี้และสัปดาห์ที่แล้ว -> 0
        val missedBoth = listOf(
            millis(2024, 5, 5),
            millis(2024, 4, 28),
        )
        assertEquals(0, Calendar.weeklyStreak(missedBoth, now, bangkok))
    }

    @Test fun `weekStrip marks trained days and today from Monday to Sunday`() {
        // เสาร์ 19 ธ.ค. 2026 · ซ้อม จ 14 (2 รอบ), พ 16, และอาทิตย์ที่แล้ว 13
        val strip = Calendar.weekStrip(
            listOf(millis(2026, 12, 14, 7), millis(2026, 12, 14, 19), millis(2026, 12, 16), millis(2026, 12, 13)),
            nowMillis = millis(2026, 12, 19, 0, 1),
            zone = bangkok,
        )
        assertEquals(listOf("จ", "อ", "พ", "พฤ", "ศ", "ส", "อา"), strip.map { it.shortLabel })
        assertEquals(LocalDate.of(2026, 12, 14), strip.first().date)
        assertEquals(listOf("จ", "พ"), strip.filter { it.isTrained }.map { it.shortLabel })
        assertEquals(listOf("ส"), strip.filter { it.isToday }.map { it.shortLabel })
    }

    @Test fun `weekStrip on Sunday still shows the same week`() {
        val strip = Calendar.weekStrip(emptyList(), millis(2026, 12, 20, 23, 59), bangkok)
        assertEquals(LocalDate.of(2026, 12, 14), strip.first().date)
        assertTrue(strip.last().isToday)
    }
}
