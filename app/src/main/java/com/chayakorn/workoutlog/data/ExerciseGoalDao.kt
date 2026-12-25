package com.chayakorn.workoutlog.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** เป้าน้ำหนักต่อท่า (1 แถวต่อ 1 exerciseId) */
@Dao
interface ExerciseGoalDao {

    @Query("SELECT * FROM exercise_goals")
    fun observeAll(): Flow<List<ExerciseGoal>>

    @Query("SELECT * FROM exercise_goals WHERE exerciseId = :exerciseId")
    fun observe(exerciseId: Long): Flow<ExerciseGoal?>

    @Query("SELECT * FROM exercise_goals ORDER BY exerciseId")
    suspend fun getAll(): List<ExerciseGoal>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(goal: ExerciseGoal)

    @Query("DELETE FROM exercise_goals WHERE exerciseId = :exerciseId")
    suspend fun delete(exerciseId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<ExerciseGoal>)

    @Query("DELETE FROM exercise_goals")
    suspend fun deleteAll()
}
