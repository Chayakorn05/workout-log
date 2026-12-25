package com.chayakorn.workoutlog.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** บันทึกสัดส่วนร่างกาย (1 แถวต่อ 1 คู่ type, epochDay) */
@Dao
interface BodyMeasurementDao {

    @Query("SELECT * FROM body_measurements ORDER BY epochDay ASC")
    fun observeAll(): Flow<List<BodyMeasurement>>

    @Query("SELECT * FROM body_measurements ORDER BY epochDay ASC")
    suspend fun getAll(): List<BodyMeasurement>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: BodyMeasurement)

    @Query("DELETE FROM body_measurements WHERE type = :type AND epochDay = :epochDay")
    suspend fun deleteByDay(type: MeasurementType, epochDay: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<BodyMeasurement>)

    @Query("DELETE FROM body_measurements")
    suspend fun deleteAll()
}
