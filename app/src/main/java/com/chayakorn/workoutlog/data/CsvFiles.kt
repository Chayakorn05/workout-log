package com.chayakorn.workoutlog.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.chayakorn.workoutlog.domain.CsvExport
import com.chayakorn.workoutlog.domain.CsvExportType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

/** ส่งออกข้อมูลเป็นไฟล์ CSV ไปยัง URI ที่ผู้ใช้เลือก (ไม่แตะค่าเตือนสำรองเพราะ CSV กู้คืนไม่ได้) */
object CsvFiles {

    /** คืนจำนวนแถวข้อมูลที่ส่งออก (ไม่นับแถวหัวตาราง) */
    suspend fun exportToUri(
        context: Context,
        type: CsvExportType,
        uri: Uri,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Int = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val db = AppDatabase.get(appContext)
        // อ่านใน transaction เดียว ให้ทุกตารางเป็นข้อมูลชุดเดียวกัน
        val (csv, count) = db.withTransaction { when (type) {
            CsvExportType.SETS -> {
                val backupDao = db.backupDao()
                CsvExport.encodeSets(
                    sessions = backupDao.getAllSessions(),
                    setLogs = backupDao.getAllSetLogs(),
                    exercises = backupDao.getAllExercises(),
                    routines = backupDao.getAllRoutines(),
                    zone = zone,
                )
            }
            CsvExportType.CARDIO -> {
                CsvExport.encodeCardio(
                    cardioLogs = db.cardioDao().getAll(),
                    bodyWeights = db.bodyWeightDao().getAll(),
                    zone = zone,
                )
            }
            CsvExportType.BODY -> {
                CsvExport.encodeBody(
                    bodyWeights = db.bodyWeightDao().getAll(),
                    measurements = db.bodyMeasurementDao().getAll(),
                )
            }
        } }
        // "wt" ล้างไฟล์เดิมก่อน กันเนื้อหาเก่าค้างท้ายไฟล์เมื่อบันทึกทับไฟล์ที่ยาวกว่า
        appContext.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(csv.toByteArray(Charsets.UTF_8))
        } ?: error("ไม่สามารถเปิดไฟล์ปลายทางเพื่อเขียนได้")
        count
    }
}
