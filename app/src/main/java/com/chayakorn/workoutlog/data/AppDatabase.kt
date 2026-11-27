package com.chayakorn.workoutlog.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * ฐานข้อมูล SQLite ในเครื่อง (ไฟล์ชื่อ workout.db)
 * ถ้าแก้โครงสร้างตารางในอนาคต ต้องเพิ่ม version และเขียน Migration
 */
@Database(entities = [Exercise::class, WorkoutSet::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun workoutDao(): WorkoutDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** Singleton: ทั้งแอปใช้ฐานข้อมูลตัวเดียวกัน */
        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "workout.db"
                ).build().also { instance = it }
            }
    }
}
