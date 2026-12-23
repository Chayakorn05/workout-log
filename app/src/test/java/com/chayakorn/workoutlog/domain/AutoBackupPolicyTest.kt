package com.chayakorn.workoutlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class AutoBackupPolicyTest {

    private val bangkok: ZoneId = ZoneId.of("Asia/Bangkok")

    @Test
    fun `constants match policy`() {
        assertEquals(7, AutoBackupPolicy.INTERVAL_DAYS)
        assertEquals(8, AutoBackupPolicy.KEEP_FILES)
    }

    @Test
    fun `fileName formats timestamp in given zone`() {
        val millis = LocalDateTime.of(2026, 12, 23, 14, 57, 30)
            .atZone(bangkok)
            .toInstant()
            .toEpochMilli()
        assertEquals(
            "workout-log-auto-2026-12-23-1457.json",
            AutoBackupPolicy.fileName(millis, bangkok),
        )
    }

    @Test
    fun `isAutoFile matches strict auto names and rejects manual or malformed names`() {
        assertTrue(AutoBackupPolicy.isAutoFile("workout-log-auto-2026-12-23-1457.json"))
        assertTrue(AutoBackupPolicy.isAutoFile("workout-log-auto-2026-12-23-1457 (1).json"))
        assertTrue(AutoBackupPolicy.isAutoFile("workout-log-auto-2026-12-23-1457 (12).json"))

        assertFalse(AutoBackupPolicy.isAutoFile("workout-log-backup-2026-12-23.json"))
        assertFalse(AutoBackupPolicy.isAutoFile("workout-log-auto-2026-12-23.json"))
        assertFalse(AutoBackupPolicy.isAutoFile("copy-workout-log-auto-2026-12-23-1457.json"))
        assertFalse(AutoBackupPolicy.isAutoFile("workout-log-auto-2026-12-23-1457.json.bak"))
        assertFalse(AutoBackupPolicy.isAutoFile("workout-log-auto-2026-12-23-1457 ().json"))
        assertFalse(AutoBackupPolicy.isAutoFile("workout-log-auto-2026-12-23-1457(1).json"))
    }

    @Test
    fun `filesToDelete keeps newest 8 auto files and ignores non-auto files`() {
        val names = listOf(
            "workout-log-backup-2026-12-01.json",
            "notes.txt",
            "workout-log-auto-2026-12-01-0900.json",
            "workout-log-auto-2026-12-02-0900.json",
            "workout-log-auto-2026-12-03-0900.json",
            "workout-log-auto-2026-12-04-0900.json",
            "workout-log-auto-2026-12-05-0900.json",
            "workout-log-auto-2026-12-06-0900.json",
            "workout-log-auto-2026-12-07-0900.json",
            "workout-log-auto-2026-12-08-0900.json",
            "workout-log-auto-2026-12-09-0900.json",
            "workout-log-auto-2026-12-10-0900.json",
        )
        val toDelete = AutoBackupPolicy.filesToDelete(
            names = names,
            justWritten = "workout-log-auto-2026-12-10-0900.json",
        )
        assertEquals(
            listOf(
                "workout-log-auto-2026-12-02-0900.json",
                "workout-log-auto-2026-12-01-0900.json",
            ),
            toDelete,
        )
    }

    @Test
    fun `filesToDelete never returns justWritten even when older than kept 8`() {
        val justWritten = "workout-log-auto-2025-01-01-0800.json"
        val names = (1..9).map { day ->
            "workout-log-auto-2026-12-${day.toString().padStart(2, '0')}-0900.json"
        } + justWritten

        val toDelete = AutoBackupPolicy.filesToDelete(names, justWritten = justWritten)
        assertFalse(justWritten in toDelete)
        assertEquals(listOf("workout-log-auto-2026-12-01-0900.json"), toDelete)
    }

    @Test
    fun `isDue handles null, 7 day boundary, and future timestamp`() {
        val now = 1_700_000_000_000L
        val sevenDaysMillis = 7L * 86_400_000L

        assertTrue(AutoBackupPolicy.isDue(null, now))
        assertFalse(AutoBackupPolicy.isDue(now - (sevenDaysMillis - 1L), now))
        assertTrue(AutoBackupPolicy.isDue(now - sevenDaysMillis, now))
        assertTrue(AutoBackupPolicy.isDue(now - (sevenDaysMillis + 10_000L), now))
        assertTrue(AutoBackupPolicy.isDue(now + 1L, now))
    }
}
