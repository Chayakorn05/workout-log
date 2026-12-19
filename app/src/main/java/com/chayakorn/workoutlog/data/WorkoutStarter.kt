package com.chayakorn.workoutlog.data

import android.content.Context
import com.chayakorn.workoutlog.domain.DeloadAdvisor
import com.chayakorn.workoutlog.domain.RoutineRotation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/** เริ่มหรือซ้อมต่อ ใช้ร่วมกันทั้งปุ่มบน Home และ widget */
object WorkoutStarter {
    /** กันการสร้างรอบซ้ำเมื่อกดจาก Home และ widget พร้อมกัน */
    private val mutex = Mutex()

    /** คืน id ของรอบที่ค้างอยู่ หรือสร้างรอบใหม่จาก [routine] · null = ไม่มีตารางให้เริ่ม */
    suspend fun resumeOrStart(context: Context, routine: suspend () -> Routine?): Long? = mutex.withLock {
        val sessionDao = AppDatabase.get(context).sessionDao()
        sessionDao.getUnfinishedSession()?.let { return@withLock it.id }
        val next = routine() ?: return@withLock null
        sessionDao.insertSession(
            WorkoutSession(
                routineId = next.id,
                isDeload = DeloadAdvisor.isDeloadActive(
                    AppPrefs(context).deloadStartEpochDay,
                    LocalDate.now().toEpochDay(),
                ),
            )
        )
    }

    /** ตารางถัดไปตามรอบสลับ ณ ตอนนี้ (ตัวเดียวกับที่ Home แสดงเมื่อไม่ได้เปลี่ยนตารางชั่วคราว) */
    suspend fun scheduledRoutine(context: Context): Routine? {
        val db = AppDatabase.get(context)
        return RoutineRotation.scheduled(
            rotation = db.routineDao().observeRotation().first(),
            lastRoutineId = db.sessionDao().observeLastFinishedRoutineId().first(),
            fallback = db.routineDao().observeActiveRoutine().first(),
        )
    }
}
