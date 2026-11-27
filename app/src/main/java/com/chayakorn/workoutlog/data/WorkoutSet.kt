package com.chayakorn.workoutlog.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * การเล่น 1 เซ็ตของท่าหนึ่ง เช่น Bench Press 60 kg x 10 ครั้ง
 *
 * exerciseId ชี้ไปที่ Exercise.id (Foreign Key)
 * onDelete = CASCADE: ถ้าลบท่า เซ็ตทั้งหมดของท่านั้นจะถูกลบตามไปด้วย
 */
@Entity(
    tableName = "workout_sets",
    foreignKeys = [
        ForeignKey(
            entity = Exercise::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("exerciseId")]
)
data class WorkoutSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: Long,
    val weightKg: Double,   // น้ำหนัก (กิโลกรัม) ใส่ 0 ได้สำหรับท่า bodyweight
    val reps: Int,          // จำนวนครั้ง
    val performedAt: Long = System.currentTimeMillis()
)
