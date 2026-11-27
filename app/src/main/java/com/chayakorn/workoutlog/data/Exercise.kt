package com.chayakorn.workoutlog.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * ท่าออกกำลังกาย 1 ท่า เช่น "Bench Press", "Squat"
 * 1 แถวในตาราง exercises = 1 ท่า
 */
@Entity(
    tableName = "exercises",
    indices = [Index(value = ["name"], unique = true)] // กันชื่อท่าซ้ำ
)
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)
