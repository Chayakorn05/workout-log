package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.BodyWeightLog
import com.chayakorn.workoutlog.data.CardioIntensity
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.CardioType
import com.chayakorn.workoutlog.data.SessionSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class EnergyTest {

    private val bangkok = ZoneId.of("Asia/Bangkok")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        LocalDate.of(year, month, day).atTime(hour, minute).atZone(bangkok).toInstant().toEpochMilli()

    private fun day(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).toEpochDay()

    @Test
    fun `met table matches 2024 Compendium and estimated values`() {
        assertEquals(3.5, Energy.WEIGHT_TRAINING_MET, 1e-9)

        assertEquals(4.8, Energy.met(CardioType.TREADMILL, CardioIntensity.LIGHT), 1e-9)
        assertEquals(6.5, Energy.met(CardioType.TREADMILL, CardioIntensity.MODERATE), 1e-9)
        assertEquals(9.3, Energy.met(CardioType.TREADMILL, CardioIntensity.HARD), 1e-9)

        assertEquals(3.0, Energy.met(CardioType.WALK, CardioIntensity.LIGHT), 1e-9)
        assertEquals(3.8, Energy.met(CardioType.WALK, CardioIntensity.MODERATE), 1e-9)
        assertEquals(4.8, Energy.met(CardioType.WALK, CardioIntensity.HARD), 1e-9)

        assertEquals(6.5, Energy.met(CardioType.RUN, CardioIntensity.LIGHT), 1e-9)
        assertEquals(8.5, Energy.met(CardioType.RUN, CardioIntensity.MODERATE), 1e-9)
        assertEquals(10.5, Energy.met(CardioType.RUN, CardioIntensity.HARD), 1e-9)

        assertEquals(4.0, Energy.met(CardioType.BIKE, CardioIntensity.LIGHT), 1e-9)
        assertEquals(6.0, Energy.met(CardioType.BIKE, CardioIntensity.MODERATE), 1e-9)
        assertEquals(8.0, Energy.met(CardioType.BIKE, CardioIntensity.HARD), 1e-9)

        assertEquals(4.0, Energy.met(CardioType.ELLIPTICAL, CardioIntensity.LIGHT), 1e-9)
        assertEquals(5.0, Energy.met(CardioType.ELLIPTICAL, CardioIntensity.MODERATE), 1e-9)
        assertEquals(9.0, Energy.met(CardioType.ELLIPTICAL, CardioIntensity.HARD), 1e-9)

        assertEquals(4.0, Energy.met(CardioType.ROWING, CardioIntensity.LIGHT), 1e-9)
        assertEquals(5.0, Energy.met(CardioType.ROWING, CardioIntensity.MODERATE), 1e-9)
        assertEquals(7.5, Energy.met(CardioType.ROWING, CardioIntensity.HARD), 1e-9)

        assertEquals(7.0, Energy.met(CardioType.STAIRS, CardioIntensity.LIGHT), 1e-9)
        assertEquals(8.0, Energy.met(CardioType.STAIRS, CardioIntensity.MODERATE), 1e-9)
        assertEquals(9.3, Energy.met(CardioType.STAIRS, CardioIntensity.HARD), 1e-9)

        assertEquals(4.0, Energy.met(CardioType.OTHER, CardioIntensity.LIGHT), 1e-9)
        assertEquals(5.0, Energy.met(CardioType.OTHER, CardioIntensity.MODERATE), 1e-9)
        assertEquals(7.3, Energy.met(CardioType.OTHER, CardioIntensity.HARD), 1e-9)
    }

    @Test
    fun `netKcal subtracts resting 1 MET and clamps non-positive values`() {
        // (3.5 - 1) * 70 * 1 ชม. = 175
        assertEquals(175.0, Energy.netKcal(3.5, 70.0, 3_600_000L), 1e-9)
        // (6.0 - 1) * 80 * 0.5 ชม. = 200
        assertEquals(200.0, Energy.netKcal(6.0, 80.0, 1_800_000L), 1e-9)
        assertEquals(0.0, Energy.netKcal(0.8, 70.0, 3_600_000L), 1e-9)
        assertEquals(0.0, Energy.netKcal(5.0, 70.0, 0L), 1e-9)
        assertEquals(0.0, Energy.netKcal(5.0, 70.0, -60_000L), 1e-9)
    }

    @Test
    fun `cardioKcal prefers machineKcal and returns null without weight when machineKcal absent`() {
        val withMachine = CardioLog(
            type = CardioType.TREADMILL,
            startedAt = 1_000L,
            durationSeconds = 1_800,
            intensity = CardioIntensity.MODERATE,
            machineKcal = 320,
        )
        assertEquals(320.0, Energy.cardioKcal(withMachine, weightKg = null)!!, 1e-9)
        assertEquals(320.0, Energy.cardioKcal(withMachine, weightKg = 70.0)!!, 1e-9)

        val calculated = withMachine.copy(machineKcal = null)
        assertNull(Energy.cardioKcal(calculated, weightKg = null))
        // TREADMILL MODERATE = 6.5 -> (6.5 - 1) * 70 * 0.5 = 192.5
        assertEquals(192.5, Energy.cardioKcal(calculated, weightKg = 70.0)!!, 1e-9)
    }

    @Test
    fun `sessionDurationMillis caps tail at 10 minutes after last set and never returns negative`() {
        val normal = SessionSpan(
            sessionId = 1,
            startedAt = 0L,
            endedAt = 45 * 60_000L,
            lastSetAt = 42 * 60_000L,
        )
        assertEquals(45 * 60_000L, Energy.sessionDurationMillis(normal))

        // ลืมกด Finish ทิ้งไว้ 5 ชั่วโมง -> ตัดที่ lastSetAt + 10 นาที = 50 นาที
        val forgotFinish = SessionSpan(
            sessionId = 2,
            startedAt = 0L,
            endedAt = 300 * 60_000L,
            lastSetAt = 40 * 60_000L,
        )
        assertEquals(50 * 60_000L, Energy.sessionDurationMillis(forgotFinish))

        // ไม่มีเซ็ต -> ใช้ endedAt - startedAt
        val noSets = SessionSpan(
            sessionId = 3,
            startedAt = 10_000L,
            endedAt = 70_000L,
            lastSetAt = null,
        )
        assertEquals(60_000L, Energy.sessionDurationMillis(noSets))

        // endedAt < startedAt -> ไม่ติดลบ
        val inverted = SessionSpan(
            sessionId = 4,
            startedAt = 100_000L,
            endedAt = 50_000L,
            lastSetAt = null,
        )
        assertEquals(0L, Energy.sessionDurationMillis(inverted))
    }

    @Test
    fun `weightOn returns latest weight on or before epochDay`() {
        val logs = listOf(
            BodyWeightLog(epochDay = 105, weightKg = 71.0, loggedAt = 1L),
            BodyWeightLog(epochDay = 100, weightKg = 72.5, loggedAt = 1L),
            BodyWeightLog(epochDay = 102, weightKg = 72.0, loggedAt = 1L),
        )
        assertNull(Energy.weightOn(99, logs))
        assertEquals(72.5, Energy.weightOn(100, logs)!!, 1e-9)
        assertEquals(72.5, Energy.weightOn(101, logs)!!, 1e-9)
        assertEquals(72.0, Energy.weightOn(102, logs)!!, 1e-9)
        assertEquals(72.0, Energy.weightOn(104, logs)!!, 1e-9)
        assertEquals(71.0, Energy.weightOn(105, logs)!!, 1e-9)
        assertEquals(71.0, Energy.weightOn(200, logs)!!, 1e-9)
    }

    @Test
    fun `bmr uses Mifflin-St Jeor and returns null if any field is missing`() {
        // ชาย 70 kg, 175 cm, อายุ 30 -> 700 + 1093.75 - 150 + 5 = 1648.75
        assertEquals(1648.75, Energy.bmr(70.0, 175, 1996, Sex.MALE, 2026)!!, 1e-9)
        // หญิง 60 kg, 165 cm, อายุ 30 -> 600 + 1031.25 - 150 - 161 = 1320.25
        assertEquals(1320.25, Energy.bmr(60.0, 165, 1996, Sex.FEMALE, 2026)!!, 1e-9)

        assertNull(Energy.bmr(null, 175, 1996, Sex.MALE, 2026))
        assertNull(Energy.bmr(70.0, null, 1996, Sex.MALE, 2026))
        assertNull(Energy.bmr(70.0, 175, null, Sex.MALE, 2026))
        assertNull(Energy.bmr(70.0, 175, 1996, null, 2026))
    }

    @Test
    fun `daily returns full range oldest to newest and tracks missingWeight accurately`() {
        val d1 = day(2026, 6, 1) // ยังไม่มีน้ำหนักตัว
        val d2 = day(2026, 6, 2) // ยังไม่มีน้ำหนักตัว แต่คาร์ดิโอมี machineKcal
        val d3 = day(2026, 6, 3) // เริ่มมีน้ำหนักตัว 80 kg
        val d4 = day(2026, 6, 4) // ไม่มีกิจกรรม

        val spans = listOf(
            // d1: เวท 1 ชม. ไม่มีน้ำหนัก -> missingWeight = true
            SessionSpan(1, millis(2026, 6, 1, 18, 0), millis(2026, 6, 1, 19, 0), millis(2026, 6, 1, 18, 55)),
            // d3: เวท 1 ชม. น้ำหนัก 80 kg -> (3.5 - 1) * 80 * 1 = 200 kcal
            SessionSpan(2, millis(2026, 6, 3, 23, 30), millis(2026, 6, 4, 0, 30), millis(2026, 6, 4, 0, 25)),
        )
        val cardio = listOf(
            // d2: machineKcal = 250 ไม่ต้องใช้น้ำหนัก -> missingWeight = false
            CardioLog(
                id = 1,
                type = CardioType.BIKE,
                startedAt = millis(2026, 6, 2, 7, 0),
                durationSeconds = 1_800,
                intensity = CardioIntensity.MODERATE,
                machineKcal = 250,
            ),
            // d3: RUN MODERATE (MET 8.5) 30 นาที น้ำหนัก 80 kg -> (8.5 - 1) * 80 * 0.5 = 300 kcal
            CardioLog(
                id = 2,
                type = CardioType.RUN,
                startedAt = millis(2026, 6, 3, 7, 0),
                durationSeconds = 1_800,
                intensity = CardioIntensity.MODERATE,
            ),
        )
        val weights = listOf(BodyWeightLog(epochDay = d3, weightKg = 80.0, loggedAt = 1L))

        val days = Energy.daily(spans, cardio, weights, d1, d4, bangkok)
        assertEquals(listOf(d1, d2, d3, d4), days.map { it.epochDay })

        // d1: คำนวณไม่ได้เพราะไม่มีน้ำหนัก
        assertEquals(0.0, days[0].strengthKcal, 1e-9)
        assertEquals(0.0, days[0].cardioKcal, 1e-9)
        assertTrue(days[0].missingWeight)

        // d2: ใช้ machineKcal ได้โดยไม่ต้องมีน้ำหนัก
        assertEquals(0.0, days[1].strengthKcal, 1e-9)
        assertEquals(250.0, days[1].cardioKcal, 1e-9)
        assertEquals(250.0, days[1].totalKcal, 1e-9)
        assertFalse(days[1].missingWeight)

        // d3: นับตามเวลาเริ่ม (เวทเริ่ม 23:30 จึงอยู่ d3) รวม 200 + 300 = 500
        assertEquals(200.0, days[2].strengthKcal, 1e-9)
        assertEquals(300.0, days[2].cardioKcal, 1e-9)
        assertEquals(500.0, days[2].totalKcal, 1e-9)
        assertFalse(days[2].missingWeight)

        // d4: ไม่มีกิจกรรม
        assertEquals(0.0, days[3].totalKcal, 1e-9)
        assertFalse(days[3].missingWeight)

        assertTrue(Energy.daily(spans, cardio, weights, d4, d1, bangkok).isEmpty())
    }
}
