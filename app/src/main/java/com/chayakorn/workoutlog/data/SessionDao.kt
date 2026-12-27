package com.chayakorn.workoutlog.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Transaction
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** ช่วงเวลาของรอบซ้อมที่จบแล้ว พร้อมเวลาเซ็ตสุดท้าย (ใช้ประมาณแคลอรีเวทเทรนนิง) */
data class SessionSpan(
    val sessionId: Long,
    val startedAt: Long,
    val endedAt: Long,
    val lastSetAt: Long?,
)

/** จำนวน working set ที่บันทึกต่อรอบซ้อม (ไม่นับ warm-up) */
data class SessionWorkingSetCount(
    val sessionId: Long,
    val workingSets: Int,
)

/** ประวัติการเล่นจริง: รอบการซ้อมและเซ็ต */
@Dao
interface SessionDao {

    // ---------- รอบการซ้อม ----------

    @Insert
    suspend fun insertSession(session: WorkoutSession): Long

    @Update
    suspend fun updateSession(session: WorkoutSession)

    @Delete
    suspend fun deleteSession(session: WorkoutSession)

    @Query("SELECT * FROM workout_sessions WHERE id = :id")
    suspend fun getSession(id: Long): WorkoutSession?

    /** รอบที่ยังไม่จบ (ใช้กู้คืนเมื่อเปิดแอปใหม่หลังแอปถูกปิดกลางคัน) */
    @Query("SELECT * FROM workout_sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeUnfinishedSession(): Flow<WorkoutSession?>

    @Query("SELECT * FROM workout_sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getUnfinishedSession(): WorkoutSession?

    @Query("UPDATE workout_sessions SET endedAt = :endedAt WHERE id = :id")
    suspend fun finishSession(id: Long, endedAt: Long)

    @Query("UPDATE workout_sessions SET startedAt = :startedAt, endedAt = :endedAt WHERE id = :id AND endedAt IS NOT NULL")
    suspend fun updateSessionTimes(id: Long, startedAt: Long, endedAt: Long)

    @Query("SELECT * FROM workout_sessions WHERE endedAt IS NOT NULL ORDER BY startedAt DESC")
    fun observeFinishedSessions(): Flow<List<WorkoutSession>>

    /** นับจำนวน working set ของแต่ละรอบซ้อม (ไม่นับ warm-up) */
    @Query("SELECT sessionId, COUNT(*) AS workingSets FROM set_logs WHERE isWarmup = 0 GROUP BY sessionId")
    fun observeWorkingSetCounts(): Flow<List<SessionWorkingSetCount>>

    /** id ของรอบซ้อมที่จบก่อนหน้าของตารางเดียวกัน (ใช้เทียบ Volume บนหน้าสรุป) */
    @Query(
        """
        SELECT ws.id FROM workout_sessions ws
        WHERE ws.routineId = :routineId
          AND ws.endedAt IS NOT NULL
          AND ws.isDeload = 0
          AND ws.id != :excludeSessionId
          AND ws.startedAt < :beforeStartedAt
        ORDER BY ws.startedAt DESC LIMIT 1
        """
    )
    suspend fun getPreviousFinishedSessionId(
        routineId: Long,
        excludeSessionId: Long,
        beforeStartedAt: Long,
    ): Long?

    /** routineId ของรอบซ้อมที่จบล่าสุด (ใช้คำนวณตารางถัดไปในรอบสลับ) */
    @Query("SELECT routineId FROM workout_sessions WHERE endedAt IS NOT NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeLastFinishedRoutineId(): Flow<Long?>

    /** รายการประวัติพร้อมสรุปของแต่ละรอบ (ใหม่สุดก่อน) */
    @Query(
        """
        SELECT ws.*, r.name AS routineName,
            (SELECT COUNT(*) FROM set_logs s WHERE s.sessionId = ws.id AND s.isWarmup = 0) AS workingSets,
            (SELECT COUNT(DISTINCT s.exerciseId) FROM set_logs s WHERE s.sessionId = ws.id) AS exerciseCount,
            (SELECT COALESCE(SUM(s.weightKg * s.reps), 0) FROM set_logs s WHERE s.sessionId = ws.id AND s.isWarmup = 0) AS volumeKg
        FROM workout_sessions ws LEFT JOIN routines r ON r.id = ws.routineId
        WHERE ws.endedAt IS NOT NULL
        ORDER BY ws.startedAt DESC
        """
    )
    fun observeHistory(): Flow<List<SessionListItem>>

    @Query("SELECT * FROM workout_sessions WHERE id = :id")
    fun observeSession(id: Long): Flow<WorkoutSession?>

    @Query("UPDATE workout_sessions SET notes = :notes WHERE id = :id")
    suspend fun updateNotes(id: Long, notes: String)

    /** เซ็ตของรอบนี้พร้อมชื่อท่า เรียงตามลำดับท่าในตาราง (หน้า History รายละเอียด) */
    @Query(
        """
        SELECT s.*, e.name AS exerciseName, re.position AS position
        FROM set_logs s
        JOIN exercises e ON e.id = s.exerciseId
        JOIN workout_sessions ws ON ws.id = s.sessionId
        LEFT JOIN routine_exercises re ON re.routineId = ws.routineId AND re.exerciseId = s.exerciseId
        WHERE s.sessionId = :sessionId
        ORDER BY COALESCE(re.position, 9999), e.name, s.setOrder
        """
    )
    fun observeSetsWithNames(sessionId: Long): Flow<List<SetWithExerciseName>>

    @Query("SELECT COUNT(*) FROM workout_sessions WHERE endedAt IS NOT NULL AND startedAt >= :from AND startedAt < :to")
    fun observeFinishedSessionCount(from: Long, to: Long): Flow<Int>

    /** ช่วงเวลาของรอบซ้อมที่จบแล้ว พร้อมเวลาเซ็ตสุดท้ายของแต่ละรอบ */
    @Query(
        """
        SELECT ws.id AS sessionId, ws.startedAt AS startedAt, ws.endedAt AS endedAt, MAX(s.loggedAt) AS lastSetAt
        FROM workout_sessions ws
        LEFT JOIN set_logs s ON s.sessionId = ws.id
        WHERE ws.endedAt IS NOT NULL
        GROUP BY ws.id
        ORDER BY ws.startedAt ASC
        """
    )
    fun observeSessionSpans(): Flow<List<SessionSpan>>

    // ---------- ค่าที่กรอกค้างไว้ (draft) ----------

    @Query("SELECT * FROM set_drafts WHERE sessionId = :sessionId ORDER BY exerciseId, position")
    suspend fun getDrafts(sessionId: Long): List<SetDraft>

    /** แทนที่แถวทั้งหมดของท่านี้ในรอบนี้ */
    @Transaction
    suspend fun replaceDrafts(sessionId: Long, exerciseId: Long, drafts: List<SetDraft>) {
        deleteDrafts(sessionId, exerciseId)
        insertDrafts(drafts)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDrafts(drafts: List<SetDraft>)

    @Query("DELETE FROM set_drafts WHERE sessionId = :sessionId AND exerciseId = :exerciseId")
    suspend fun deleteDrafts(sessionId: Long, exerciseId: Long)

    @Query("DELETE FROM set_drafts WHERE sessionId = :sessionId")
    suspend fun clearDrafts(sessionId: Long)

    // ---------- ท่าที่สลับ / เพิ่มเฉพาะรอบนี้ (session_exercises) ----------

    @Query("SELECT * FROM session_exercises WHERE sessionId = :sessionId ORDER BY addedAt, exerciseId")
    suspend fun getSessionExercises(sessionId: Long): List<SessionExercise>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionExercise(item: SessionExercise)

    @Query("DELETE FROM session_exercises WHERE sessionId = :sessionId AND exerciseId = :exerciseId")
    suspend fun deleteSessionExercise(sessionId: Long, exerciseId: Long)

    @Query("DELETE FROM session_exercises WHERE sessionId = :sessionId")
    suspend fun clearSessionExercises(sessionId: Long)

    /** สลับท่าเดิมเป็นท่าใหม่ในรอบซ้อมนี้ภายใต้ transaction เดียว */
    @Transaction
    suspend fun swapSessionExercise(
        sessionId: Long,
        oldExerciseId: Long,
        deleteOldSessionExercise: Boolean,
        replacementDraftsForOld: List<SetDraft>?,
        newSessionExercise: SessionExercise,
    ) {
        if (replacementDraftsForOld != null) {
            replaceDrafts(sessionId, oldExerciseId, replacementDraftsForOld)
        } else {
            deleteDrafts(sessionId, oldExerciseId)
        }
        if (deleteOldSessionExercise) {
            deleteSessionExercise(sessionId, oldExerciseId)
        }
        upsertSessionExercise(newSessionExercise)
    }

    /** เปลี่ยนกลับจากท่าใหม่ไปใช้ท่าเดิมภายใต้ transaction เดียว */
    @Transaction
    suspend fun revertSessionExercise(
        sessionId: Long,
        yExerciseId: Long,
        xExerciseId: Long,
        updatedYIfKept: SessionExercise?,
        keptDraftsForY: List<SetDraft>?,
    ) {
        if (updatedYIfKept == null) {
            deleteSessionExercise(sessionId, yExerciseId)
            deleteDrafts(sessionId, yExerciseId)
        } else {
            upsertSessionExercise(updatedYIfKept)
            replaceDrafts(sessionId, yExerciseId, keptDraftsForY.orEmpty())
        }
        deleteDrafts(sessionId, xExerciseId)
    }

    /** ลบท่าที่เพิ่มเข้ามา (เฉพาะที่ยังไม่ติ๊กเซ็ต) พร้อม draft */
    @Transaction
    suspend fun removeAddedSessionExercise(sessionId: Long, exerciseId: Long) {
        deleteSessionExercise(sessionId, exerciseId)
        deleteDrafts(sessionId, exerciseId)
    }

    /** จบรอบและล้างรายการปรับท่าของรอบนี้พร้อมกัน */
    @Transaction
    suspend fun finishSessionAndClearChanges(id: Long, endedAt: Long) {
        finishSession(id, endedAt)
        clearSessionExercises(id)
    }

    // ---------- เซ็ต ----------

    /** บันทึกทันทีเมื่อกดติ๊กจบเซ็ต */
    @Insert
    suspend fun insertSet(set: SetLog): Long

    @Update
    suspend fun updateSet(set: SetLog)

    @Delete
    suspend fun deleteSet(set: SetLog)

    @Query("DELETE FROM set_logs WHERE id = :id")
    suspend fun deleteSetById(id: Long)

    @Query("UPDATE set_logs SET isWarmup = :isWarmup WHERE id = :id")
    suspend fun updateSetWarmup(id: Long, isWarmup: Boolean)

    @Query("UPDATE set_logs SET rir = :rir WHERE id = :id")
    suspend fun updateSetRir(id: Long, rir: Double?)

    @Query("UPDATE set_logs SET setOrder = :setOrder WHERE id = :id")
    suspend fun updateSetOrder(id: Long, setOrder: Int)

    /** เรียงลำดับเซ็ตของท่าหนึ่งใหม่เป็น 1, 2, 3… ตามลำดับแถวบนหน้าซ้อม */
    @Transaction
    suspend fun renumberSets(idsInOrder: List<Long>) {
        idsInOrder.forEachIndexed { i, id -> updateSetOrder(id, i + 1) }
    }

    @Query("SELECT COALESCE(MAX(setOrder), 0) FROM set_logs WHERE sessionId = :sessionId AND exerciseId = :exerciseId")
    suspend fun maxSetOrder(sessionId: Long, exerciseId: Long): Int

    @Query("SELECT * FROM set_logs WHERE sessionId = :sessionId ORDER BY exerciseId, setOrder")
    fun observeSetsForSession(sessionId: Long): Flow<List<SetLog>>

    @Query("SELECT * FROM set_logs WHERE sessionId = :sessionId ORDER BY exerciseId, setOrder")
    suspend fun getSetsForSession(sessionId: Long): List<SetLog>

    /**
     * เซ็ตทั้งหมดของท่านี้จาก "รอบล่าสุดที่จบแล้ว" ที่มีท่านี้
     * ใช้กับ Ghost Text (Previous) และ Double Progression
     * excludeSessionId: ไม่นับรอบนี้ (เช่น รอบที่เพิ่งจบ ตอนทำหน้า Summary)
     */
    @Query(
        """
        SELECT * FROM set_logs
        WHERE exerciseId = :exerciseId AND sessionId = (
            SELECT ws.id FROM workout_sessions ws
            WHERE ws.endedAt IS NOT NULL AND ws.isDeload = 0 AND ws.id != :excludeSessionId
              AND EXISTS (SELECT 1 FROM set_logs s WHERE s.sessionId = ws.id AND s.exerciseId = :exerciseId)
            ORDER BY ws.startedAt DESC LIMIT 1
        )
        ORDER BY setOrder
        """
    )
    suspend fun getLastSessionSets(exerciseId: Long, excludeSessionId: Long = -1): List<SetLog>

    /** Working sets ทั้งหมดในอดีตของท่านี้ (ใช้หา PR, ไม่นับรอบ deload) */
    @Query(
        """
        SELECT s.* FROM set_logs s JOIN workout_sessions ws ON ws.id = s.sessionId
        WHERE s.exerciseId = :exerciseId AND s.isWarmup = 0
          AND ws.endedAt IS NOT NULL AND ws.isDeload = 0 AND ws.id != :excludeSessionId
        """
    )
    suspend fun getWorkingSetHistory(exerciseId: Long, excludeSessionId: Long = -1): List<SetLog>

    /** Working sets ของท่านี้ทั้งหมดเรียงตามเวลา (กราฟ e1RM, ไม่นับรอบ deload) */
    @Query(
        """
        SELECT s.* FROM set_logs s JOIN workout_sessions ws ON ws.id = s.sessionId
        WHERE s.exerciseId = :exerciseId AND s.isWarmup = 0 AND ws.endedAt IS NOT NULL AND ws.isDeload = 0
        ORDER BY ws.startedAt, s.setOrder
        """
    )
    fun observeWorkingSetHistory(exerciseId: Long): Flow<List<SetLog>>

    /** Working sets ของท่านี้ทุกรอบที่จบแล้ว พร้อมเวลาเริ่มรอบ (กราฟ e1RM) */
    @Query(
        """
        SELECT s.*, ws.startedAt AS sessionStartedAt, ws.isDeload AS sessionIsDeload FROM set_logs s
        JOIN workout_sessions ws ON ws.id = s.sessionId
        WHERE s.exerciseId = :exerciseId AND s.isWarmup = 0 AND ws.endedAt IS NOT NULL
        ORDER BY ws.startedAt, s.setOrder
        """
    )
    fun observeWorkingSetsWithTime(exerciseId: Long): Flow<List<SetWithSessionTime>>

    /**
     * ท่าที่มี Working Set ในรอบที่จบแล้วอย่างน้อย 1 เซ็ต (ตัวเลือกท่าในหน้า Analytics, ไม่นับรอบที่เล่นเฉพาะ deload)
     * เรียงตามลำดับในตารางหลัก ท่าที่ไม่อยู่ในตารางหลักต่อท้ายตามชื่อ
     */
    @Query(
        """
        SELECT e.* FROM exercises e
        WHERE EXISTS (
            SELECT 1 FROM set_logs s JOIN workout_sessions ws ON ws.id = s.sessionId
            WHERE s.exerciseId = e.id AND ws.endedAt IS NOT NULL AND ws.isDeload = 0 AND s.isWarmup = 0
        )
        ORDER BY COALESCE((
            SELECT re.position FROM routine_exercises re JOIN routines r ON r.id = re.routineId
            WHERE r.isActive = 1 AND re.exerciseId = e.id
            ORDER BY re.position LIMIT 1
        ), 9999), e.name COLLATE NOCASE
        """
    )
    fun observeExercisesWithHistory(): Flow<List<Exercise>>

    /**
     * ท่าที่มี Working Set ในรอบที่จบแล้วอย่างน้อย 1 เซ็ต (รวมท่าที่ซ่อนไว้และท่าที่เล่นเฉพาะรอบ deload)
     * เรียงตามชื่อไม่สนตัวพิมพ์ใหญ่เล็ก (ตัวเลือกท่าในหน้า History)
     */
    @Query(
        """
        SELECT e.* FROM exercises e
        WHERE EXISTS (
            SELECT 1 FROM set_logs s JOIN workout_sessions ws ON ws.id = s.sessionId
            WHERE s.exerciseId = e.id AND ws.endedAt IS NOT NULL AND s.isWarmup = 0
        )
        ORDER BY e.name COLLATE NOCASE
        """
    )
    fun observeAllExercisesWithHistory(): Flow<List<Exercise>>

    /** Working sets ในช่วงเวลา [from, to) จากรอบที่จบแล้ว พร้อมกลุ่มกล้ามเนื้อ (สรุปรายสัปดาห์) */
    @Query(
        """
        SELECT s.*, e.primaryGroup AS primaryGroup, e.secondaryGroup AS secondaryGroup, ws.startedAt AS sessionStartedAt
        FROM set_logs s
        JOIN workout_sessions ws ON ws.id = s.sessionId
        JOIN exercises e ON e.id = s.exerciseId
        WHERE s.isWarmup = 0 AND ws.endedAt IS NOT NULL
          AND ws.startedAt >= :from AND ws.startedAt < :to
        """
    )
    fun observeWorkingSetsInRange(from: Long, to: Long): Flow<List<SetWithGroup>>

    /** Working sets ทั้งหมดจากรอบที่จบแล้ว พร้อมชื่อท่า เวลาเริ่มรอบ และสถานะ deload */
    @Query(
        """
        SELECT s.*, e.name AS exerciseName, ws.startedAt AS sessionStartedAt, ws.isDeload AS sessionIsDeload
        FROM set_logs s
        JOIN workout_sessions ws ON ws.id = s.sessionId
        JOIN exercises e ON e.id = s.exerciseId
        WHERE s.isWarmup = 0 AND ws.endedAt IS NOT NULL
        ORDER BY ws.startedAt ASC, s.setOrder ASC, s.loggedAt ASC
        """
    )
    fun observeAllFinishedWorkingSets(): Flow<List<WorkingSetRecordRow>>

    /** Working sets จากรอบปกติที่จบแล้วก่อนหน้ารอบนี้ สำหรับคำนวณ PR ของแต่ละเซ็ตในรอบนี้ */
    @Query(
        """
        SELECT s.* FROM set_logs s
        JOIN workout_sessions ws ON ws.id = s.sessionId
        WHERE s.isWarmup = 0
          AND ws.endedAt IS NOT NULL
          AND ws.isDeload = 0
          AND ws.id != :sessionId
          AND (ws.startedAt < :beforeStartedAt OR (ws.startedAt = :beforeStartedAt AND ws.id < :sessionId))
          AND s.exerciseId IN (SELECT DISTINCT exerciseId FROM set_logs WHERE sessionId = :sessionId)
        """
    )
    fun observeEarlierWorkingSetsForSession(sessionId: Long, beforeStartedAt: Long): Flow<List<SetLog>>
}
