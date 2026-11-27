package com.chayakorn.workoutlog.data

import androidx.room.TypeConverter

/** เก็บ enum เป็นชื่อ (TEXT) ในฐานข้อมูล */
class Converters {
    @TypeConverter
    fun muscleGroupToString(group: MuscleGroup?): String? = group?.name

    @TypeConverter
    fun stringToMuscleGroup(value: String?): MuscleGroup? = value?.let { MuscleGroup.valueOf(it) }
}
