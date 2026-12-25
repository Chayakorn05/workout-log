package com.chayakorn.workoutlog.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** DAO สำหรับสำรองและกู้คืนข้อมูลทั้งฐานข้อมูล */
@Dao
interface BackupDao {

    @Query("SELECT COUNT(*) FROM workout_sessions WHERE endedAt IS NOT NULL")
    fun observeSessionCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM set_logs s JOIN workout_sessions ws ON ws.id = s.sessionId WHERE ws.endedAt IS NOT NULL AND s.isWarmup = 0")
    fun observeSetLogCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM set_logs s JOIN workout_sessions ws ON ws.id = s.sessionId WHERE ws.endedAt IS NOT NULL")
    fun observeAllFinishedSetLogCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM cardio_logs")
    fun observeCardioLogCount(): Flow<Int>

    @Query("SELECT (SELECT COUNT(*) FROM body_weight_logs) + (SELECT COUNT(*) FROM body_measurements)")
    fun observeBodyEntryCount(): Flow<Int>

    @Query("SELECT * FROM exercises ORDER BY id")
    suspend fun getAllExercises(): List<Exercise>

    @Query("SELECT * FROM routines ORDER BY id")
    suspend fun getAllRoutines(): List<Routine>

    @Query("SELECT * FROM routine_exercises ORDER BY id")
    suspend fun getAllRoutineExercises(): List<RoutineExercise>

    @Query("SELECT * FROM workout_sessions ORDER BY id")
    suspend fun getAllSessions(): List<WorkoutSession>

    @Query("SELECT * FROM set_logs ORDER BY id")
    suspend fun getAllSetLogs(): List<SetLog>

    @Query("DELETE FROM set_drafts")
    suspend fun clearAllDrafts()

    @Query("DELETE FROM set_logs")
    suspend fun clearAllSetLogs()

    @Query("DELETE FROM workout_sessions")
    suspend fun clearAllSessions()

    @Query("DELETE FROM routine_exercises")
    suspend fun clearAllRoutineExercises()

    @Query("DELETE FROM routines")
    suspend fun clearAllRoutines()

    @Query("DELETE FROM exercises")
    suspend fun clearAllExercises()

    @Insert
    suspend fun insertExercises(items: List<Exercise>)

    @Insert
    suspend fun insertRoutines(items: List<Routine>)

    @Insert
    suspend fun insertRoutineExercises(items: List<RoutineExercise>)

    @Insert
    suspend fun insertSessions(items: List<WorkoutSession>)

    @Insert
    suspend fun insertSetLogs(items: List<SetLog>)
}
