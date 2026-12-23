package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class BackupReminderTest {

    private val bangkok: ZoneId = ZoneId.of("Asia/Bangkok")
    private val today = LocalDate.of(2026, 12, 23)
    private val todayEpochDay = today.toEpochDay()

    private fun millis(date: LocalDate, hour: Int = 12, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(bangkok).toInstant().toEpochMilli()

    @Test
    fun `snooze suppresses all reminder kinds until snoozeUntilEpochDay`() {
        val now = millis(today, 15, 0)
        assertNull(
            BackupReminder.evaluate(
                lastBackupAt = millis(today.minusDays(30)),
                autoFailed = true,
                sessionEndedAt = listOf(millis(today.minusDays(1))),
                otherLoggedAt = emptyList(),
                snoozeUntilEpochDay = todayEpochDay + 1L,
                nowMillis = now,
                zone = bangkok,
            )
        )

        val afterSnooze = BackupReminder.evaluate(
            lastBackupAt = millis(today.minusDays(30)),
            autoFailed = false,
            sessionEndedAt = listOf(millis(today.minusDays(1))),
            otherLoggedAt = emptyList(),
            snoozeUntilEpochDay = todayEpochDay,
            nowMillis = now,
            zone = bangkok,
        )
        assertNotNull(afterSnooze)
        assertEquals(BackupReminderKind.STALE, afterSnooze!!.kind)
    }

    @Test
    fun `autoFailed triggers immediately even when backup is recent and no new data`() {
        val now = millis(today, 15, 0)
        val result = BackupReminder.evaluate(
            lastBackupAt = now - 60_000L,
            autoFailed = true,
            sessionEndedAt = emptyList(),
            otherLoggedAt = emptyList(),
            snoozeUntilEpochDay = null,
            nowMillis = now,
            zone = bangkok,
        )
        assertEquals(
            BackupReminderInfo(
                kind = BackupReminderKind.AUTO_FAILED,
                days = 0,
                unsavedSessions = 0,
                unsavedOther = 0,
            ),
            result,
        )
    }

    @Test
    fun `stale reminder respects 13 vs 14 calendar day boundary`() {
        // สำรอง 10 ธ.ค. 00:01 และตรวจ 23 ธ.ค. 23:59 -> ต่างกัน 13 วันปฏิทิน ยังไม่เตือน
        val backup13 = millis(today.minusDays(13), 0, 1)
        val now13 = millis(today, 23, 59)
        assertNull(
            BackupReminder.evaluate(
                lastBackupAt = backup13,
                autoFailed = false,
                sessionEndedAt = listOf(backup13 + 60_000L),
                otherLoggedAt = emptyList(),
                snoozeUntilEpochDay = null,
                nowMillis = now13,
                zone = bangkok,
            )
        )

        // สำรอง 9 ธ.ค. 23:59 และตรวจ 23 ธ.ค. 00:01 -> ครบ 14 วันปฏิทินแล้ว
        val backup14 = millis(today.minusDays(14), 23, 59)
        val now14 = millis(today, 0, 1)
        val result = BackupReminder.evaluate(
            lastBackupAt = backup14,
            autoFailed = false,
            sessionEndedAt = listOf(backup14 + 1_000L),
            otherLoggedAt = listOf(backup14), // เท่ากับเวลาสำรอง ต้องไม่นับเป็นข้อมูลใหม่
            snoozeUntilEpochDay = null,
            nowMillis = now14,
            zone = bangkok,
        )
        assertEquals(
            BackupReminderInfo(
                kind = BackupReminderKind.STALE,
                days = 14,
                unsavedSessions = 1,
                unsavedOther = 0,
            ),
            result,
        )
    }

    @Test
    fun `stale reminder does not fire when no new data after last backup`() {
        val lastBackup = millis(today.minusDays(20), 18, 0)
        val now = millis(today, 12, 0)
        assertNull(
            BackupReminder.evaluate(
                lastBackupAt = lastBackup,
                autoFailed = false,
                sessionEndedAt = listOf(lastBackup - 86_400_000L, lastBackup),
                otherLoggedAt = listOf(lastBackup),
                snoozeUntilEpochDay = null,
                nowMillis = now,
                zone = bangkok,
            )
        )
    }

    @Test
    fun `stale reminder fires when only cardio or body weight is newer`() {
        val lastBackup = millis(today.minusDays(15), 10, 0)
        val now = millis(today, 12, 0)
        val result = BackupReminder.evaluate(
            lastBackupAt = lastBackup,
            autoFailed = false,
            sessionEndedAt = listOf(lastBackup - 10_000L),
            otherLoggedAt = listOf(lastBackup + 1_000L, lastBackup + 2_000L),
            snoozeUntilEpochDay = null,
            nowMillis = now,
            zone = bangkok,
        )
        assertEquals(
            BackupReminderInfo(
                kind = BackupReminderKind.STALE,
                days = 15,
                unsavedSessions = 0,
                unsavedOther = 2,
            ),
            result,
        )
    }

    @Test
    fun `never backed up evaluates empty, 13 day, and 14 day thresholds`() {
        val now = millis(today, 12, 0)
        assertNull(
            BackupReminder.evaluate(
                lastBackupAt = null,
                autoFailed = false,
                sessionEndedAt = emptyList(),
                otherLoggedAt = emptyList(),
                snoozeUntilEpochDay = null,
                nowMillis = now,
                zone = bangkok,
            )
        )

        assertNull(
            BackupReminder.evaluate(
                lastBackupAt = null,
                autoFailed = false,
                sessionEndedAt = listOf(millis(today.minusDays(13), 0, 0)),
                otherLoggedAt = emptyList(),
                snoozeUntilEpochDay = null,
                nowMillis = now,
                zone = bangkok,
            )
        )

        val result = BackupReminder.evaluate(
            lastBackupAt = null,
            autoFailed = false,
            sessionEndedAt = listOf(millis(today.minusDays(5))),
            otherLoggedAt = listOf(millis(today.minusDays(14), 23, 0)),
            snoozeUntilEpochDay = null,
            nowMillis = now,
            zone = bangkok,
        )
        assertEquals(
            BackupReminderInfo(
                kind = BackupReminderKind.NEVER,
                days = 14,
                unsavedSessions = 1,
                unsavedOther = 1,
            ),
            result,
        )
    }
}
