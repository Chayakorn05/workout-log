package com.chayakorn.workoutlog.domain

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** กติกาการตั้งชื่อ กำหนดรอบเวลา และคัดเลือกไฟล์สำรองอัตโนมัติ (pure Kotlin) */
object AutoBackupPolicy {

    const val INTERVAL_DAYS = 7
    const val KEEP_FILES = 8
    private const val MILLIS_PER_DAY = 86_400_000L

    private val fileNameFormatter =
        DateTimeFormatter.ofPattern("'workout-log-auto-'yyyy-MM-dd-HHmm'.json'", Locale.ROOT)

    private val autoFileRegex =
        Regex("^workout-log-auto-\\d{4}-\\d{2}-\\d{2}-\\d{4}(?: \\(\\d+\\))?\\.json$")

    fun fileName(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        fileNameFormatter.format(Instant.ofEpochMilli(nowMillis).atZone(zone))

    fun isAutoFile(name: String): Boolean = autoFileRegex.matches(name)

    /**
     * คืนรายชื่อไฟล์สำรองอัตโนมัติที่ควรลบ โดยเรียงใหม่สุดก่อนตามชื่อ
     * เก็บไว้ [KEEP_FILES] ไฟล์ ไม่คืน [justWritten] และไม่คืนไฟล์ที่ไม่ใช่ไฟล์สำรองอัตโนมัติ
     */
    fun filesToDelete(names: List<String>, justWritten: String? = null): List<String> =
        names.asSequence()
            .filter(::isAutoFile)
            .sortedDescending()
            .drop(KEEP_FILES)
            .filter { it != justWritten }
            .toList()

    /** ถึงรอบสำรองอัตโนมัติเมื่อยังไม่เคยสำรอง ครบ 7 วัน หรือเวลาล่าสุดอยู่ในอนาคต */
    fun isDue(lastAutoBackupAt: Long?, nowMillis: Long): Boolean {
        if (lastAutoBackupAt == null) return true
        if (lastAutoBackupAt > nowMillis) return true
        return nowMillis - lastAutoBackupAt >= INTERVAL_DAYS * MILLIS_PER_DAY
    }
}
