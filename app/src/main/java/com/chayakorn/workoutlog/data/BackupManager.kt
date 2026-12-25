package com.chayakorn.workoutlog.data

import androidx.room.withTransaction
import com.chayakorn.workoutlog.domain.BackupData
import com.chayakorn.workoutlog.domain.BackupSettings

/** อ่านและกู้คืนข้อมูลทุกตารางที่สำรองได้ภายใต้ transaction เดียว */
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
            exerciseGoals = db.exerciseGoalDao().getAll(),
            bodyMeasurements = db.bodyMeasurementDao().getAll(),
        )
    }

    suspend fun restore(db: AppDatabase, data: BackupData) {
        db.withTransaction {
            val dao = db.backupDao()
            val bwDao = db.bodyWeightDao()
            val goalDao = db.exerciseGoalDao()
            // ไฟล์เวอร์ชันเก่าไม่มีเป้าน้ำหนักต่อท่า: จำเป้าเดิมไว้ก่อน เพราะการลบท่าจะลบเป้าตามไปด้วย
            val goalsToKeep = if (data.exerciseGoals == null) {
                val names = dao.getAllExercises().associate { it.id to it.name.trim().lowercase() }
                goalDao.getAll().mapNotNull { goal -> names[goal.exerciseId]?.let { it to goal } }
            } else {
                emptyList()
            }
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
            // จับคู่ด้วยชื่อท่าแบบไม่สนตัวพิมพ์ เพราะ id ในไฟล์อาจไม่ตรงกับในเครื่อง
            val newIds = data.exercises.associate { it.name.trim().lowercase() to it.id }
            val goals = data.exerciseGoals
                ?: goalsToKeep.mapNotNull { (name, goal) -> newIds[name]?.let { goal.copy(exerciseId = it) } }
            if (goals.isNotEmpty()) goalDao.insertAll(goals)
            // null = ไฟล์เวอร์ชันเก่าที่ไม่มีส่วนสัดส่วนร่างกาย -> คงข้อมูลเดิมในเครื่องไว้
            data.bodyMeasurements?.let { measurements ->
                val measurementDao = db.bodyMeasurementDao()
                measurementDao.deleteAll()
                if (measurements.isNotEmpty()) {
                    measurementDao.insertAll(measurements.map { it.copy(id = 0) })
                }
            }
        }
    }
}
