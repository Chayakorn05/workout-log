package com.chayakorn.workoutlog.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** บันทึกกิจกรรมคาร์ดิโอ */
@Dao
interface CardioDao {

    @Query("SELECT * FROM cardio_logs ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<CardioLog>>

    @Insert
    suspend fun insert(log: CardioLog): Long

    @Update
    suspend fun update(log: CardioLog)

    @Query("DELETE FROM cardio_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM cardio_logs ORDER BY id")
    suspend fun getAll(): List<CardioLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CardioLog>)

    @Query("DELETE FROM cardio_logs")
    suspend fun deleteAll()
}
