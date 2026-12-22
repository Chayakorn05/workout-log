package com.chayakorn.workoutlog.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** คลังท่าฝึก */
@Dao
interface ExerciseDao {

    @Query("SELECT * FROM exercises WHERE isArchived = 0 ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Exercise>>

    @Query("SELECT * FROM exercises WHERE isArchived = 1 ORDER BY name COLLATE NOCASE")
    fun observeArchived(): Flow<List<Exercise>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun observeById(id: Long): Flow<Exercise?>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun getById(id: Long): Exercise?

    /** คืน -1 ถ้าชื่อซ้ำ */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(exercise: Exercise): Long

    @Update
    suspend fun update(exercise: Exercise)

    @Query("UPDATE exercises SET isArchived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("UPDATE exercises SET isArchived = 0 WHERE id = :id")
    suspend fun unarchive(id: Long)

    @Delete
    suspend fun delete(exercise: Exercise)

    /** มีเซ็ตที่บันทึกไว้แล้วหรือไม่ (ถ้ามี ลบไม่ได้ ต้อง archive) */
    @Query("SELECT EXISTS(SELECT 1 FROM set_logs WHERE exerciseId = :id)")
    suspend fun hasHistory(id: Long): Boolean

    @Query("SELECT COUNT(*) FROM exercises WHERE name = :name COLLATE NOCASE AND id != :excludeId")
    suspend fun countByName(name: String, excludeId: Long = 0): Int

    @Query("SELECT * FROM exercises WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun getByName(name: String): Exercise?
}
