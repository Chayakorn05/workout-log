package com.chayakorn.workoutlog.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** บันทึกน้ำหนักตัวรายวัน (1 แถวต่อ 1 epochDay) */
@Dao
interface BodyWeightDao {

    @Query("SELECT * FROM body_weight_logs ORDER BY epochDay ASC")
    fun observeAll(): Flow<List<BodyWeightLog>>

    /** บันทึกหรือแทนที่ข้อมูลของวันนั้น (unique index บน epochDay จะแทนที่แถวเดิมให้เหลือแถวเดียว) */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: BodyWeightLog)

    @Query("DELETE FROM body_weight_logs WHERE epochDay = :epochDay")
    suspend fun deleteByDay(epochDay: Long)

    @Query("SELECT * FROM body_weight_logs ORDER BY epochDay ASC")
    suspend fun getAll(): List<BodyWeightLog>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BodyWeightLog>)

    @Query("DELETE FROM body_weight_logs")
    suspend fun deleteAll()
}
