package com.chayakorn.workoutlog.domain

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class BackupReminderKind {
    AUTO_FAILED,
    STALE,
    NEVER,
}

data class BackupReminderInfo(
    val kind: BackupReminderKind,
    val days: Int,
    val unsavedSessions: Int,
    val unsavedOther: Int,
)

/** ประเมินว่าควรแสดงการ์ดเตือนให้สำรองข้อมูลบนหน้า Home หรือไม่ (pure Kotlin) */
object BackupReminder {

    const val REMIND_DAYS = 14L
    const val SNOOZE_DAYS = 7L

    fun evaluate(
        lastBackupAt: Long?,
        autoFailed: Boolean,
        sessionEndedAt: List<Long>,
        otherLoggedAt: List<Long>,
        snoozeUntilEpochDay: Long?,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): BackupReminderInfo? {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val todayEpochDay = today.toEpochDay()
        if (snoozeUntilEpochDay != null && todayEpochDay < snoozeUntilEpochDay) {
            return null
        }

        if (autoFailed) {
            val days = if (lastBackupAt != null) {
                val backupDate = Instant.ofEpochMilli(lastBackupAt).atZone(zone).toLocalDate()
                ChronoUnit.DAYS.between(backupDate, today).toInt().coerceAtLeast(0)
            } else {
                0
            }
            val unsavedSessions = if (lastBackupAt != null) {
                sessionEndedAt.count { it > lastBackupAt }
            } else {
                sessionEndedAt.size
            }
            val unsavedOther = if (lastBackupAt != null) {
                otherLoggedAt.count { it > lastBackupAt }
            } else {
                otherLoggedAt.size
            }
            return BackupReminderInfo(
                kind = BackupReminderKind.AUTO_FAILED,
                days = days,
                unsavedSessions = unsavedSessions,
                unsavedOther = unsavedOther,
            )
        }

        if (lastBackupAt != null) {
            val backupDate = Instant.ofEpochMilli(lastBackupAt).atZone(zone).toLocalDate()
            val daysSinceBackup = ChronoUnit.DAYS.between(backupDate, today)
            if (daysSinceBackup < REMIND_DAYS) return null

            val unsavedSessions = sessionEndedAt.count { it > lastBackupAt }
            val unsavedOther = otherLoggedAt.count { it > lastBackupAt }
            if (unsavedSessions == 0 && unsavedOther == 0) return null

            return BackupReminderInfo(
                kind = BackupReminderKind.STALE,
                days = daysSinceBackup.toInt(),
                unsavedSessions = unsavedSessions,
                unsavedOther = unsavedOther,
            )
        }

        val oldestMillis = listOfNotNull(
            sessionEndedAt.minOrNull(),
            otherLoggedAt.minOrNull(),
        ).minOrNull() ?: return null

        val oldestDate = Instant.ofEpochMilli(oldestMillis).atZone(zone).toLocalDate()
        val daysSinceOldest = ChronoUnit.DAYS.between(oldestDate, today)
        if (daysSinceOldest < REMIND_DAYS) return null

        return BackupReminderInfo(
            kind = BackupReminderKind.NEVER,
            days = daysSinceOldest.toInt(),
            unsavedSessions = sessionEndedAt.size,
            unsavedOther = otherLoggedAt.size,
        )
    }
}
