package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkingSetRecordRow
import com.chayakorn.workoutlog.data.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DeloadAdvisorTest {

    private val bangkok: ZoneId = ZoneId.of("Asia/Bangkok")

    // พุธที่ 15 พ.ค. 2024 (สัปดาห์ปัจจุบันเริ่ม จ. 13 พ.ค. 2024)
    // w1 = จ. 6 พ.ค., w2 = จ. 29 เม.ย., baseline = w3..w6 (จ. 1 เม.ย. – อา. 28 เม.ย.)
    private val nowDate = LocalDate.of(2024, 5, 15)
    private val nowMillis = millis(nowDate)
    private val todayEpochDay = nowDate.toEpochDay()
    private val currentMonday = LocalDate.of(2024, 5, 13)

    private fun millis(date: LocalDate, hour: Int = 18): Long =
        date.atTime(hour, 0).atZone(bangkok).toInstant().toEpochMilli()

    /** คืนวันที่ในสัปดาห์ย้อนหลัง: weekOffset=1 คือสัปดาห์ล่าสุดที่จบแล้ว (w1), 2 คือ w2, 3..6 คือ baseline */
    private fun weekMillis(weekOffset: Long, dayOffset: Long = 0L): Long =
        millis(currentMonday.minusWeeks(weekOffset).plusDays(dayOffset))

    private fun session(
        id: Long,
        startedAt: Long,
        routineId: Long? = 1L,
        isDeload: Boolean = false,
        finished: Boolean = true,
    ) = WorkoutSession(
        id = id,
        routineId = routineId,
        startedAt = startedAt,
        endedAt = if (finished) startedAt + 3_600_000L else null,
        isDeload = isDeload,
    )

    private fun row(
        exerciseId: Long,
        exerciseName: String,
        sessionId: Long,
        sessionStartedAt: Long,
        weightKg: Double,
        reps: Int,
        rir: Double? = 2.0,
        setOrder: Int = 1,
        isWarmup: Boolean = false,
        sessionIsDeload: Boolean = false,
    ) = WorkingSetRecordRow(
        set = SetLog(
            id = sessionId * 1000 + exerciseId * 10 + setOrder,
            sessionId = sessionId,
            exerciseId = exerciseId,
            setOrder = setOrder,
            isWarmup = isWarmup,
            weightKg = weightKg,
            reps = reps,
            rir = rir,
            loggedAt = sessionStartedAt + setOrder * 1_000L,
        ),
        exerciseName = exerciseName,
        sessionStartedAt = sessionStartedAt,
        sessionIsDeload = sessionIsDeload,
    )

    private fun sixCompletedWeeksSessions(startId: Long = 1L): List<WorkoutSession> =
        (1L..6L).map { w -> session(id = startId + w - 1L, startedAt = weekMillis(w)) }

    @Test fun `strength signal fires when at least 3 stalled and at least 50 percent eligible`() {
        val sessions = sixCompletedWeeksSessions()
        val rows = buildList {
            // 4 ท่าที่มีข้อมูลครบทั้ง baseline (w3..w6), w2, w1: 3 ท่าไม่ขึ้น (75%) -> ต้องเตือน
            listOf(1L to "RDL", 2L to "Leg Press", 3L to "Bench Press").forEach { (exId, name) ->
                add(row(exId, name, 4L, weekMillis(4), weightKg = 100.0, reps = 8)) // baseline
                add(row(exId, name, 2L, weekMillis(2), weightKg = 100.0, reps = 8)) // w2 เท่าเดิม
                add(row(exId, name, 1L, weekMillis(1), weightKg = 95.0, reps = 8))  // w1 ตก
            }
            // ท่าที่ 4 ขึ้นจาก baseline
            add(row(4L, "Row", 4L, weekMillis(4), weightKg = 60.0, reps = 8))
            add(row(4L, "Row", 2L, weekMillis(2), weightKg = 62.5, reps = 8))
            add(row(4L, "Row", 1L, weekMillis(1), weightKg = 65.0, reps = 8))
        }

        val advice = DeloadAdvisor.advise(rows, emptyMap(), sessions, nowMillis = nowMillis, zone = bangkok)
        assertTrue(advice.shouldDeload)
        assertNotNull(advice.strengthSignal)
        assertEquals(3, advice.strengthSignal!!.stalledCount)
        assertEquals(4, advice.strengthSignal!!.eligibleCount)
        assertEquals(listOf("RDL", "Leg Press", "Bench Press"), advice.strengthSignal!!.exampleExerciseNames)
        assertNull(advice.fatigueSignal)
        assertEquals(
            listOf("e1RM ไม่ขึ้น 2 สัปดาห์ใน 3 จาก 4 ท่า (เช่น RDL, Leg Press, Bench Press)"),
            advice.reasons(),
        )
    }

    @Test fun `strength signal does not fire when fewer than 3 exercises stalled even if 100 percent`() {
        val sessions = sixCompletedWeeksSessions()
        val rows = listOf(1L to "RDL", 2L to "Bench").flatMap { (exId, name) ->
            listOf(
                row(exId, name, 4L, weekMillis(4), 100.0, 8),
                row(exId, name, 2L, weekMillis(2), 95.0, 8),
                row(exId, name, 1L, weekMillis(1), 95.0, 8),
            )
        }

        val advice = DeloadAdvisor.advise(rows, emptyMap(), sessions, nowMillis = nowMillis, zone = bangkok)
        assertFalse(advice.shouldDeload)
        assertNull(advice.strengthSignal)
    }

    @Test fun `strength signal does not fire when 3 stalled but below 50 percent eligible`() {
        val sessions = sixCompletedWeeksSessions()
        val rows = buildList {
            // 3 ท่าตก
            (1L..3L).forEach { exId ->
                add(row(exId, "Stalled $exId", 4L, weekMillis(4), 100.0, 8))
                add(row(exId, "Stalled $exId", 2L, weekMillis(2), 95.0, 8))
                add(row(exId, "Stalled $exId", 1L, weekMillis(1), 95.0, 8))
            }
            // 4 ท่าขึ้น (3/7 < 50%)
            (4L..7L).forEach { exId ->
                add(row(exId, "Growing $exId", 4L, weekMillis(4), 100.0, 8))
                add(row(exId, "Growing $exId", 2L, weekMillis(2), 105.0, 8))
                add(row(exId, "Growing $exId", 1L, weekMillis(1), 107.5, 8))
            }
        }

        val advice = DeloadAdvisor.advise(rows, emptyMap(), sessions, nowMillis = nowMillis, zone = bangkok)
        assertFalse(advice.shouldDeload)
        assertNull(advice.strengthSignal)
    }

    @Test fun `fatigue signal fires when each of last 2 weeks has at least 8 rated sets and 40 percent harder`() {
        val sessions = sixCompletedWeeksSessions()
        val targetRir = mapOf((1L to 1L) to 2.0)
        // w2: 5/10 harder (50%), w1: 4/8 harder (50%), ที่เหลือ null ไม่นับรวมในตัวหาร
        val rows = buildList {
            repeat(5) { i -> add(row(1L, "Squat", 2L, weekMillis(2), 100.0, 6, rir = 1.0, setOrder = i + 1)) }
            repeat(5) { i -> add(row(1L, "Squat", 2L, weekMillis(2), 100.0, 6, rir = 2.0, setOrder = i + 6)) }
            repeat(3) { i -> add(row(1L, "Squat", 2L, weekMillis(2), 100.0, 6, rir = null, setOrder = i + 11)) }

            repeat(4) { i -> add(row(1L, "Squat", 1L, weekMillis(1), 100.0, 6, rir = 0.0, setOrder = i + 1)) }
            repeat(4) { i -> add(row(1L, "Squat", 1L, weekMillis(1), 100.0, 6, rir = 3.0, setOrder = i + 5)) }
        }

        val advice = DeloadAdvisor.advise(rows, targetRir, sessions, nowMillis = nowMillis, zone = bangkok)
        assertTrue(advice.shouldDeload)
        assertEquals(FatigueSignal(previousWeekPercent = 50, latestWeekPercent = 50), advice.fatigueSignal)
        assertEquals(listOf("เซ็ตหนักกว่า RIR เป้า 50% และ 50% ใน 2 สัปดาห์ล่าสุด"), advice.reasons())
    }

    @Test fun `fatigue signal does not fire when only 1 week meets threshold or fewer than 8 rated sets`() {
        val sessions = sixCompletedWeeksSessions()
        val targetRir = mapOf((1L to 1L) to 2.0)

        // กรณี 1: ผ่านแค่สัปดาห์เดียว (w1 ผ่าน, w2 ต่ำกว่า 40%)
        val oneWeekOnly = buildList {
            repeat(3) { i -> add(row(1L, "Squat", 2L, weekMillis(2), 100.0, 6, rir = 1.0, setOrder = i + 1)) }
            repeat(7) { i -> add(row(1L, "Squat", 2L, weekMillis(2), 100.0, 6, rir = 2.0, setOrder = i + 4)) } // 30%
            repeat(8) { i -> add(row(1L, "Squat", 1L, weekMillis(1), 100.0, 6, rir = 1.0, setOrder = i + 1)) } // 100%
        }
        assertFalse(DeloadAdvisor.advise(oneWeekOnly, targetRir, sessions, nowMillis = nowMillis, zone = bangkok).shouldDeload)

        // กรณี 2: หนัก 100% แต่มีแค่ 7 เซ็ตที่มีค่า RIR ใน w1
        val under8Sets = buildList {
            repeat(8) { i -> add(row(1L, "Squat", 2L, weekMillis(2), 100.0, 6, rir = 0.0, setOrder = i + 1)) }
            repeat(7) { i -> add(row(1L, "Squat", 1L, weekMillis(1), 100.0, 6, rir = 0.0, setOrder = i + 1)) }
            add(row(1L, "Squat", 1L, weekMillis(1), 100.0, 6, rir = null, setOrder = 8)) // ไม่ระบุ RIR ไม่นับ
        }
        assertFalse(DeloadAdvisor.advise(under8Sets, targetRir, sessions, nowMillis = nowMillis, zone = bangkok).shouldDeload)
    }

    @Test fun `fatigue signal uses rir at most 0_5 fallback when target RIR missing`() {
        val sessions = sixCompletedWeeksSessions() // routineId=1L แต่ map ว่าง -> fallback <= 0.5
        val rows = buildList {
            listOf(2L, 1L).forEach { w ->
                repeat(4) { i -> add(row(1L, "Squat", w, weekMillis(w), 100.0, 6, rir = 0.5, setOrder = i + 1)) } // harder (<= 0.5)
                repeat(4) { i -> add(row(1L, "Squat", w, weekMillis(w), 100.0, 6, rir = 1.0, setOrder = i + 5)) } // not harder
            }
        }
        val advice = DeloadAdvisor.advise(rows, emptyMap(), sessions, nowMillis = nowMillis, zone = bangkok)
        assertTrue(advice.shouldDeload)
        assertEquals(FatigueSignal(50, 50), advice.fatigueSignal)
    }

    @Test fun `deload sessions are ignored for strength and fatigue signals`() {
        val sessions = sixCompletedWeeksSessions() + listOf(
            // รอบ deload เก่ากว่า 28 วัน (เช่น w5, จ. 8 เม.ย. = 37 วันก่อน) เพื่อไม่ให้ติด guard 28 วัน
            session(id = 99L, startedAt = weekMillis(5, 1L), isDeload = true),
        )
        val targetRir = mapOf((1L to 1L) to 2.0)
        // ถ้าเอา deload rows มานับด้วยจะทำให้ท่า 1 ขึ้น/หรือ w1 มี >=8 เซ็ต แต่เมื่อตัด deload ออกแล้วต้องไม่ fire
        val rows = buildList {
            // รอบปกติใน w1 มีแค่ 5 เซ็ต (ไม่ถึง 8), อีก 5 เซ็ตมาจากรอบ deload ใน w1 (ต้องถูกเมิน)
            repeat(8) { i -> add(row(1L, "Squat", 2L, weekMillis(2), 100.0, 6, rir = 0.0, setOrder = i + 1)) }
            repeat(5) { i -> add(row(1L, "Squat", 1L, weekMillis(1), 100.0, 6, rir = 0.0, setOrder = i + 1)) }
            repeat(5) { i ->
                add(row(1L, "Squat", 99L, weekMillis(1), 60.0, 6, rir = 0.0, setOrder = i + 1, sessionIsDeload = true))
            }
        }
        val advice = DeloadAdvisor.advise(rows, targetRir, sessions, nowMillis = nowMillis, zone = bangkok)
        assertFalse(advice.shouldDeload)
    }

    @Test fun `current incomplete week is ignored for signals and history count`() {
        // มีแค่ 5 สัปดาห์ที่จบแล้ว + สัปดาห์ปัจจุบัน (w0) -> ประวัติยังไม่ถึง 6 สัปดาห์ที่จบแล้ว
        val sessionsFivePlusCurrent = (1L..5L).map { w -> session(w, weekMillis(w)) } +
            session(100L, weekMillis(0L))
        val targetRir = mapOf((1L to 1L) to 2.0)
        val rows = buildList {
            repeat(8) { i -> add(row(1L, "Squat", 2L, weekMillis(2), 100.0, 6, rir = 0.0, setOrder = i + 1)) }
            repeat(8) { i -> add(row(1L, "Squat", 1L, weekMillis(1), 100.0, 6, rir = 0.0, setOrder = i + 1)) }
            repeat(8) { i -> add(row(1L, "Squat", 100L, weekMillis(0), 100.0, 6, rir = 0.0, setOrder = i + 1)) }
        }
        assertFalse(
            DeloadAdvisor.advise(rows, targetRir, sessionsFivePlusCurrent, nowMillis = nowMillis, zone = bangkok).shouldDeload
        )

        // มี 6 สัปดาห์ที่จบแล้ว, w1 ไม่เข้าเกณฑ์ แต่สัปดาห์ปัจจุบัน (w0) หนักมาก -> ต้องยังเมิน w0
        val sixPlusCurrent = sixCompletedWeeksSessions() + session(100L, weekMillis(0L))
        val rowsWithBadCurrent = buildList {
            repeat(8) { i -> add(row(1L, "Squat", 2L, weekMillis(2), 100.0, 6, rir = 0.0, setOrder = i + 1)) }
            repeat(8) { i -> add(row(1L, "Squat", 1L, weekMillis(1), 100.0, 6, rir = 2.0, setOrder = i + 1)) } // 0% harder
            repeat(8) { i -> add(row(1L, "Squat", 100L, weekMillis(0), 100.0, 6, rir = 0.0, setOrder = i + 1)) }
        }
        assertFalse(
            DeloadAdvisor.advise(rowsWithBadCurrent, targetRir, sixPlusCurrent, nowMillis = nowMillis, zone = bangkok).shouldDeload
        )
    }

    @Test fun `guards block for recent deload, snooze, and active deload`() {
        val sessions = sixCompletedWeeksSessions()
        val targetRir = mapOf((1L to 1L) to 2.0)
        val triggeringRows = buildList {
            listOf(2L, 1L).forEach { w ->
                repeat(8) { i -> add(row(1L, "Squat", w, weekMillis(w), 100.0, 6, rir = 0.0, setOrder = i + 1)) }
            }
        }

        // Baseline: ไม่มี guard ขวาง -> แนะนำ
        assertTrue(DeloadAdvisor.advise(triggeringRows, targetRir, sessions, nowMillis = nowMillis, zone = bangkok).shouldDeload)

        // Active deload (เริ่ม 3 วันก่อน)
        assertFalse(
            DeloadAdvisor.advise(
                triggeringRows, targetRir, sessions,
                deloadStartEpochDay = todayEpochDay - 3L,
                nowMillis = nowMillis, zone = bangkok,
            ).shouldDeload
        )

        // Snooze ยังไม่หมดอายุ (วันนี้ < snoozeUntil)
        assertFalse(
            DeloadAdvisor.advise(
                triggeringRows, targetRir, sessions,
                deloadSnoozeUntilEpochDay = todayEpochDay + 1L,
                nowMillis = nowMillis, zone = bangkok,
            ).shouldDeload
        )
        // วันครบ snooze พอดี (today == snoozeUntil) -> แนะนำได้
        assertTrue(
            DeloadAdvisor.advise(
                triggeringRows, targetRir, sessions,
                deloadSnoozeUntilEpochDay = todayEpochDay,
                nowMillis = nowMillis, zone = bangkok,
            ).shouldDeload
        )

        // เคยเริ่ม deload ใน 28 วันล่าสุด (20 วันก่อน)
        assertFalse(
            DeloadAdvisor.advise(
                triggeringRows, targetRir, sessions,
                deloadStartEpochDay = todayEpochDay - 20L,
                nowMillis = nowMillis, zone = bangkok,
            ).shouldDeload
        )
        // เคยมี deload session ใน 28 วันล่าสุด (10 วันก่อน)
        val sessionsWithRecentDeload = sessions + session(200L, millis(nowDate.minusDays(10)), isDeload = true)
        assertFalse(
            DeloadAdvisor.advise(
                triggeringRows, targetRir, sessionsWithRecentDeload,
                nowMillis = nowMillis, zone = bangkok,
            ).shouldDeload
        )
    }

    @Test fun `deloadWeight rounds down to multiple of increment with fallback and floor`() {
        assertNull(DeloadAdvisor.deloadWeight(null, 2.5))
        assertEquals(60.0, DeloadAdvisor.deloadWeight(100.0, 2.5)!!, 1e-9)
        assertEquals(37.5, DeloadAdvisor.deloadWeight(62.5, 2.5)!!, 1e-9)
        // 65 * 0.6 = 39 -> ปัดลงเป็นทวีคูณของ 5 = 35
        assertEquals(35.0, DeloadAdvisor.deloadWeight(65.0, 5.0)!!, 1e-9)
        // ต่ำกว่า increment -> ใช้ increment แทน
        assertEquals(2.5, DeloadAdvisor.deloadWeight(2.5, 2.5)!!, 1e-9)
        // increment ไม่ถูกต้อง -> fallback 2.5 (80 * 0.6 = 48 -> 47.5)
        assertEquals(47.5, DeloadAdvisor.deloadWeight(80.0, 0.0)!!, 1e-9)
    }

    @Test fun `deloadSets halves target sets rounded up with minimum 1`() {
        assertEquals(1, DeloadAdvisor.deloadSets(0))
        assertEquals(1, DeloadAdvisor.deloadSets(1))
        assertEquals(1, DeloadAdvisor.deloadSets(2))
        assertEquals(2, DeloadAdvisor.deloadSets(3))
        assertEquals(2, DeloadAdvisor.deloadSets(4))
        assertEquals(3, DeloadAdvisor.deloadSets(5))
    }
}
