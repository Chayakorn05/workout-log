package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.MuscleGroup.CHEST
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.SetWithGroup
import com.chayakorn.workoutlog.data.SetWithSessionTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class AnalyticsExtraTest {

    private val zone: ZoneId = ZoneId.of("Asia/Bangkok")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 10): Long =
        LocalDateTime.of(year, month, day, hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun toDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    private fun set(
        w: Double,
        r: Int,
        sessionId: Long = 1,
        order: Int = 1,
        warm: Boolean = false,
    ) = SetLog(
        sessionId = sessionId,
        exerciseId = 1,
        setOrder = order,
        isWarmup = warm,
        weightKg = w,
        reps = r,
        rir = 1.0,
    )

    private fun groupRow(
        w: Double,
        r: Int,
        sessionId: Long,
        startedAt: Long,
        warm: Boolean = false,
    ) = SetWithGroup(set(w, r, sessionId = sessionId, warm = warm), CHEST, null, startedAt)

    // ---------- weeklyVolume ----------

    @Test fun `weeklyVolume fills empty weeks with zero and spans month boundary`() {
        val now = millis(2026, 3, 18) // พุธ 18 มี.ค. 2026 -> จันทร์ 16 มี.ค. 2026
        val rows = listOf(
            groupRow(60.0, 10, sessionId = 1, startedAt = millis(2026, 2, 25)), // สัปดาห์ 23 ก.พ.
            groupRow(80.0, 5, sessionId = 2, startedAt = millis(2026, 3, 17)),  // สัปดาห์ 16 มี.ค. (สัปดาห์นี้)
        )

        val result = Analytics.weeklyVolume(rows, weeks = 4, nowMillis = now, zone = zone)

        assertEquals(
            listOf(
                LocalDate.of(2026, 2, 23),
                LocalDate.of(2026, 3, 2),
                LocalDate.of(2026, 3, 9),
                LocalDate.of(2026, 3, 16),
            ),
            result.map { toDate(it.weekStartMillis) },
        )
        assertEquals(listOf(600.0, 0.0, 0.0, 400.0), result.map { it.volumeKg })
        assertEquals(listOf(1, 0, 0, 1), result.map { it.sessions })
    }

    @Test fun `weeklyVolume handles cross-year boundary and ignores out-of-range rows`() {
        val now = millis(2026, 1, 7) // พุธ 7 ม.ค. 2026 -> จันทร์ 5 ม.ค. 2026
        val rows = listOf(
            groupRow(50.0, 10, sessionId = 1, startedAt = millis(2025, 12, 15)), // เก่ากว่า 3 สัปดาห์ -> ข้าม
            groupRow(60.0, 10, sessionId = 2, startedAt = millis(2025, 12, 24)), // สัปดาห์ 22 ธ.ค.
            groupRow(100.0, 5, sessionId = 3, startedAt = millis(2025, 12, 31)), // สัปดาห์ 29 ธ.ค. (ข้ามปี)
            groupRow(80.0, 10, sessionId = 4, startedAt = millis(2026, 1, 2)),   // สัปดาห์ 29 ธ.ค. (ข้ามปี)
            groupRow(50.0, 10, sessionId = 5, startedAt = millis(2026, 1, 6)),   // สัปดาห์ 5 ม.ค.
        )

        val result = Analytics.weeklyVolume(rows, weeks = 3, nowMillis = now, zone = zone)

        assertEquals(
            listOf(
                LocalDate.of(2025, 12, 22),
                LocalDate.of(2025, 12, 29),
                LocalDate.of(2026, 1, 5),
            ),
            result.map { toDate(it.weekStartMillis) },
        )
        assertEquals(listOf(600.0, 1300.0, 500.0), result.map { it.volumeKg })
        assertEquals(listOf(1, 2, 1), result.map { it.sessions })
    }

    @Test fun `weeklyVolume excludes warmups and counts distinct sessions`() {
        val now = millis(2026, 3, 18)
        val rows = listOf(
            groupRow(40.0, 10, sessionId = 10, startedAt = millis(2026, 3, 16), warm = true),
            groupRow(60.0, 10, sessionId = 10, startedAt = millis(2026, 3, 16)),
            groupRow(60.0, 8, sessionId = 10, startedAt = millis(2026, 3, 16)),
            groupRow(80.0, 5, sessionId = 11, startedAt = millis(2026, 3, 18)),
            // รอบที่มีแต่ warm-up ไม่นับทั้ง volume และจำนวนรอบ
            groupRow(50.0, 10, sessionId = 12, startedAt = millis(2026, 3, 18), warm = true),
        )

        val result = Analytics.weeklyVolume(rows, weeks = 2, nowMillis = now, zone = zone)

        assertEquals(0.0, result[0].volumeKg, 1e-9)
        assertEquals(0, result[0].sessions)
        assertEquals(1480.0, result[1].volumeKg, 1e-9)
        assertEquals(2, result[1].sessions)
    }

    @Test fun `weeklyVolume with empty rows returns all zero weeks`() {
        val now = millis(2026, 3, 18)
        val result = Analytics.weeklyVolume(emptyList(), weeks = 3, nowMillis = now, zone = zone)
        assertEquals(3, result.size)
        assertEquals(listOf(0.0, 0.0, 0.0), result.map { it.volumeKg })
        assertEquals(listOf(0, 0, 0), result.map { it.sessions })
    }

    @Test fun `weeklyVolumeChangePercent compares latest week against previous 4-week average`() {
        val weeks = listOf(
            WeekVolume(1L, 1000.0, 1),
            WeekVolume(2L, 1000.0, 1),
            WeekVolume(3L, 1000.0, 1),
            WeekVolume(4L, 1000.0, 1),
            WeekVolume(5L, 1120.0, 1),
        )
        assertEquals(1000.0, Analytics.previousWeeksAverage(weeks)!!, 1e-9)
        assertEquals(12.0, Analytics.weeklyVolumeChangePercent(weeks)!!, 1e-9)

        val varyingPrev = listOf(
            WeekVolume(1L, 9999.0, 1), // นอก lookback 4 สัปดาห์
            WeekVolume(2L, 1000.0, 1),
            WeekVolume(3L, 2000.0, 1),
            WeekVolume(4L, 3000.0, 1),
            WeekVolume(5L, 4000.0, 1),
            WeekVolume(6L, 0.0, 0),
        )
        assertEquals(2500.0, Analytics.previousWeeksAverage(varyingPrev)!!, 1e-9)

        val zeroPrev = listOf(
            WeekVolume(1L, 0.0, 0),
            WeekVolume(2L, 0.0, 0),
            WeekVolume(3L, 500.0, 1),
        )
        assertNull(Analytics.previousWeeksAverage(zeroPrev))
        assertNull(Analytics.weeklyVolumeChangePercent(zeroPrev))
        assertNull(Analytics.previousWeeksAverage(listOf(WeekVolume(1L, 500.0, 1))))
    }

    // ---------- monthlyVolume ----------

    @Test fun `monthlyVolume spans cross-year range, fills empty months with zero, and excludes warmups`() {
        val now = millis(2026, 2, 15)
        val rows = listOf(
            groupRow(50.0, 10, sessionId = 1, startedAt = millis(2025, 11, 5)),  // พ.ย. 2025: 500 kg, 1 รอบ
            groupRow(100.0, 5, sessionId = 1, startedAt = millis(2025, 11, 5), warm = true), // warm-up ไม่นับ
            groupRow(60.0, 10, sessionId = 2, startedAt = millis(2025, 11, 20)), // พ.ย. 2025: +600 = 1100, 2 รอบ
            // ธ.ค. 2025 ว่าง -> 0
            groupRow(80.0, 10, sessionId = 3, startedAt = millis(2026, 1, 10)),  // ม.ค. 2026: 800 kg, 1 รอบ
            // ก.พ. 2026 (เดือนปัจจุบัน) ว่าง -> 0
        )

        val result = Analytics.monthlyVolume(rows, nowMillis = now, zone = zone)

        assertEquals(
            listOf(
                MonthVolume(YearMonth.of(2025, 11), 1100.0, 2),
                MonthVolume(YearMonth.of(2025, 12), 0.0, 0),
                MonthVolume(YearMonth.of(2026, 1), 800.0, 1),
                MonthVolume(YearMonth.of(2026, 2), 0.0, 0),
            ),
            result,
        )
        assertEquals(emptyList<MonthVolume>(), Analytics.monthlyVolume(emptyList(), nowMillis = now, zone = zone))
    }

    @Test fun `monthlyVolumeChangePercent compares latest month against previous months average`() {
        val months = listOf(
            MonthVolume(YearMonth.of(2025, 10), 1000.0, 4),
            MonthVolume(YearMonth.of(2025, 11), 2000.0, 4),
            MonthVolume(YearMonth.of(2025, 12), 3000.0, 4),
            MonthVolume(YearMonth.of(2026, 1), 2000.0, 4),
            MonthVolume(YearMonth.of(2026, 2), 2500.0, 5), // เฉลี่ย 4 เดือนก่อน = 2000 -> +25%
        )
        assertEquals(2000.0, Analytics.previousMonthsAverage(months)!!, 1e-9)
        assertEquals(25.0, Analytics.monthlyVolumeChangePercent(months)!!, 1e-9)
    }

    // ---------- ExerciseRecords ----------

    @Test fun `exerciseRecords returns all null when empty or warmup only`() {
        val empty = ExerciseRecords.from(emptyList())
        assertNull(empty.maxWeight)
        assertNull(empty.bestE1rm)
        assertNull(empty.mostReps)
        assertNull(empty.bestSessionVolume)

        val warmOnly = ExerciseRecords.from(
            listOf(SetWithSessionTime(set(100.0, 10, sessionId = 1, warm = true), 1_000L))
        )
        assertNull(warmOnly.maxWeight)
        assertNull(warmOnly.bestE1rm)
        assertNull(warmOnly.mostReps)
        assertNull(warmOnly.bestSessionVolume)
    }

    @Test fun `exerciseRecords computes each record type and ignores warmups`() {
        val rows = listOf(
            // รอบ 1: น้ำหนักสูงสุด 100 kg (e1RM = 110, vol = 300 + 450 = 750)
            SetWithSessionTime(set(100.0, 3, sessionId = 1, order = 1), 1_000L),
            SetWithSessionTime(set(90.0, 5, sessionId = 1, order = 2), 1_000L),
            // รอบ 2: warm-up หนักและหลายครั้งต้องไม่นับ, e1RM สูงสุด 85×10 = 113.33, vol สูงสุด = 1650 (เซ็ตแรกคือ order 2)
            SetWithSessionTime(set(120.0, 20, sessionId = 2, order = 1, warm = true), 2_000L),
            SetWithSessionTime(set(80.0, 10, sessionId = 2, order = 2), 2_000L),
            SetWithSessionTime(set(85.0, 10, sessionId = 2, order = 3), 2_000L),
            // รอบ 3: ครั้งมากสุด 15 (> 12 จึงไม่คิด e1RM)
            SetWithSessionTime(set(50.0, 15, sessionId = 3, order = 1), 3_000L),
        )

        val records = ExerciseRecords.from(rows)

        assertEquals(100.0, records.maxWeight!!.value, 1e-9)
        assertEquals(1_000L, records.maxWeight!!.sessionStartedAt)
        assertEquals(3, records.maxWeight!!.set.reps)

        assertEquals(85.0 * (1 + 10 / 30.0), records.bestE1rm!!.value, 1e-9)
        assertEquals(2_000L, records.bestE1rm!!.sessionStartedAt)
        assertEquals(85.0, records.bestE1rm!!.set.weightKg, 1e-9)

        assertEquals(15.0, records.mostReps!!.value, 1e-9)
        assertEquals(3_000L, records.mostReps!!.sessionStartedAt)
        assertEquals(50.0, records.mostReps!!.set.weightKg, 1e-9)

        assertEquals(1650.0, records.bestSessionVolume!!.value, 1e-9)
        assertEquals(2_000L, records.bestSessionVolume!!.sessionStartedAt)
        assertEquals(2, records.bestSessionVolume!!.set.setOrder)
        assertEquals(80.0, records.bestSessionVolume!!.set.weightKg, 1e-9)
    }

    @Test fun `exerciseRecords picks earliest occurrence on ties even when unsorted`() {
        val rows = listOf(
            SetWithSessionTime(set(80.0, 10, sessionId = 2, order = 1), 3_000L),
            SetWithSessionTime(set(80.0, 10, sessionId = 1, order = 2), 1_000L),
            SetWithSessionTime(set(80.0, 10, sessionId = 1, order = 1), 1_000L),
        )

        val records = ExerciseRecords.from(rows)

        assertEquals(1_000L, records.maxWeight!!.sessionStartedAt)
        assertEquals(1, records.maxWeight!!.set.setOrder)
        assertEquals(1_000L, records.bestE1rm!!.sessionStartedAt)
        assertEquals(1, records.bestE1rm!!.set.setOrder)
        assertEquals(1_000L, records.mostReps!!.sessionStartedAt)
        assertEquals(1, records.mostReps!!.set.setOrder)
        // รอบ 1 volume = 1600, รอบ 2 volume = 800
        assertEquals(1600.0, records.bestSessionVolume!!.value, 1e-9)
        assertEquals(1_000L, records.bestSessionVolume!!.sessionStartedAt)
        assertEquals(1, records.bestSessionVolume!!.set.setOrder)

        // กรณี session volume เท่ากัน 2 รอบ เลือกรอบที่เกิดก่อน
        val equalVolRows = listOf(
            SetWithSessionTime(set(50.0, 10, sessionId = 2, order = 1), 2_000L),
            SetWithSessionTime(set(50.0, 10, sessionId = 1, order = 1), 1_000L),
        )
        val equalVol = ExerciseRecords.from(equalVolRows)
        assertEquals(1_000L, equalVol.bestSessionVolume!!.sessionStartedAt)
        assertEquals(1L, equalVol.bestSessionVolume!!.set.sessionId)
    }

    @Test fun `exerciseRecords leaves bestE1rm null when all sets exceed 12 reps`() {
        val rows = listOf(SetWithSessionTime(set(40.0, 15, sessionId = 1, order = 1), 1_000L))
        val records = ExerciseRecords.from(rows)

        assertNull(records.bestE1rm)
        assertEquals(40.0, records.maxWeight!!.value, 1e-9)
        assertEquals(15.0, records.mostReps!!.value, 1e-9)
        assertEquals(600.0, records.bestSessionVolume!!.value, 1e-9)
    }

    @Test fun `exerciseRecords breaks maxWeight ties by higher reps then earliest and mostReps ties by heavier weight then earliest`() {
        val rows = listOf(
            // maxWeight เสมอที่ 100 kg -> เลือก 100×8 (session 2) มากกว่า 100×5 (session 1) แต่ไม่ทับด้วย 100×8 ที่มาทีหลัง (session 3)
            SetWithSessionTime(set(100.0, 5, sessionId = 1, order = 1), 1_000L),
            SetWithSessionTime(set(100.0, 8, sessionId = 2, order = 1), 2_000L),
            SetWithSessionTime(set(100.0, 8, sessionId = 3, order = 1), 3_000L),
            // mostReps เสมอที่ 15 ครั้ง -> เลือก 60×15 (session 5) มากกว่า 50×15 (session 4) แต่ไม่ทับด้วย 60×15 ที่มาทีหลัง (session 6)
            SetWithSessionTime(set(50.0, 15, sessionId = 4, order = 1), 4_000L),
            SetWithSessionTime(set(60.0, 15, sessionId = 5, order = 1), 5_000L),
            SetWithSessionTime(set(60.0, 15, sessionId = 6, order = 1), 6_000L),
        )

        val records = ExerciseRecords.from(rows)

        assertEquals(100.0, records.maxWeight!!.value, 1e-9)
        assertEquals(8, records.maxWeight!!.set.reps)
        assertEquals(2_000L, records.maxWeight!!.sessionStartedAt)

        assertEquals(15.0, records.mostReps!!.value, 1e-9)
        assertEquals(60.0, records.mostReps!!.set.weightKg, 1e-9)
        assertEquals(5_000L, records.mostReps!!.sessionStartedAt)
    }

    // ---------- Format.compact ----------

    @Test fun `format compact shortens thousands cleanly`() {
        assertEquals("0", Format.compact(0.0))
        assertEquals("500", Format.compact(500.0))
        assertEquals("1k", Format.compact(1_000.0))
        assertEquals("2.5k", Format.compact(2_500.0))
        assertEquals("12k", Format.compact(12_000.0))
    }
}
