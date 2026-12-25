package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkingSetRecordRow
import com.chayakorn.workoutlog.data.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class AnalyticsSummaryTest {

    private val bangkok: ZoneId = ZoneId.of("Asia/Bangkok")

    // พุธที่ 15 พ.ค. 2024 (สัปดาห์นี้คือ จ. 13 พ.ค. – อา. 19 พ.ค. 2024)
    // 12 สัปดาห์ล่าสุดเริ่ม จ. 26 ก.พ. 2024 · 12 สัปดาห์ก่อนหน้าเริ่ม จ. 4 ธ.ค. 2023
    private val now = millis(2024, 5, 15, 18, 0)

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 18, minute: Int = 0): Long =
        LocalDate.of(year, month, day).atTime(hour, minute).atZone(bangkok).toInstant().toEpochMilli()

    private fun session(id: Long, startedAt: Long, finished: Boolean = true) = WorkoutSession(
        id = id,
        routineId = 1L,
        startedAt = startedAt,
        endedAt = if (finished) startedAt + 3_600_000L else null,
    )

    private fun row(
        exerciseId: Long,
        sessionId: Long,
        sessionStartedAt: Long,
        weightKg: Double,
        reps: Int,
        setOrder: Int = 1,
        isWarmup: Boolean = false,
        exerciseName: String = "Exercise $exerciseId",
        sessionIsDeload: Boolean = false,
    ) = WorkingSetRecordRow(
        set = SetLog(
            id = sessionId * 100 + setOrder,
            sessionId = sessionId,
            exerciseId = exerciseId,
            setOrder = setOrder,
            isWarmup = isWarmup,
            weightKg = weightKg,
            reps = reps,
            loggedAt = sessionStartedAt + setOrder * 1_000L,
        ),
        exerciseName = exerciseName,
        sessionStartedAt = sessionStartedAt,
        sessionIsDeload = sessionIsDeload,
    )

    @Test fun `empty inputs return zero summary with null volume change`() {
        val summary = AnalyticsSummary.from(emptyList(), emptyList(), now, zone = bangkok)
        assertEquals(0, summary.sessions)
        assertEquals(0.0, summary.avgPerWeek, 1e-9)
        assertEquals(0.0, summary.volumeKg, 1e-9)
        assertNull(summary.volumeChangePercent)
        assertEquals(0, summary.prCount)
    }

    @Test fun `sessions and avgPerWeek count only finished sessions in last 12 weeks`() {
        val sessions = listOf(
            session(1L, millis(2024, 2, 25, 23, 59)), // ก่อน window (อาทิตย์ของสัปดาห์ -12)
            session(2L, millis(2024, 2, 26, 0, 0)),  // ต้น window (จันทร์ที่ 1 ของ 12 สัปดาห์)
            session(3L, millis(2024, 3, 15)),
            session(4L, millis(2024, 4, 1)),
            session(5L, millis(2024, 4, 20)),
            session(6L, millis(2024, 5, 10)),
            session(7L, millis(2024, 5, 15)),
            session(8L, millis(2024, 5, 16), finished = false), // ยังไม่จบ
        )
        val summary = AnalyticsSummary.from(emptyList(), sessions, now, zone = bangkok)
        assertEquals(6, summary.sessions)
        assertEquals(0.5, summary.avgPerWeek, 1e-9)
    }

    @Test fun `volumeChangePercent compares current 12 weeks against previous 12 weeks`() {
        val prevRows = listOf(
            row(1L, 1L, millis(2023, 12, 4, 0, 0), weightKg = 100.0, reps = 10), // 1,000 kg (ต้นช่วงก่อนหน้า)
            row(1L, 2L, millis(2024, 2, 1), weightKg = 100.0, reps = 10),        // 1,000 kg -> รวมก่อนหน้า 2,000 kg
            row(1L, 9L, millis(2023, 12, 3, 23, 59), weightKg = 500.0, reps = 10), // เก่าเกิน 24 สัปดาห์ ไม่นับ
        )
        val currentRows = listOf(
            row(1L, 3L, millis(2024, 3, 1), weightKg = 100.0, reps = 15), // 1,500 kg
            row(1L, 4L, millis(2024, 5, 1), weightKg = 100.0, reps = 10), // 1,000 kg -> รวม 2,500 kg (+25%)
        )
        val summary = AnalyticsSummary.from(prevRows + currentRows, emptyList(), now, zone = bangkok)
        assertEquals(2_500.0, summary.volumeKg, 1e-9)
        assertEquals(25.0, summary.volumeChangePercent!!, 1e-9)

        // กรณีลดลง: ปัจจุบัน 1,000 เทียบก่อนหน้า 2,000 -> -50%
        val decreased = AnalyticsSummary.from(
            prevRows + listOf(row(1L, 4L, millis(2024, 5, 1), weightKg = 100.0, reps = 10)),
            emptyList(),
            now,
            zone = bangkok,
        )
        assertEquals(-50.0, decreased.volumeChangePercent!!, 1e-9)
    }

    @Test fun `volumeChangePercent is null when previous 12 weeks have no volume`() {
        val rows = listOf(
            row(1L, 1L, millis(2023, 12, 1), weightKg = 100.0, reps = 10), // เก่าเกินช่วงก่อนหน้า
            row(1L, 2L, millis(2024, 5, 1), weightKg = 80.0, reps = 10),
        )
        val summary = AnalyticsSummary.from(rows, emptyList(), now, zone = bangkok)
        assertEquals(800.0, summary.volumeKg, 1e-9)
        assertNull(summary.volumeChangePercent)
    }

    @Test fun `prCount excludes first session and ties, and counts at most one PR per exercise per session`() {
        val rows = listOf(
            // ท่า 1: รอบแรก (ก่อน window) 60×10 (e1RM 80) -> ไม่นับ PR
            row(1L, 10L, millis(2024, 1, 10), weightKg = 60.0, reps = 10, setOrder = 1),
            row(1L, 10L, millis(2024, 1, 10), weightKg = 65.0, reps = 10, setOrder = 2), // ยังอยู่ในรอบแรก
            // ท่า 1: รอบที่ 2 (ใน window) ทำลาย 2 เซ็ตติดกัน -> นับเพียง 1 PR และฐานอัปเดตเป็น 75×10
            row(1L, 11L, millis(2024, 3, 5), weightKg = 70.0, reps = 10, setOrder = 1),
            row(1L, 11L, millis(2024, 3, 5), weightKg = 75.0, reps = 10, setOrder = 2),
            // ท่า 1: รอบที่ 3 (ใน window) เท่าเดิม (tie) -> ไม่นับ
            row(1L, 12L, millis(2024, 3, 12), weightKg = 75.0, reps = 10, setOrder = 1),

            // ท่า 2: รอบแรก (ใน window) -> ไม่นับ PR แม้เพิ่มน้ำหนักในเซ็ตหลัง
            row(2L, 11L, millis(2024, 3, 5), weightKg = 80.0, reps = 5, setOrder = 3),
            row(2L, 11L, millis(2024, 3, 5), weightKg = 90.0, reps = 5, setOrder = 4),
            // ท่า 2: รอบที่ 2 (ใน window, รอบเดียวกับท่า 1 ก็ได้ถ้านับแยกท่า) -> นับ 1 PR
            row(2L, 13L, millis(2024, 4, 1), weightKg = 95.0, reps = 5, setOrder = 1),
            // ท่า 1 ในรอบ 13 ก็ทำลายอีก -> นับ 1 PR (รวม 2 PR ในรอบ 13 จาก 2 ท่า)
            row(1L, 13L, millis(2024, 4, 1), weightKg = 80.0, reps = 10, setOrder = 2),
        )
        val summary = AnalyticsSummary.from(rows, emptyList(), now, zone = bangkok)
        // ท่า 1 (รอบ 11, รอบ 13) = 2, ท่า 2 (รอบ 13) = 1 -> รวม 3 PR
        assertEquals(3, summary.prCount)
    }

    @Test fun `warmup sets are excluded from volume and PR counting`() {
        val rows = listOf(
            // รอบ 1: warm-up หนัก 100×5 ไม่ถูกนับเป็นฐาน; working 60×10 เป็นฐานจริง
            row(1L, 1L, millis(2024, 3, 1), weightKg = 100.0, reps = 5, setOrder = 1, isWarmup = true),
            row(1L, 1L, millis(2024, 3, 1), weightKg = 60.0, reps = 10, setOrder = 2, isWarmup = false),
            // รอบ 2: warm-up หนัก 120×5 ไม่นับ PR; working 65×10 ชนะ 60×10 -> นับ 1 PR
            row(1L, 2L, millis(2024, 4, 1), weightKg = 120.0, reps = 5, setOrder = 1, isWarmup = true),
            row(1L, 2L, millis(2024, 4, 1), weightKg = 65.0, reps = 10, setOrder = 2, isWarmup = false),
            // ช่วงก่อนหน้ามีแต่ warm-up -> ไม่นับเป็น volume ของช่วงก่อนหน้า (ต้องได้ null)
            row(1L, 99L, millis(2024, 1, 15), weightKg = 100.0, reps = 10, setOrder = 1, isWarmup = true),
        )
        val summary = AnalyticsSummary.from(rows, emptyList(), now, zone = bangkok)
        assertEquals(60.0 * 10 + 65.0 * 10, summary.volumeKg, 1e-9)
        assertNull(summary.volumeChangePercent)
        assertEquals(1, summary.prCount)
    }

    @Test fun `deload sessions are included in volume but excluded from PR count`() {
        val rows = listOf(
            // deload ก่อนรอบปกติ -> ไม่นับเป็นรอบแรกของท่า และไม่นับ PR
            row(1L, 1L, millis(2024, 3, 1), weightKg = 40.0, reps = 10, sessionIsDeload = true),
            // รอบปกติแรก -> เป็นฐานเท่านั้น
            row(1L, 2L, millis(2024, 3, 8), weightKg = 60.0, reps = 10),
            // deload ที่หนักกว่า -> ไม่นับ PR แต่ยังนับเข้า volume
            row(1L, 3L, millis(2024, 3, 15), weightKg = 80.0, reps = 10, sessionIsDeload = true),
        )
        val summary = AnalyticsSummary.from(rows, emptyList(), now, zone = bangkok)
        assertEquals(40.0 * 10 + 60.0 * 10 + 80.0 * 10, summary.volumeKg, 1e-9)
        assertEquals(0, summary.prCount)
    }

    @Test fun `volumeChangePercent is null when earliest working set starts after first week of previous window`() {
        // prevWindowStart = จ. 4 ธ.ค. 2023, prevWindowStart + 1 สัปดาห์ = จ. 11 ธ.ค. 2023 00:00
        val partialPrev = listOf(
            row(1L, 1L, millis(2023, 12, 11, 0, 0), weightKg = 100.0, reps = 10), // เริ่มหลังสัปดาห์แรกพอดี -> null
            row(1L, 2L, millis(2024, 4, 1), weightKg = 100.0, reps = 15),
        )
        assertNull(AnalyticsSummary.from(partialPrev, emptyList(), now, zone = bangkok).volumeChangePercent)

        // เติมข้อมูลในสัปดาห์แรกของช่วงก่อนหน้า (อา. 10 ธ.ค. 2023 23:59) -> เทียบได้
        val fullPrev = listOf(
            row(1L, 1L, millis(2023, 12, 10, 23, 59), weightKg = 100.0, reps = 10),
            row(1L, 2L, millis(2024, 4, 1), weightKg = 100.0, reps = 15),
        )
        assertEquals(50.0, AnalyticsSummary.from(fullPrev, emptyList(), now, zone = bangkok).volumeChangePercent!!, 1e-9)
    }

    @Test fun `all range spans from first session week to current week and returns null volumeChangePercent`() {
        // สัปดาห์แรก จ. 15 เม.ย. 2024 ถึงสัปดาห์นี้ จ. 13 พ.ค. 2024 = 5 สัปดาห์, ซ้อม 5 รอบ -> 1.0/สัปดาห์
        val sessions = listOf(
            session(1L, millis(2024, 4, 17)),
            session(2L, millis(2024, 4, 24)),
            session(3L, millis(2024, 5, 1)),
            session(4L, millis(2024, 5, 8)),
            session(5L, millis(2024, 5, 15)),
        )
        val rows = listOf(
            row(1L, 1L, millis(2024, 4, 17), weightKg = 10.0, reps = 15),
            row(1L, 2L, millis(2024, 4, 24), weightKg = 10.0, reps = 17), // REPS PR
            row(1L, 3L, millis(2024, 5, 1), weightKg = 12.5, reps = 15),  // WEIGHT PR
        )
        val summary = AnalyticsSummary.from(rows, sessions, now, weeks = null, zone = bangkok)
        assertEquals(5, summary.sessions)
        assertEquals(1.0, summary.avgPerWeek, 1e-9)
        assertEquals(10.0 * 15 + 10.0 * 17 + 12.5 * 15, summary.volumeKg, 1e-9)
        assertNull(summary.volumeChangePercent)
        assertEquals(2, summary.prCount)
    }
}
