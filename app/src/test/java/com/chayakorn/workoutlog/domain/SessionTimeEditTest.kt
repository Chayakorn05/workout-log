package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class SessionTimeEditTest {

    private val bangkok: ZoneId = ZoneId.of("Asia/Bangkok")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0, nano: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute, second, nano)
            .atZone(bangkok)
            .toInstant()
            .toEpochMilli()

    @Test
    fun `unchanged hours and minutes preserve exact millis including over 24h session`() {
        val origStart = millis(2026, 12, 22, 10, 0, 12, 345_000_000)
        val origEnd = millis(2026, 12, 23, 14, 0, 56, 789_000_000) // ยาวเกิน 24 ชม.
        val now = millis(2026, 12, 23, 15, 0)

        val result = SessionTimeEdit.evaluate(
            originalStartedAt = origStart,
            originalEndedAt = origEnd,
            startHour = 10,
            startMinute = 0,
            endHour = 14,
            endMinute = 0,
            nowMillis = now,
            zone = bangkok,
        )

        assertNull(result.error)
        assertEquals(origStart, result.startedAt)
        assertEquals(origEnd, result.endedAt)
        assertTrue(result.isNextDay)
    }

    @Test
    fun `end time earlier than start time wraps to next day`() {
        val origStart = millis(2026, 12, 22, 23, 10)
        val origEnd = millis(2026, 12, 22, 23, 50)
        val now = millis(2026, 12, 23, 10, 0)

        val result = SessionTimeEdit.evaluate(
            originalStartedAt = origStart,
            originalEndedAt = origEnd,
            startHour = 23,
            startMinute = 10,
            endHour = 0,
            endMinute = 25,
            nowMillis = now,
            zone = bangkok,
        )

        assertNull(result.error)
        assertTrue(result.isNextDay)
        assertEquals(origStart, result.startedAt)
        assertEquals(millis(2026, 12, 23, 0, 25), result.endedAt)
        assertEquals(75L * 60_000L, result.durationMillis)
    }

    @Test
    fun `equal start and end time produces error`() {
        val origStart = millis(2026, 12, 23, 18, 0)
        val origEnd = millis(2026, 12, 23, 19, 0)
        val now = millis(2026, 12, 23, 20, 0)

        val result = SessionTimeEdit.evaluate(
            originalStartedAt = origStart,
            originalEndedAt = origEnd,
            startHour = 18,
            startMinute = 30,
            endHour = 18,
            endMinute = 30,
            nowMillis = now,
            zone = bangkok,
        )

        assertEquals(SessionTimeEdit.ERROR_END_BEFORE_OR_EQUAL_START, result.error)
    }

    @Test
    fun `end time in future produces error`() {
        val origStart = millis(2026, 12, 23, 18, 0)
        val origEnd = millis(2026, 12, 23, 18, 45)
        val now = millis(2026, 12, 23, 19, 0)

        val result = SessionTimeEdit.evaluate(
            originalStartedAt = origStart,
            originalEndedAt = origEnd,
            startHour = 18,
            startMinute = 0,
            endHour = 19,
            endMinute = 5,
            nowMillis = now,
            zone = bangkok,
        )

        assertEquals(SessionTimeEdit.ERROR_END_IN_FUTURE, result.error)
    }

    @Test
    fun `exactEndMillis preserves exact set timestamp even within same minute`() {
        val origStart = millis(2026, 12, 23, 18, 0, 10)
        val origEnd = millis(2026, 12, 23, 19, 0, 0)
        val lastSet = millis(2026, 12, 23, 18, 0, 45, 500_000_000)
        val now = millis(2026, 12, 23, 20, 0)

        val result = SessionTimeEdit.evaluate(
            originalStartedAt = origStart,
            originalEndedAt = origEnd,
            startHour = 18,
            startMinute = 0,
            endHour = 18,
            endMinute = 0,
            exactEndMillis = lastSet,
            nowMillis = now,
            zone = bangkok,
        )

        assertNull(result.error)
        assertFalse(result.isNextDay)
        assertEquals(origStart, result.startedAt)
        assertEquals(lastSet, result.endedAt)
    }

    @Test
    fun `untouched session spanning exactly 24 hours keeps its original times`() {
        val utc = java.time.ZoneId.of("UTC")
        val start = 1_800_000_000_000L
        val end = start + 24 * 3_600_000L
        val at = java.time.Instant.ofEpochMilli(start).atZone(utc)

        val result = SessionTimeEdit.evaluate(
            start, end, at.hour, at.minute, at.hour, at.minute, nowMillis = end + 1, zone = utc,
        )

        assertNull(result.error)
        assertEquals(start, result.startedAt)
        assertEquals(end, result.endedAt)
    }

    @Test
    fun `lastSetWithin excludes sets logged outside original session window`() {
        val startedAt = 10_000L
        val endedAt = 50_000L
        val addedDaysLater = 90_000_000L

        assertEquals(
            45_000L,
            SessionTimeEdit.lastSetWithin(
                startedAt = startedAt,
                endedAt = endedAt,
                loggedAts = listOf(5_000L, 10_000L, 45_000L, addedDaysLater),
            ),
        )
        assertEquals(
            50_000L,
            SessionTimeEdit.lastSetWithin(
                startedAt = startedAt,
                endedAt = endedAt,
                loggedAts = listOf(50_000L, addedDaysLater),
            ),
        )
        assertNull(
            SessionTimeEdit.lastSetWithin(
                startedAt = startedAt,
                endedAt = endedAt,
                loggedAts = listOf(9_999L, 50_001L, addedDaysLater),
            ),
        )
        assertNull(SessionTimeEdit.lastSetWithin(startedAt, endedAt, emptyList()))
    }
}
