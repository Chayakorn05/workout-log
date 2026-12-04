package com.chayakorn.workoutlog.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * ฐานข้อมูล SQLite ในเครื่อง (ไฟล์ workout.db) ทำงานออฟไลน์ 100%
 *
 * ประวัติ version (schema ของทุก version export ไว้ที่ app/schemas):
 *  1 = แอป v0.1 (ตาราง exercises/workout_sets แบบเก่า) -> ล้างทิ้ง ไม่ย้ายข้อมูล
 *  2 = โครงสร้างตาม requirement (v0.2 – v1.0)
 *  3 = เพิ่มตาราง set_drafts (ค่าที่กรอกค้างระหว่างซ้อม) -> AutoMigration 2→3 ข้อมูลเดิมอยู่ครบ
 *  4 = เพิ่มคอลัมน์ rotationOrder ใน routines (รอบสลับตารางอัตโนมัติ) -> AutoMigration 3→4 ข้อมูลเดิมอยู่ครบ
 *
 * กฎเมื่อแก้ Entity ในอนาคต: เพิ่ม version + เพิ่ม AutoMigration (หรือ Migration ที่เขียนเอง)
 * + เพิ่มเทสต์ใน androidTest/MigrationTest ห้ามใช้ fallbackToDestructiveMigration กับ version ที่มีผู้ใช้แล้ว
 */
@Database(
    entities = [Exercise::class, Routine::class, RoutineExercise::class, WorkoutSession::class, SetLog::class, SetDraft::class],
    version = 4,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
    ],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun exerciseDao(): ExerciseDao
    abstract fun routineDao(): RoutineDao
    abstract fun sessionDao(): SessionDao
    abstract fun backupDao(): BackupDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /** Singleton: ทั้งแอปใช้ฐานข้อมูลตัวเดียวกัน */
        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "workout.db")
                    .addCallback(SeedCallback)
                    // ล้างได้เฉพาะฐานข้อมูลของ v0.1 (ไม่เข้ากับโครงสร้างใหม่) version อื่นต้องมี migration
                    .fallbackToDestructiveMigrationFrom(1)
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
