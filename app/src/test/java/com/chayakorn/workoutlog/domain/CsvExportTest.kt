package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.BodyMeasurement
import com.chayakorn.workoutlog.data.BodyWeightLog
import com.chayakorn.workoutlog.data.CardioIntensity
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.CardioType
import com.chayakorn.workoutlog.data.Exercise
import com.chayakorn.workoutlog.data.MeasurementType
import com.chayakorn.workoutlog.data.MuscleGroup
import com.chayakorn.workoutlog.data.Routine
import com.chayakorn.workoutlog.data.SetLog
import com.chayakorn.workoutlog.data.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class CsvExportTest {

    @Test fun `escapeField quotes commas quotes newlines and sanitizes formulas`() {
        assertEquals("plain", CsvExport.escapeField("plain", isUserText = true))
        assertEquals("\"a,b\"", CsvExport.escapeField("a,b", isUserText = true))
        assertEquals("\"say \"\"hi\"\"\"", CsvExport.escapeField("say \"hi\"", isUserText = true))
        assertEquals("\"line1\nline2\"", CsvExport.escapeField("line1\nline2", isUserText = true))
        assertEquals("'=SUM(A1)", CsvExport.escapeField("=SUM(A1)", isUserText = true))
        assertEquals("'+10", CsvExport.escapeField("+10", isUserText = true))
        assertEquals("'-5", CsvExport.escapeField("-5", isUserText = true))
        assertEquals("'@cmd", CsvExport.escapeField("@cmd", isUserText = true))
        assertEquals("'\ttab", CsvExport.escapeField("\ttab", isUserText = true))
        assertEquals("\"'\rret\"", CsvExport.escapeField("\rret", isUserText = true))
    }

    @Test fun `formatNumber uses Arabic digits dot decimal and trims trailing zeros even in Thai locale`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("th-TH-u-nu-thai"))
            assertEquals("1000", CsvExport.formatNumber(1000.0))
            assertEquals("62.5", CsvExport.formatNumber(62.50))
            assertEquals("61.26", CsvExport.formatNumber(61.256))
            assertEquals("0", CsvExport.formatNumber(-0.0))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test fun `encodeSets writes BOM CRLF handles warmup RIR 3+ deload order and timezone`() {
        val zone = ZoneId.of("Asia/Bangkok")
        val started = ZonedDateTime.of(2026, 3, 15, 7, 30, 0, 0, zone).toInstant().toEpochMilli()
        val unfinished = WorkoutSession(id = 99, routineId = 1, startedAt = started + 1000, endedAt = null)
        val finished = WorkoutSession(
            id = 1,
            routineId = 1,
            startedAt = started,
            endedAt = started + 3_600_000,
            notes = "=note, session",
            isDeload = true,
        )
        val routines = listOf(Routine(id = 1, name = "Upper A"))
        val exercises = listOf(
            Exercise(id = 10, name = "Bench Press", targetMuscle = "Chest", primaryGroup = MuscleGroup.CHEST, defaultIncrementKg = 2.5, defaultRestSeconds = 120),
            Exercise(id = 20, name = "Row", targetMuscle = "Back", primaryGroup = MuscleGroup.BACK, defaultIncrementKg = 2.5, defaultRestSeconds = 90),
        )
        val setLogs = listOf(
            // ท่า Row เล่นก่อน (loggedAt 100) แม้ id มากกว่า Bench (loggedAt 200)
            SetLog(id = 1, sessionId = 1, exerciseId = 20, setOrder = 1, isWarmup = true, weightKg = 40.0, reps = 10, rir = null, note = "", loggedAt = 100),
            SetLog(id = 2, sessionId = 1, exerciseId = 20, setOrder = 2, isWarmup = false, weightKg = 60.0, reps = 10, rir = 3.0, note = "good", loggedAt = 150),
            SetLog(id = 3, sessionId = 1, exerciseId = 10, setOrder = 1, isWarmup = false, weightKg = 80.0, reps = 5, rir = 1.5, note = "", loggedAt = 200),
            // เซ็ตของรอบที่ยังไม่จบต้องไม่ถูกส่งออก
            SetLog(id = 4, sessionId = 99, exerciseId = 10, setOrder = 1, isWarmup = false, weightKg = 50.0, reps = 5, rir = 2.0, loggedAt = 300),
        )

        val (csv, count) = CsvExport.encodeSets(listOf(unfinished, finished), setLogs, exercises, routines, zone)
        assertEquals(3, count)
        assertTrue(csv.startsWith(CsvExport.UTF8_BOM))
        assertTrue(csv.endsWith("\r\n"))

        val lines = csv.removePrefix(CsvExport.UTF8_BOM).trimEnd('\r', '\n').split("\r\n")
        assertEquals(4, lines.size)
        assertTrue(lines[1].startsWith("2026-03-15,07:30,Upper A,Row,Back,1,ใช่,40,10,,,,ใช่,,\"'=note, session\""))
        assertTrue(lines[2].startsWith("2026-03-15,07:30,Upper A,Row,Back,2,,60,10,3+,600,80,ใช่,good,\"'=note, session\""))
        assertTrue(lines[3].startsWith("2026-03-15,07:30,Upper A,Bench Press,Chest,1,,80,5,1.5,400,93.33,ใช่,,\"'=note, session\""))
    }

    @Test fun `encodeCardio calculates kcal from body weight and sorts ascending`() {
        val zone = ZoneId.of("UTC")
        val t1 = ZonedDateTime.of(2026, 5, 1, 6, 0, 0, 0, zone).toInstant().toEpochMilli()
        val t2 = t1 + 86_400_000L
        val day1 = LocalDate.of(2026, 5, 1).toEpochDay()
        val weights = listOf(BodyWeightLog(epochDay = day1, weightKg = 70.0))
        val cardio = listOf(
            CardioLog(id = 2, type = CardioType.RUN, startedAt = t2, durationSeconds = 1800, intensity = CardioIntensity.MODERATE, machineKcal = 250, note = "fast"),
            CardioLog(id = 1, type = CardioType.WALK, startedAt = t1, durationSeconds = 3600, intensity = CardioIntensity.LIGHT, distanceKm = 4.5, avgHeartRate = 110),
        )
        val (csv, count) = CsvExport.encodeCardio(cardio, weights, zone)
        assertEquals(2, count)
        val lines = csv.removePrefix(CsvExport.UTF8_BOM).trimEnd('\r', '\n').split("\r\n")
        // เดินเบา 3.0 MET -> net 2.0 * 70 * 1 hr = 140 kcal
        assertEquals("2026-05-01,06:00,เดิน,60,เบา,4.5,110,140,", lines[1])
        assertEquals("2026-05-02,06:00,วิ่ง,30,ปานกลาง,,,250,fast", lines[2])
    }

    @Test fun `encodeBody combines weights and measurements sorted by date`() {
        val d1 = LocalDate.of(2026, 1, 10).toEpochDay()
        val d2 = LocalDate.of(2026, 1, 11).toEpochDay()
        val (csv, count) = CsvExport.encodeBody(
            bodyWeights = listOf(BodyWeightLog(epochDay = d2, weightKg = 71.25)),
            measurements = listOf(BodyMeasurement(type = MeasurementType.WAIST, epochDay = d1, valueCm = 80.5)),
        )
        assertEquals(2, count)
        val lines = csv.removePrefix(CsvExport.UTF8_BOM).trimEnd('\r', '\n').split("\r\n")
        assertEquals("วันที่,รายการ,ค่า,หน่วย", lines[0])
        assertEquals("2026-01-10,รอบเอว,80.5,cm", lines[1])
        assertEquals("2026-01-11,น้ำหนักตัว,71.25,kg", lines[2])
    }
}
