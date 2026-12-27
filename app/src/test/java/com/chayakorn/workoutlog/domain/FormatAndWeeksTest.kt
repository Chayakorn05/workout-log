package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.ui.common.ThaiDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class FormatAndWeeksTest {

    @Test fun `kg formatting drops trailing zeros`() {
        assertEquals("60", Format.kg(60.0))
        assertEquals("62.5", Format.kg(62.5))
        assertEquals("61.25", Format.kg(61.25))
        assertEquals("0", Format.kg(0.0))
    }

    @Test fun `rir 3 or more shows as 3+`() {
        assertEquals("0", Format.rir(0.0))
        assertEquals("1.5", Format.rir(1.5))
        assertEquals("3+", Format.rir(3.0))
    }

    @Test fun `durationWords formats millis into Thai words rounding to nearest minute`() {
        assertEquals("ไม่ถึง 1 นาที", Format.durationWords(-5_000L))
        assertEquals("ไม่ถึง 1 นาที", Format.durationWords(0L))
        assertEquals("ไม่ถึง 1 นาที", Format.durationWords(29_999L))
        assertEquals("1 นาที", Format.durationWords(60_000L))
        assertEquals("46 นาที", Format.durationWords(45 * 60_000L + 45_000L))
        assertEquals("1 ชม.", Format.durationWords(59 * 60_000L + 30_000L))
        assertEquals("1 ชม. 5 นาที", Format.durationWords(65 * 60_000L + 20_000L))
    }

    @Test fun `previous ghost text`() {
        assertEquals("60kg x 8 @2RIR", Format.previous(working(60.0, 8, 2.0)))
        assertEquals("62.5kg x 6", Format.previous(working(62.5, 6, null)))
    }

    @Test fun `week starts Monday midnight`() {
        val zone = ZoneId.of("Asia/Bangkok")
        // 27 พ.ย. 2026 เป็นวันศุกร์ -> สัปดาห์คือ จ. 23 ถึงก่อน จ. 30
        val friday = LocalDateTime.of(2026, 11, 27, 21, 30).atZone(zone).toInstant().toEpochMilli()
        val range = Weeks.weekOf(friday, zone)
        assertEquals(LocalDateTime.of(2026, 11, 23, 0, 0).atZone(zone).toInstant().toEpochMilli(), range.startMillis)
        assertEquals(LocalDateTime.of(2026, 11, 30, 0, 0).atZone(zone).toInstant().toEpochMilli(), range.endMillis)

        // วันจันทร์ 00:00 พอดี เป็นวันแรกของสัปดาห์นั้น
        assertEquals(range.endMillis, Weeks.weekOf(range.endMillis, zone).startMillis)
    }

    @Test fun `thai dates format deterministically with explicit zone`() {
        val zone = ZoneId.of("Asia/Bangkok")
        val millis = LocalDateTime.of(2026, 11, 27, 21, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals("21:30", ThaiDates.time(millis, zone))
        assertTrue(ThaiDates.shortDate(millis, zone).contains("27"))
        assertTrue(ThaiDates.shortDateTime(millis, zone).endsWith("21:30"))
        assertTrue(ThaiDates.dayAndTime(millis, zone).contains("2026"))
        assertTrue(ThaiDates.fullDate(millis, zone).contains("2026"))
        assertTrue(ThaiDates.month(YearMonth.of(2026, 11), zone).contains("2026"))
    }

    @Test fun `short date adds the year only when it is not this year`() {
        val zone = ZoneId.of("Asia/Bangkok")
        val millis = LocalDateTime.of(2025, 12, 31, 23, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals("31 ธ.ค.", ThaiDates.shortDateWithYear(millis, zone, today = LocalDate.of(2025, 12, 31)))
        assertEquals("31 ธ.ค. 2025", ThaiDates.shortDateWithYear(millis, zone, today = LocalDate.of(2026, 1, 1)))
    }
}
