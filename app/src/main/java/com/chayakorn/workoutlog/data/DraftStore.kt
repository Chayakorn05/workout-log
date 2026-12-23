package com.chayakorn.workoutlog.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * เขียน draft ของหน้า Active Workout ลง DB ตามลำดับ (คิวเดียว ทีละงาน)
 *
 * ใช้ scope ของแอป ไม่ใช่ viewModelScope: งานเขียนที่ค้างอยู่ตอนผู้ใช้กด back
 * ยังทำต่อจนเสร็จ ไม่ถูกยกเลิกพร้อม ViewModel
 */
@OptIn(ExperimentalCoroutinesApi::class)
object DraftStore {

    private val queue = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + queue)

    /**
     * limitedParallelism(1) อย่างเดียวไม่พอ: ระหว่างที่งานรอฐานข้อมูล (suspend) งานถัดไปจะแทรกได้
     * Mutex ให้คิวตามลำดับที่มาถึง จึงทำทีละงานจนจบจริง · ห้ามเรียก DraftStore ซ้อนใน [runInQueue]
     */
    private val mutex = Mutex()

    fun save(dao: SessionDao, sessionId: Long, exerciseId: Long, drafts: List<SetDraft>) {
        scope.launch { mutex.withLock { dao.replaceDrafts(sessionId, exerciseId, drafts) } }
    }

    fun clear(dao: SessionDao, sessionId: Long) {
        scope.launch { mutex.withLock { dao.clearDrafts(sessionId) } }
    }

    /** ล้าง draft ของรอบนี้และรอให้งานเขียนที่ค้างอยู่ทั้งหมดจบก่อน (ใช้ก่อนลบหรือจบรอบ) */
    suspend fun clearAndWait(dao: SessionDao, sessionId: Long) =
        withContext(queue) { mutex.withLock { dao.clearDrafts(sessionId) } }

    /** อ่านหลังงานเขียนที่ค้างอยู่ทั้งหมดเสร็จแล้ว (คิวเดียวกัน จึงได้ค่าล่าสุดเสมอ) */
    suspend fun load(dao: SessionDao, sessionId: Long): List<SetDraft> =
        withContext(queue) { mutex.withLock { dao.getDrafts(sessionId) } }

    /** รันงานบนคิวเดียวกับ draft เพื่อไม่ให้ชนกับคำสั่ง save/clear ที่ค้างอยู่ */
    suspend fun <T> runInQueue(block: suspend () -> T): T =
        withContext(queue) { mutex.withLock { block() } }
}
