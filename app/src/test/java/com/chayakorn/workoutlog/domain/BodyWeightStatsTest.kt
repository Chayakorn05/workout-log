package com.chayakorn.workoutlog.domain

import com.chayakorn.workoutlog.data.BodyWeightLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyWeightStatsTest {

    private fun entry(epochDay: Long, weightKg: Double) =
        BodyWeightLog(epochDay = epochDay, weightKg = weightKg, loggedAt = epochDay * 86_400_000L)

    @Test
    fun `movingAverage uses 7 calendar days inclusive by epochDay not entry count`() {
        // วันที่ 10 มีเพียงวันที่ 4 และ 10 ในช่วง [4..10], วันที่ 1 อยู่นอกช่วง
        val logs = listOf(
            entry(10L, 71.0),
            entry(1L, 80.0),
            entry(4L, 73.0),
        )
        val result = BodyWeightStats.movingAverage(logs, windowDays = 7)
        assertEquals(listOf(1L, 4L, 10L), result.map { it.epochDay })
        assertEquals(80.0, result[0].averageKg, 1e-9)
        assertEquals((80.0 + 73.0) / 2.0, result[1].averageKg, 1e-9)
        assertEquals((73.0 + 71.0) / 2.0, result[2].averageKg, 1e-9)
    }

    @Test
    fun `movingAverage returns empty for empty input and single point for single log`() {
        assertTrue(BodyWeightStats.movingAverage(emptyList()).isEmpty())
        val single = BodyWeightStats.movingAverage(listOf(entry(100L, 70.5)))
        assertEquals(1, single.size)
        assertEquals(70.5, single.single().averageKg, 1e-9)
    }

    @Test
    fun `weeklyChange returns current 7-day average minus previous 7-day average`() {
        val today = 20_020L
        // ช่วง 7 วันก่อนหน้า [today-13 .. today-7] = [20007 .. 20013] -> เฉลี่ย 73.0
        // ช่วง 7 วันล่าสุด [today-6 .. today] = [20014 .. 20020] -> เฉลี่ย 72.2
        val logs = listOf(
            entry(today - 20L, 90.0), // นอกช่วง 14 วัน
            entry(today - 13L, 73.5),
            entry(today - 8L, 72.5),
            entry(today - 6L, 72.4),
            entry(today, 72.0),
        )
        val change = BodyWeightStats.weeklyChange(logs, today)
        assertEquals(72.2 - 73.0, change!!, 1e-9)
    }

    @Test
    fun `weeklyChange returns null when either window has no data`() {
        val today = 20_020L
        assertNull(BodyWeightStats.weeklyChange(listOf(entry(today, 72.0)), today))
        assertNull(BodyWeightStats.weeklyChange(listOf(entry(today - 10L, 72.0)), today))
        assertNull(BodyWeightStats.weeklyChange(emptyList(), today))
    }

    @Test
    fun `remainingToGoal returns goal minus latest or null when no goal`() {
        assertNull(BodyWeightStats.remainingToGoal(72.4, null))
        assertEquals(-2.4, BodyWeightStats.remainingToGoal(72.4, 70.0)!!, 1e-9)
        assertEquals(2.0, BodyWeightStats.remainingToGoal(68.0, 70.0)!!, 1e-9)
        assertEquals(0.0, BodyWeightStats.remainingToGoal(70.0, 70.0)!!, 1e-9)
    }

    @Test
    fun `isMovingTowardGoal checks direction toward goal`() {
        // เป้าต่ำกว่าปัจจุบัน -> ลดน้ำหนักถือว่าเข้าเป้า
        assertTrue(BodyWeightStats.isMovingTowardGoal(-0.4, latestKg = 72.4, goalKg = 70.0))
        assertFalse(BodyWeightStats.isMovingTowardGoal(0.4, latestKg = 72.4, goalKg = 70.0))
        // เป้าสูงกว่าปัจจุบัน -> เพิ่มน้ำหนักถือว่าเข้าเป้า
        assertTrue(BodyWeightStats.isMovingTowardGoal(0.3, latestKg = 68.0, goalKg = 70.0))
        assertFalse(BodyWeightStats.isMovingTowardGoal(-0.3, latestKg = 68.0, goalKg = 70.0))
        // ไม่มีเป้า หรือ 0
        assertFalse(BodyWeightStats.isMovingTowardGoal(-0.4, latestKg = 72.4, goalKg = null))
        assertFalse(BodyWeightStats.isMovingTowardGoal(-0.02, latestKg = 72.4, goalKg = 70.0))
    }

    @Test
    fun `filterRange filters inclusive N days and returns all sorted when days is null`() {
        val today = 100L
        val logs = listOf(
            entry(100L, 71.0),
            entry(60L, 73.0),
            entry(71L, 72.0), // 100 - 29 = 71 -> อยู่ในช่วง 30 วัน
            entry(70L, 72.5), // อยู่นอกช่วง 30 วัน
        )
        assertEquals(listOf(71L, 100L), BodyWeightStats.filterRange(logs, today, 30).map { it.epochDay })
        assertEquals(listOf(60L, 70L, 71L, 100L), BodyWeightStats.filterRange(logs, today, 90).map { it.epochDay })
        assertEquals(listOf(60L, 70L, 71L, 100L), BodyWeightStats.filterRange(logs, today, null).map { it.epochDay })
    }

    @Test
    fun `BodyWeightInput validates range and single decimal with dot or comma`() {
        assertEquals(72.4, BodyWeightInput.validate("72.4").first!!, 1e-9)
        assertEquals(72.4, BodyWeightInput.validate("72,4").first!!, 1e-9)
        assertEquals(20.0, BodyWeightInput.validate("20").first!!, 1e-9)
        assertEquals(400.0, BodyWeightInput.validate("400.0").first!!, 1e-9)

        assertNull(BodyWeightInput.validate("").first)
        assertNull(BodyWeightInput.validate("19.9").first)
        assertNull(BodyWeightInput.validate("400.1").first)
        assertNull(BodyWeightInput.validate("72.45").first)
        assertNull(BodyWeightInput.validate("72.").first)
    }
}
