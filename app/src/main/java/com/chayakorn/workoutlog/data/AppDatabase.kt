package com.chayakorn.workoutlog.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * ฐานข้อมูล SQLite ในเครื่อง (ไฟล์ workout.db) ทำงานออฟไลน์ 100%
 *
 * version 2 = โครงสร้างใหม่ตาม requirement (ยกเลิกตารางของ v0.1)
 * schema ของแต่ละ version ถูก export ไว้ที่ app/schemas เพื่อใช้เขียน Migration ในอนาคต
 * ตอนนี้ยังไม่มีผู้ใช้จริง จึงใช้ fallbackToDestructiveMigration (ล้างแล้วสร้างใหม่)
 * -> ก่อนปล่อยให้คนอื่นใช้ ต้องเปลี่ยนเป็น Migration จริง ไม่งั้นข้อมูลผู้ใช้จะหาย
 */
@Database(
    entities = [Exercise::class, Routine::class, RoutineExercise::class, WorkoutSession::class, SetLog::class],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun exerciseDao(): ExerciseDao
    abstract fun routineDao(): RoutineDao
    abstract fun sessionDao(): SessionDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** Singleton: ทั้งแอปใช้ฐานข้อมูลตัวเดียวกัน */
        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "workout.db")
                    .addCallback(SeedCallback)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
    }

    /**
     * ใส่ตาราง "Full Body (Science-Based)" เมื่อฐานข้อมูลยังว่าง
     * (ใช้ onOpen แทน onCreate เพราะต้องครอบคลุมกรณีล้างฐานข้อมูลด้วย และ onOpen ทำงานก่อน query แรกเสมอ)
     */
    private object SeedCallback : Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            val isEmpty = db.query("SELECT (SELECT COUNT(*) FROM exercises) + (SELECT COUNT(*) FROM routines)").use {
                it.moveToFirst() && it.getLong(0) == 0L
            }
            if (!isEmpty) return
            db.beginTransaction()
            try {
                SeedData.insertInto(db)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }
}
