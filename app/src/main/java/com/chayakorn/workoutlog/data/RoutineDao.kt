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

    @Query("SELECT * FROM routines ORDER BY name COLLATE NOCASE")
    fun observeRoutines(): Flow<List<Routine>>

    @Query("SELECT * FROM routines WHERE isActive = 1 LIMIT 1")
    fun observeActiveRoutine(): Flow<Routine?>

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun getRoutine(id: Long): Routine?

    @Insert
    suspend fun insertRoutine(routine: Routine): Long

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

    // ---------- ท่าในตาราง ----------

    @Transaction
    @Query("SELECT * FROM routine_exercises WHERE routineId = :routineId ORDER BY position")
    fun observeRoutineExercises(routineId: Long): Flow<List<RoutineExerciseWithExercise>>

    @Transaction
    @Query("SELECT * FROM routine_exercises WHERE routineId = :routineId ORDER BY position")
    suspend fun getRoutineExercises(routineId: Long): List<RoutineExerciseWithExercise>

    @Insert
    suspend fun insertRoutineExercise(item: RoutineExercise): Long

    @Update
    suspend fun updateRoutineExercises(items: List<RoutineExercise>)

    @Delete
    suspend fun deleteRoutineExercise(item: RoutineExercise)
}
