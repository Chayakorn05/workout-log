package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AnalyticsRangeTest {

    private val bangkok = ZoneId.of("Asia/Bangkok")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 18): Long =
        LocalDate.of(year, month, day).atTime(hour, 0).atZone(bangkok).toInstant().toEpochMilli()

    private fun toDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(bangkok).toLocalDate()

    @Test fun `startMillis returns Monday 00_00 of weeks minus 1 weeks before current week`() {
        // พุธ 15 พ.ค. 2024 -> สัปดาห์นี้เริ่มจันทร์ 13 พ.ค. 2024
        val now = millis(2024, 5, 15)

        // 3 เดือน = 13 สัปดาห์ -> ย้อน 12 สัปดาห์ = จันทร์ 19 ก.พ. 2024 00:00
        val start3m = AnalyticsRange.MONTHS_3.startMillis(now, bangkok)!!
        assertEquals(LocalDate.of(2024, 2, 19), toDate(start3m))
        assertEquals(millis(2024, 2, 19, hour = 0), start3m)

        // 6 เดือน = 26 สัปดาห์ -> ย้อน 25 สัปดาห์ = จันทร์ 20 พ.ย. 2023 00:00 (ข้ามปี)
        val start6m = AnalyticsRange.MONTHS_6.startMillis(now, bangkok)!!
        assertEquals(LocalDate.of(2023, 11, 20), toDate(start6m))
        assertEquals(millis(2023, 11, 20, hour = 0), start6m)

        // ทั้งหมด -> null
        assertNull(AnalyticsRange.ALL.startMillis(now, bangkok))
    }

    @Test fun `range metadata matches expected Thai labels and overlines`() {
        assertEquals("3 เดือน", AnalyticsRange.MONTHS_3.label)
        assertEquals("3 เดือนล่าสุด", AnalyticsRange.MONTHS_3.overline)
        assertEquals(13, AnalyticsRange.MONTHS_3.weeks)

        assertEquals("6 เดือน", AnalyticsRange.MONTHS_6.label)
        assertEquals("6 เดือนล่าสุด", AnalyticsRange.MONTHS_6.overline)
        assertEquals(26, AnalyticsRange.MONTHS_6.weeks)

        assertEquals("ทั้งหมด", AnalyticsRange.ALL.label)
        assertEquals("ทั้งหมด", AnalyticsRange.ALL.overline)
        assertNull(AnalyticsRange.ALL.weeks)
    }
}
