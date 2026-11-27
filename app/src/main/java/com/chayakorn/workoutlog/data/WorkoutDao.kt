package com.chayakorn.workoutlog.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO (Data Access Object) = ที่รวมคำสั่ง SQL ทั้งหมด
 * ฟังก์ชันที่คืน Flow จะส่งข้อมูลใหม่มาให้อัตโนมัติทุกครั้งที่ตารางเปลี่ยน
 * ฟังก์ชัน suspend ต้องเรียกใน coroutine (ไม่บล็อกหน้าจอ)
 */
@Dao
interface WorkoutDao {

    // ---------- ท่าออกกำลังกาย ----------
    @Query("SELECT * FROM exercises ORDER BY name COLLATE NOCASE")
    fun observeExercises(): Flow<List<Exercise>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun observeExercise(id: Long): Flow<Exercise?>

    /** คืนค่า -1 ถ้าชื่อซ้ำ (เพราะ IGNORE) */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExercise(exercise: Exercise): Long

    @Delete
    suspend fun deleteExercise(exercise: Exercise)

    // ---------- เซ็ต ----------
    @Query("SELECT * FROM workout_sets WHERE exerciseId = :exerciseId ORDER BY performedAt DESC")
    fun observeSets(exerciseId: Long): Flow<List<WorkoutSet>>

    @Insert
    suspend fun insertSet(set: WorkoutSet): Long

    @Delete
    suspend fun deleteSet(set: WorkoutSet)
}
