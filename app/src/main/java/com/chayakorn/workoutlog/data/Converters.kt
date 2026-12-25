package com.chayakorn.workoutlog.data

import androidx.room.TypeConverter

/** เก็บ enum เป็นชื่อ (TEXT) ในฐานข้อมูล */
class Converters {
    @TypeConverter
    fun muscleGroupToString(group: MuscleGroup?): String? = group?.name

    @TypeConverter
    fun stringToMuscleGroup(value: String?): MuscleGroup? = value?.let { MuscleGroup.valueOf(it) }

    @TypeConverter
    fun cardioTypeToString(type: CardioType?): String? = type?.name

    @TypeConverter
    fun stringToCardioType(value: String?): CardioType? = value?.let { CardioType.valueOf(it) }

    @TypeConverter
    fun cardioIntensityToString(intensity: CardioIntensity?): String? = intensity?.name

    @TypeConverter
    fun stringToCardioIntensity(value: String?): CardioIntensity? = value?.let { CardioIntensity.valueOf(it) }

    @TypeConverter
    fun measurementTypeToString(type: MeasurementType?): String? = type?.name

    @TypeConverter
    fun stringToMeasurementType(value: String?): MeasurementType? = value?.let { MeasurementType.valueOf(it) }
}
