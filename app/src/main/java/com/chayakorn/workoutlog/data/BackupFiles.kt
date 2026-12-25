package com.chayakorn.workoutlog.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.chayakorn.workoutlog.BuildConfig
import com.chayakorn.workoutlog.domain.BackupCodec
import com.chayakorn.workoutlog.domain.BackupData
import com.chayakorn.workoutlog.domain.BackupDeload
import com.chayakorn.workoutlog.domain.BackupProfile
import com.chayakorn.workoutlog.domain.BackupSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.OutputStream

/**
 * เปิดไฟล์แบบล้างของเดิมก่อน ("wt") กันเนื้อหาเก่าค้างท้ายไฟล์เมื่อบันทึกทับไฟล์ที่ยาวกว่า
 * ที่เก็บไฟล์บางเจ้า (เช่น บนคลาวด์) ไม่รับโหมดนี้ จึงถอยไปใช้ "w" แทนการล้มเหลว
 */
internal fun ContentResolver.openForOverwrite(uri: Uri): OutputStream? = try {
    openOutputStream(uri, "wt")
} catch (_: FileNotFoundException) {
    openOutputStream(uri, "w")
} catch (_: IllegalArgumentException) {
    openOutputStream(uri, "w")
} catch (_: UnsupportedOperationException) {
    openOutputStream(uri, "w")
}

/** ตัวช่วยสร้างการตั้งค่าสำรองและส่งออกไฟล์ไปยัง URI ที่ผู้ใช้เลือก */
object BackupFiles {

    fun currentSettings(prefs: AppPrefs): BackupSettings = BackupSettings(
        goalWeightKg = prefs.goalWeightKg,
        weeklyGoal = prefs.weeklyGoal,
        deload = BackupDeload(
            startEpochDay = prefs.deloadStartEpochDay,
            snoozeUntilEpochDay = prefs.deloadSnoozeUntilEpochDay,
        ),
        weeklyCardioGoalMinutes = prefs.weeklyCardioGoalMinutes,
        profile = BackupProfile(
            heightCm = prefs.heightCm,
            birthYear = prefs.birthYear,
            sex = prefs.sex?.name,
        ),
    )

    suspend fun exportToUri(context: Context, uri: Uri): BackupData = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val db = AppDatabase.get(appContext)
        val prefs = AppPrefs(appContext)
        val exported = BackupManager.export(
            db,
            BuildConfig.VERSION_NAME,
            settings = currentSettings(prefs),
        )
        val json = BackupCodec.encode(exported)
        appContext.contentResolver.openForOverwrite(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
        } ?: error("ไม่สามารถเปิดไฟล์ปลายทางเพื่อเขียนได้")
        prefs.lastBackupAt = exported.exportedAt
        prefs.lastBackupWasAuto = false
        prefs.backupSnoozeUntilEpochDay = null
        exported
    }
}
