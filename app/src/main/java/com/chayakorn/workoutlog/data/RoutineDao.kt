package com.chayakorn.workoutlog.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** ตารางฝึก (แม่แบบ) และท่าในตาราง */
@Dao
interface RoutineDao {

    /** สัญญาณว่าท่าในตารางใดตารางหนึ่งเปลี่ยน (Room ส่งค่าทุกครั้งที่ตารางนี้ถูกแก้ แม้จำนวนเท่าเดิม) */
    @Query("SELECT COUNT(*) FROM routine_exercises")
    fun observeRoutineExerciseChanges(): Flow<Int>

    @Query("SELECT * FROM routines ORDER BY name COLLATE NOCASE")
    fun observeRoutines(): Flow<List<Routine>>

    /** รายการตารางฝึก + จำนวนท่า (ตารางหลักขึ้นก่อน) */
    @Query(
        """
        SELECT r.*, (SELECT COUNT(*) FROM routine_exercises re WHERE re.routineId = r.id) AS exerciseCount
        FROM routines r ORDER BY r.isActive DESC, r.name COLLATE NOCASE
        """
    )
    fun observeRoutineSummaries(): Flow<List<RoutineSummary>>

    @Query("SELECT * FROM routines WHERE id = :id")
    fun observeRoutine(id: Long): Flow<Routine?>

    @Query("SELECT * FROM routines WHERE isActive = 1 LIMIT 1")
    fun observeActiveRoutine(): Flow<Routine?>

    @Query("SELECT EXISTS(SELECT 1 FROM routines WHERE isActive = 1)")
    suspend fun hasActiveRoutine(): Boolean

    @Query("SELECT id FROM routines ORDER BY name COLLATE NOCASE LIMIT 1")
    suspend fun getFirstRoutineId(): Long?

    @Query("SELECT EXISTS(SELECT 1 FROM routine_exercises WHERE routineId = :routineId AND exerciseId = :exerciseId)")
    suspend fun containsExercise(routineId: Long, exerciseId: Long): Boolean

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun getRoutine(id: Long): Routine?

    @Insert
    suspend fun insertRoutine(routine: Routine): Long

    /** คัดลอกตารางพร้อมท่า ลำดับ และค่าเป้าทั้งหมด (ไม่คัดลอกประวัติ) */
    @Transaction
    suspend fun copyRoutine(sourceId: Long, name: String, addToRotation: Boolean): Long? {
        val source = getRoutine(sourceId) ?: return null
        val newId = insertRoutine(
            Routine(
                id = 0,
                name = name,
                description = source.description,
                isActive = !hasActiveRoutine(),
                createdAt = System.currentTimeMillis(),
                rotationOrder = null,
            )
        )
        getRoutineExercises(sourceId).forEachIndexed { index, item ->
            insertRoutineExercise(
                item.routineExercise.copy(
                    id = 0,
                    routineId = newId,
                    position = index + 1,
                )
            )
        }
        if (addToRotation) {
            val current = getRotationIds()
            if (current.isEmpty()) {
                setRotation(listOf(sourceId, newId))
            } else {
                setRotation(current + newId)
            }
        }
        return newId
    }

    @Update
    suspend fun updateRoutine(routine: Routine)

    @Delete
    suspend fun deleteRoutine(routine: Routine)

    /** ตั้งให้ตารางนี้เป็นตารางหลักตัวเดียว */
    @Transaction
    suspend fun setActiveRoutine(id: Long) {
        clearActiveRoutine()
        markActive(id)
    }

    @Query("UPDATE routines SET isActive = 0")
    suspend fun clearActiveRoutine()

    @Query("UPDATE routines SET isActive = 1 WHERE id = :id")
    suspend fun markActive(id: Long)

    // ---------- รอบการสลับตารางอัตโนมัติ ----------

    /** ตารางที่อยู่ในรอบสลับ เรียงตามลำดับ 1..n */
    @Query("SELECT * FROM routines WHERE rotationOrder IS NOT NULL ORDER BY rotationOrder, id")
    fun observeRotation(): Flow<List<Routine>>

    @Query("SELECT id FROM routines WHERE rotationOrder IS NOT NULL ORDER BY rotationOrder, id")
    suspend fun getRotationIds(): List<Long>

    /** ล้างรอบสลับเดิมทั้งหมด แล้วตั้งลำดับ 1..n ตามรายการ ids ที่ส่งมา */
    @Transaction
    suspend fun setRotation(ids: List<Long>) {
        clearRotation()
        ids.distinct().forEachIndexed { index, id ->
            updateRotationOrder(id, index + 1)
        }
    }

    @Query("UPDATE routines SET rotationOrder = NULL")
    suspend fun clearRotation()

    @Query("UPDATE routines SET rotationOrder = :order WHERE id = :id")
    suspend fun updateRotationOrder(id: Long, order: Int)

    // ---------- ท่าในตาราง ----------

    @Transaction
    @Query("SELECT * FROM routine_exercises WHERE routineId = :routineId ORDER BY position")
    fun observeRoutineExercises(routineId: Long): Flow<List<RoutineExerciseWithExercise>>

    @Transaction
    @Query("SELECT * FROM routine_exercises ORDER BY routineId, position")
    fun observeAllRoutineExercises(): Flow<List<RoutineExerciseWithExercise>>

    @Transaction
    @Query("SELECT * FROM routine_exercises WHERE routineId = :routineId ORDER BY position")
    suspend fun getRoutineExercises(routineId: Long): List<RoutineExerciseWithExercise>

    @Insert
    suspend fun insertRoutineExercise(item: RoutineExercise): Long

    @Update
    suspend fun updateRoutineExercises(items: List<RoutineExercise>)

    @Update
    suspend fun updateRoutineExercise(item: RoutineExercise)

    @Query("SELECT COALESCE(MAX(position), 0) FROM routine_exercises WHERE routineId = :routineId")
    suspend fun maxPosition(routineId: Long): Int

    /** เอาท่านี้ออกจากทุกตาราง (ใช้ตอน archive ท่า) */
    @Query("DELETE FROM routine_exercises WHERE exerciseId = :exerciseId")
    suspend fun removeExerciseFromAllRoutines(exerciseId: Long)

    @Query("SELECT * FROM routine_exercises WHERE exerciseId = :exerciseId ORDER BY id DESC LIMIT 1")
    suspend fun getLatestTemplateForExercise(exerciseId: Long): RoutineExercise?

    @Delete
    suspend fun deleteRoutineExercise(item: RoutineExercise)
}
