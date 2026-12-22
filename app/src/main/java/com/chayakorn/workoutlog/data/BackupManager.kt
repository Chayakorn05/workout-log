package com.chayakorn.workoutlog.data

import androidx.room.withTransaction
import com.chayakorn.workoutlog.domain.BackupData
import com.chayakorn.workoutlog.domain.BackupSettings

/** อ่านและกู้คืนข้อมูลทั้ง 7 ตารางภายใต้ transaction เดียว */
object BackupManager {

    suspend fun export(
        db: AppDatabase,
        appVersion: String,
        nowMillis: Long = System.currentTimeMillis(),
        settings: BackupSettings? = null,
    ): BackupData = db.withTransaction {
        val dao = db.backupDao()
        val bwDao = db.bodyWeightDao()
        val cardioDao = db.cardioDao()
        BackupData(
            formatVersion = BackupData.CURRENT_VERSION,
            exportedAt = nowMillis,
            appVersion = appVersion,
            exercises = dao.getAllExercises(),
            routines = dao.getAllRoutines(),
            routineExercises = dao.getAllRoutineExercises(),
            sessions = dao.getAllSessions(),
            setLogs = dao.getAllSetLogs(),
            bodyWeights = bwDao.getAll(),
            settings = settings,
            cardioLogs = cardioDao.getAll(),
        )
    }

    suspend fun restore(db: AppDatabase, data: BackupData) {
        db.withTransaction {
            val dao = db.backupDao()
            val bwDao = db.bodyWeightDao()
            // ลบย้อนลำดับ Foreign Key เพื่อป้องกัน RESTRICT / CASCADE ชนกัน
            dao.clearAllDrafts()
            dao.clearAllSetLogs()
            dao.clearAllSessions()
            dao.clearAllRoutineExercises()
            dao.clearAllRoutines()
            dao.clearAllExercises()
            bwDao.deleteAll()

            if (data.exercises.isNotEmpty()) dao.insertExercises(data.exercises)
            if (data.routines.isNotEmpty()) dao.insertRoutines(data.routines)
            if (data.routineExercises.isNotEmpty()) dao.insertRoutineExercises(data.routineExercises)
            if (data.sessions.isNotEmpty()) dao.insertSessions(data.sessions)
            if (data.setLogs.isNotEmpty()) dao.insertSetLogs(data.setLogs)
            if (data.bodyWeights.isNotEmpty()) {
                bwDao.insertAll(data.bodyWeights.map { it.copy(id = 0) })
            }
            // null = ไฟล์เวอร์ชันเก่าที่ไม่มีส่วนคาร์ดิโอ -> คงข้อมูลเดิมในเครื่องไว้
            data.cardioLogs?.let { cardioLogs ->
                val cardioDao = db.cardioDao()
                cardioDao.deleteAll()
                if (cardioLogs.isNotEmpty()) {
                    cardioDao.insertAll(cardioLogs)
                }
            }
        }
    }
}
