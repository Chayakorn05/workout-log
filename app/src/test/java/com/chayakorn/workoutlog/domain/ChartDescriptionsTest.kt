package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ChartDescriptionsTest {

    @Test fun `exerciseTrend returns empty for empty points and concise summary for single point`() {
        assertEquals("", ChartDescriptions.exerciseTrend(ExerciseMetric.E1RM, emptyList()))

        val single = listOf(TrendPoint(sessionStartedAt = 1_000L, value = 46.0, set = null, setCount = 3))
        assertEquals(
            "กราฟแนวโน้ม e1RM 1 รอบ ค่า 46 กิโลกรัม",
            ChartDescriptions.exerciseTrend(ExerciseMetric.E1RM, single),
        )
    }

    @Test fun `exerciseTrend formats e1RM, weight, and volume with start, latest, min, and max`() {
        val e1rmPoints = listOf(
            TrendPoint(1_000L, 46.0, null, 3),
            TrendPoint(2_000L, 60.0, null, 3),
            TrendPoint(3_000L, 72.24, null, 3),
        )
        assertEquals(
            "กราฟแนวโน้ม e1RM 3 รอบ เริ่ม 46 ล่าสุด 72.2 กิโลกรัม ต่ำสุด 46 สูงสุด 72.2",
            ChartDescriptions.exerciseTrend(ExerciseMetric.E1RM, e1rmPoints),
        )

        val weightPoints = listOf(
            TrendPoint(1_000L, 50.0, null, 3),
            TrendPoint(2_000L, 65.0, null, 3),
            TrendPoint(3_000L, 62.5, null, 3),
        )
        assertEquals(
            "กราฟแนวโน้ม น้ำหนัก 3 รอบ เริ่ม 50 ล่าสุด 62.5 กิโลกรัม ต่ำสุด 50 สูงสุด 65",
            ChartDescriptions.exerciseTrend(ExerciseMetric.WEIGHT, weightPoints),
        )

        val volumePoints = listOf(
            TrendPoint(1_000L, 900.0, null, 3),
            TrendPoint(2_000L, 1250.4, null, 3),
        )
        assertEquals(
            "กราฟแนวโน้ม Volume 2 รอบ เริ่ม 900 ล่าสุด 1,250 กิโลกรัม ต่ำสุด 900 สูงสุด 1,250",
            ChartDescriptions.exerciseTrend(ExerciseMetric.VOLUME, volumePoints),
        )
    }

    @Test fun `weeklyVolume and monthlyVolume format max and latest with commas`() {
        assertEquals("", ChartDescriptions.weeklyVolume(emptyList()))

        val weeks = listOf(
            WeekVolume(weekStartMillis = 1_000L, volumeKg = 38_000.0, sessions = 4),
            WeekVolume(weekStartMillis = 2_000L, volumeKg = 160.0, sessions = 1),
        )
        assertEquals(
            "กราฟแท่ง Volume รายสัปดาห์ 2 สัปดาห์ สูงสุด 38,000 กิโลกรัม ล่าสุด 160 (สัปดาห์นี้ยังไม่จบ)",
            ChartDescriptions.weeklyVolume(weeks),
        )

        val months = listOf(
            MonthVolume(month = YearMonth.of(2026, 1), volumeKg = 12_500.0, sessions = 8),
            MonthVolume(month = YearMonth.of(2026, 2), volumeKg = 24_000.0, sessions = 10),
        )
        assertEquals(
            "กราฟแท่ง Volume รายเดือน 2 เดือน สูงสุด 24,000 กิโลกรัม ล่าสุด 24,000 (เดือนนี้ยังไม่จบ)",
            ChartDescriptions.monthlyVolume(months),
        )
    }

    @Test fun `bodyWeightTrend formats empty, single, and multi-day series`() {
        assertEquals("", ChartDescriptions.bodyWeightTrend(emptyList()))

        val single = listOf(BodyWeightChartPoint(epochDay = 10L, weightKg = 72.4, movingAvgKg = 72.4))
        assertEquals(
            "กราฟแนวโน้มน้ำหนักตัว 1 วัน ค่า 72.4 กิโลกรัม",
            ChartDescriptions.bodyWeightTrend(single),
        )

        val multi = listOf(
            BodyWeightChartPoint(epochDay = 10L, weightKg = 74.0, movingAvgKg = 74.0),
            BodyWeightChartPoint(epochDay = 11L, weightKg = 71.8, movingAvgKg = 72.9),
            BodyWeightChartPoint(epochDay = 12L, weightKg = 72.5, movingAvgKg = 72.8),
        )
        assertEquals(
            "กราฟแนวโน้มน้ำหนักตัว 3 วัน เริ่ม 74 ล่าสุด 72.5 กิโลกรัม ต่ำสุด 71.8 สูงสุด 74",
            ChartDescriptions.bodyWeightTrend(multi),
        )
    }

    @Test fun `formatPaceThai and paceTrend read pace in Thai minutes and seconds per km`() {
        assertEquals("5 นาที 53 วินาทีต่อกิโลเมตร", ChartDescriptions.formatPaceThai(353))
        assertEquals("5 นาทีต่อกิโลเมตร", ChartDescriptions.formatPaceThai(300))
        assertEquals("45 วินาทีต่อกิโลเมตร", ChartDescriptions.formatPaceThai(45))

        assertEquals("", ChartDescriptions.paceTrend("วิ่ง", emptyList()))

        val single = listOf(PacePoint(startedAt = 1_000L, secondsPerKm = 353))
        assertEquals(
            "กราฟแนวโน้มเพซ วิ่ง 1 ครั้ง ค่า 5 นาที 53 วินาทีต่อกิโลเมตร",
            ChartDescriptions.paceTrend("วิ่ง", single),
        )

        val multi = listOf(
            PacePoint(startedAt = 1_000L, secondsPerKm = 390),
            PacePoint(startedAt = 2_000L, secondsPerKm = 345),
            PacePoint(startedAt = 3_000L, secondsPerKm = 353),
        )
        assertEquals(
            "กราฟแนวโน้มเพซ วิ่ง 3 ครั้ง เริ่ม 6 นาที 30 วินาที ล่าสุด 5 นาที 53 วินาทีต่อกิโลเมตร เร็วสุด 5 นาที 45 วินาที ช้าสุด 6 นาที 30 วินาที",
            ChartDescriptions.paceTrend("วิ่ง", multi),
        )

        val bikeSingle = listOf(PacePoint(startedAt = 1_000L, secondsPerKm = 180))
        assertEquals(
            "กราฟแนวโน้มความเร็ว จักรยาน 1 ครั้ง ค่า 20.0 กิโลเมตรต่อชั่วโมง",
            ChartDescriptions.paceTrend("จักรยาน", bikeSingle, useSpeed = true),
        )
        val bikeMulti = listOf(
            PacePoint(startedAt = 1_000L, secondsPerKm = 180),
            PacePoint(startedAt = 2_000L, secondsPerKm = 144),
        )
        assertEquals(
            "กราฟแนวโน้มความเร็ว จักรยาน 2 ครั้ง เริ่ม 20.0 ล่าสุด 25.0 กิโลเมตรต่อชั่วโมง เร็วสุด 25.0 ช้าสุด 20.0",
            ChartDescriptions.paceTrend("จักรยาน", bikeMulti, useSpeed = true),
        )
    }

    @Test fun `weeklyEnergy handles empty, zero, missingWeight, and latest active day with Thai day name`() {
        assertEquals("", ChartDescriptions.weeklyEnergy(emptyList()))

        val monday = LocalDate.of(2026, 12, 21).toEpochDay()
        val emptyDays = listOf(
            DayEnergy(epochDay = monday, strengthKcal = 0.0, cardioKcal = 0.0, missingWeight = false),
            DayEnergy(epochDay = monday + 1, strengthKcal = 0.0, cardioKcal = 0.0, missingWeight = false),
        )
        assertEquals(
            "กราฟแท่งพลังงานรายวัน 2 วัน ยังไม่มีข้อมูล",
            ChartDescriptions.weeklyEnergy(emptyDays),
        )

        val missingWeightDays = listOf(
            DayEnergy(epochDay = monday, strengthKcal = 0.0, cardioKcal = 0.0, missingWeight = true),
            DayEnergy(epochDay = monday + 1, strengthKcal = 0.0, cardioKcal = 0.0, missingWeight = false),
        )
        assertEquals(
            "กราฟแท่งพลังงานรายวัน 2 วัน มีการซ้อมแต่ยังไม่มีน้ำหนักตัว จึงประมาณแคลอรีไม่ได้",
            ChartDescriptions.weeklyEnergy(missingWeightDays),
        )

        val activeDays = listOf(
            DayEnergy(epochDay = monday, strengthKcal = 250.4, cardioKcal = 150.0, missingWeight = false),
            DayEnergy(epochDay = monday + 1, strengthKcal = 0.0, cardioKcal = 120.2, missingWeight = false),
            DayEnergy(epochDay = monday + 2, strengthKcal = 0.0, cardioKcal = 0.0, missingWeight = false),
            DayEnergy(epochDay = monday + 6, strengthKcal = 0.0, cardioKcal = 0.0, missingWeight = false),
        )
        assertEquals(
            "กราฟแท่งพลังงานรายวัน 4 วัน รวม 520 กิโลแคลอรี สูงสุด 400 ล่าสุดวันอังคาร 120",
            ChartDescriptions.weeklyEnergy(activeDays),
        )
    }

    @Test fun `cardioWeeklyMinutes handles empty, no goal, and with goal`() {
        assertEquals("", ChartDescriptions.cardioWeeklyMinutes(emptyList(), goalMinutes = 150))

        val weeks = listOf(
            CardioWeek(weekStartMillis = 1_000L, minutes = 180),
            CardioWeek(weekStartMillis = 2_000L, minutes = 95),
        )
        assertEquals(
            "กราฟแท่งนาทีคาร์ดิโอ 2 สัปดาห์ สูงสุด 180 นาที ล่าสุด 95 (สัปดาห์นี้ยังไม่จบ)",
            ChartDescriptions.cardioWeeklyMinutes(weeks, goalMinutes = 0),
        )
        assertEquals(
            "กราฟแท่งนาทีคาร์ดิโอ 2 สัปดาห์ สูงสุด 180 นาที ล่าสุด 95 เป้า 150 นาที (สัปดาห์นี้ยังไม่จบ)",
            ChartDescriptions.cardioWeeklyMinutes(weeks, goalMinutes = 150),
        )
    }

    @Test fun `exerciseTrend appends goal only for WEIGHT metric`() {
        val points = listOf(
            TrendPoint(1_000L, 50.0, null, 3),
            TrendPoint(2_000L, 62.5, null, 3),
        )
        assertEquals(
            "กราฟแนวโน้ม น้ำหนัก 2 รอบ เริ่ม 50 ล่าสุด 62.5 กิโลกรัม ต่ำสุด 50 สูงสุด 62.5 เป้า 70 กิโลกรัม",
            ChartDescriptions.exerciseTrend(ExerciseMetric.WEIGHT, points, goalWeightKg = 70.0),
        )
        assertEquals(
            "กราฟแนวโน้ม e1RM 2 รอบ เริ่ม 50 ล่าสุด 62.5 กิโลกรัม ต่ำสุด 50 สูงสุด 62.5",
            ChartDescriptions.exerciseTrend(ExerciseMetric.E1RM, points, goalWeightKg = 70.0),
        )
    }

    @Test fun `measurementTrend formats empty, single, and multi-day series`() {
        assertEquals("", ChartDescriptions.measurementTrend("รอบเอว", emptyList()))

        val single = listOf(TrendPoint(1_000L, 83.5, null, 1))
        assertEquals(
            "กราฟแนวโน้มรอบเอว 1 วัน ค่า 83.5 เซนติเมตร",
            ChartDescriptions.measurementTrend("รอบเอว", single),
        )

        val multi = listOf(
            TrendPoint(1_000L, 86.0, null, 1),
            TrendPoint(2_000L, 82.5, null, 1),
            TrendPoint(3_000L, 83.5, null, 1),
        )
        assertEquals(
            "กราฟแนวโน้มรอบเอว 3 วัน เริ่ม 86 ล่าสุด 83.5 เซนติเมตร ต่ำสุด 82.5 สูงสุด 86",
            ChartDescriptions.measurementTrend("รอบเอว", multi),
        )
    }
}
