package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.CardioIntensity
import com.chayakorn.workoutlog.data.CardioLog
import com.chayakorn.workoutlog.data.CardioType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CardioStatsTest {

    private val bangkok = ZoneId.of("Asia/Bangkok")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 8, minute: Int = 0): Long =
        LocalDate.of(year, month, day).atTime(hour, minute).atZone(bangkok).toInstant().toEpochMilli()

    private fun cardio(
        startedAt: Long,
        durationSeconds: Int,
        distanceKm: Double? = null,
    ) = CardioLog(
        type = CardioType.RUN,
        startedAt = startedAt,
        durationSeconds = durationSeconds,
        intensity = CardioIntensity.MODERATE,
        distanceKm = distanceKm,
    )

    @Test
    fun `totalMinutes floors sum of seconds instead of flooring each entry`() {
        assertEquals(0, CardioStats.totalMinutes(emptyList()))
        assertEquals(0, CardioStats.totalMinutes(listOf(cardio(0L, 59))))
        // 90s + 90s = 180s -> 3 นาที (ไม่ใช่ 1 + 1 = 2)
        val logs = listOf(cardio(1_000L, 90), cardio(2_000L, 90), cardio(3_000L, 59))
        assertEquals(3, CardioStats.totalMinutes(logs))
    }

    @Test
    fun `weekMinutes sums Monday to Sunday in given zone`() {
        // 2026-06-08 = วันจันทร์, 2026-06-14 = วันอาทิตย์
        val now = millis(2026, 6, 10, 12, 0) // วันพุธ
        val logs = listOf(
            cardio(millis(2026, 6, 7, 23, 59), 1_800),  // อาทิตย์ก่อนหน้า -> ไม่นับ
            cardio(millis(2026, 6, 8, 0, 0), 1_230),    // จันทร์ 00:00 -> นับ (20.5 นาที)
            cardio(millis(2026, 6, 14, 23, 59), 630),   // อาทิตย์ 23:59 -> นับ (10.5 นาที)
            cardio(millis(2026, 6, 15, 0, 0), 1_800),   // จันทร์ถัดไป 00:00 -> ไม่นับ
        )
        // รวม 1230 + 630 = 1860 วินาที = 31 นาที
        assertEquals(31, CardioStats.weekMinutes(logs, now, bangkok))
    }

    @Test
    fun `weeklyMinutes returns requested weeks oldest to newest including empty weeks`() {
        // สัปดาห์ปัจจุบันเริ่ม จันทร์ 2026-06-15
        val now = millis(2026, 6, 17, 15, 0)
        val w0 = millis(2026, 5, 25, 0, 0)
        val w1 = millis(2026, 6, 1, 0, 0)
        val w2 = millis(2026, 6, 8, 0, 0)
        val w3 = millis(2026, 6, 15, 0, 0)

        val logs = listOf(
            cardio(millis(2026, 5, 20, 9, 0), 3_600), // เก่ากว่า 4 สัปดาห์
            cardio(millis(2026, 5, 26, 7, 0), 1_800), // w0 = 30 นาที
            cardio(millis(2026, 6, 9, 7, 0), 900),    // w2 = 15 นาที
            cardio(millis(2026, 6, 10, 7, 0), 900),   // w2 + 15 = 30 นาที
            cardio(millis(2026, 6, 16, 7, 0), 2_400), // w3 = 40 นาที
        )

        val result = CardioStats.weeklyMinutes(logs, weeks = 4, nowMillis = now, zone = bangkok)
        assertEquals(
            listOf(
                CardioWeek(w0, 30),
                CardioWeek(w1, 0),
                CardioWeek(w2, 30),
                CardioWeek(w3, 40),
            ),
            result,
        )
        assertTrue(CardioStats.weeklyMinutes(logs, weeks = 0, nowMillis = now, zone = bangkok).isEmpty())
    }

    @Test
    fun `paceSecondsPerKm returns null when distance is null or non-positive`() {
        assertNull(CardioStats.paceSecondsPerKm(cardio(0L, 1_500, distanceKm = null)))
        assertNull(CardioStats.paceSecondsPerKm(cardio(0L, 1_500, distanceKm = 0.0)))
        assertNull(CardioStats.paceSecondsPerKm(cardio(0L, 1_500, distanceKm = -2.0)))
        assertEquals(300, CardioStats.paceSecondsPerKm(cardio(0L, 1_500, distanceKm = 5.0)))
        assertEquals(360, CardioStats.paceSecondsPerKm(cardio(0L, 1_800, distanceKm = 5.0)))
    }

    @Test
    fun `paceTrend groups by type, filters valid distance logs, and sorts chronologically`() {
        val t1 = millis(2026, 6, 1)
        val t2 = millis(2026, 6, 5)
        val t3 = millis(2026, 6, 10)
        val logs = listOf(
            CardioLog(id = 1L, type = CardioType.RUN, startedAt = t3, durationSeconds = 1_500, intensity = CardioIntensity.HARD, distanceKm = 5.0),
            CardioLog(id = 2L, type = CardioType.RUN, startedAt = t1, durationSeconds = 1_800, intensity = CardioIntensity.MODERATE, distanceKm = 5.0),
            CardioLog(id = 3L, type = CardioType.RUN, startedAt = t2, durationSeconds = 1_200, intensity = CardioIntensity.LIGHT, distanceKm = null),
            CardioLog(id = 4L, type = CardioType.WALK, startedAt = t2, durationSeconds = 1_800, intensity = CardioIntensity.LIGHT, distanceKm = 3.0),
            CardioLog(id = 5L, type = CardioType.BIKE, startedAt = t2, durationSeconds = 1_800, intensity = CardioIntensity.MODERATE, distanceKm = 0.0),
        )

        val trends = CardioStats.paceTrend(logs)
        assertEquals(listOf(CardioType.WALK, CardioType.RUN), trends.keys.toList())
        assertEquals(
            listOf(PacePoint(t1, 360), PacePoint(t3, 300)),
            trends[CardioType.RUN],
        )
        assertEquals(
            listOf(PacePoint(t2, 600)),
            trends[CardioType.WALK],
        )
        assertTrue(CardioStats.paceTrend(emptyList()).isEmpty())
    }

    @Test
    fun `speedKmh usesSpeed and paceOrSpeedText format BIKE as speed and others as pace`() {
        val bike = CardioLog(
            type = CardioType.BIKE,
            startedAt = 0L,
            durationSeconds = 3_600,
            intensity = CardioIntensity.MODERATE,
            distanceKm = 24.5,
        )
        val bikeNoDistance = bike.copy(distanceKm = null)
        val bikeZeroDuration = bike.copy(durationSeconds = 0)
        val run = CardioLog(
            type = CardioType.RUN,
            startedAt = 0L,
            durationSeconds = 1_650,
            intensity = CardioIntensity.MODERATE,
            distanceKm = 5.0,
        )

        assertTrue(CardioStats.usesSpeed(CardioType.BIKE))
        assertFalse(CardioStats.usesSpeed(CardioType.RUN))
        assertFalse(CardioStats.usesSpeed(CardioType.WALK))

        assertEquals(24.5, CardioStats.speedKmh(bike)!!, 1e-6)
        assertNull(CardioStats.speedKmh(bikeNoDistance))
        assertNull(CardioStats.speedKmh(bikeZeroDuration))
        assertNull(CardioStats.speedKmh(bike.copy(distanceKm = -1.0)))
        assertNull(CardioStats.speedKmh(bike.copy(distanceKm = Double.NaN)))

        assertEquals("24.5 km/h", CardioStats.paceOrSpeedText(bike))
        assertNull(CardioStats.paceOrSpeedText(bikeNoDistance))
        assertEquals("5:30 /km", CardioStats.paceOrSpeedText(run))
    }

    @Test
    fun `paceTrend keeps exact bike speed so chart matches history text`() {
        // 9.93 กม. ใน 20 นาที = 29.79 km/h แต่เพซปัดเป็น 121 วินาที (29.75 km/h)
        val log = CardioLog(
            id = 1L, type = CardioType.BIKE, startedAt = millis(2026, 6, 1), durationSeconds = 1_200,
            intensity = CardioIntensity.MODERATE, distanceKm = 9.93,
        )
        val point = CardioStats.paceTrend(listOf(log)).getValue(CardioType.BIKE).single()
        assertEquals(29.79, point.speedKmh, 1e-6)
        assertEquals("29.8 km/h", CardioStats.paceOrSpeedText(log))
    }
}
