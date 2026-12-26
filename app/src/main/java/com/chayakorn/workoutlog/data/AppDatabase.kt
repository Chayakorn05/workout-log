package com.chayakorn.workoutlog.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * ฐานข้อมูล SQLite ในเครื่อง (ไฟล์ workout.db) ทำงานออฟไลน์ 100%
 *
 * ประวัติ version (schema ของทุก version export ไว้ที่ app/schemas):
 *  1 = แอป v0.1 (ตาราง exercises/workout_sets แบบเก่า) -> ล้างทิ้ง ไม่ย้ายข้อมูล
 *  2 = โครงสร้างตาม requirement (v0.2 – v1.0)
 *  3 = เพิ่มตาราง set_drafts (ค่าที่กรอกค้างระหว่างซ้อม) -> AutoMigration 2→3 ข้อมูลเดิมอยู่ครบ
 *  4 = เพิ่มคอลัมน์ rotationOrder ใน routines (รอบสลับตารางอัตโนมัติ) -> AutoMigration 3→4 ข้อมูลเดิมอยู่ครบ
 *  5 = schema เท่าเดิม เปลี่ยนชื่อท่า "Wide Grip Cable Row" เป็น "T-Bar Row" (ท่าที่ซ้อมจริง) -> [MIGRATION_4_5]
 *      id ของท่าไม่เปลี่ยน ประวัติเซ็ตเดิมจึงย้ายมาอยู่ใต้ชื่อใหม่ทั้งหมด
 *  6 = schema เท่าเดิม เปลี่ยนชื่อท่า "Incline Bench Press" เป็น "Incline Dumbbell Press" (ท่าที่ซ้อมจริง) -> [MIGRATION_5_6]
 *  7 = เพิ่มตาราง body_weight_logs (น้ำหนักตัว) -> AutoMigration 6→7 ข้อมูลเดิมอยู่ครบ
 *  8 = เพิ่มคอลัมน์ isDeload ใน workout_sessions (ค่าเริ่มต้น 0) -> AutoMigration 7→8 ข้อมูลเดิมอยู่ครบ
 *  9 = เพิ่มตาราง cardio_logs (คาร์ดิโอ) -> AutoMigration 8→9 ข้อมูลเดิมอยู่ครบ
 * 10 = เพิ่มตาราง session_exercises (สลับท่า/เพิ่มท่าเฉพาะรอบซ้อม) -> AutoMigration 9→10 ข้อมูลเดิมอยู่ครบ
 * 11 = เพิ่มตาราง exercise_goals (เป้าน้ำหนักต่อท่า) และ body_measurements (วัดสัดส่วน) -> AutoMigration 10→11 ข้อมูลเดิมอยู่ครบ
 *
 * กฎเมื่อแก้ Entity ในอนาคต: เพิ่ม version + เพิ่ม AutoMigration (หรือ Migration ที่เขียนเอง)
 * + เพิ่มเทสต์ใน androidTest/MigrationTest ห้ามใช้ fallbackToDestructiveMigration กับ version ที่มีผู้ใช้แล้ว
 */
@Database(
    entities = [
        Exercise::class,
        Routine::class,
        RoutineExercise::class,
        WorkoutSession::class,
        SetLog::class,
        SetDraft::class,
        SessionExercise::class,
        BodyWeightLog::class,
        CardioLog::class,
        ExerciseGoal::class,
        BodyMeasurement::class,
    ],
    version = 11,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
        AutoMigration(from = 8, to = 9),
        AutoMigration(from = 9, to = 10),
        AutoMigration(from = 10, to = 11),
    ],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun exerciseDao(): ExerciseDao
    abstract fun routineDao(): RoutineDao
    abstract fun sessionDao(): SessionDao
    abstract fun backupDao(): BackupDao
    abstract fun bodyWeightDao(): BodyWeightDao
    abstract fun cardioDao(): CardioDao
    abstract fun exerciseGoalDao(): ExerciseGoalDao
    abstract fun bodyMeasurementDao(): BodyMeasurementDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /**
         * 4 → 5: เปลี่ยนชื่อท่าในตารางเริ่มต้น "Wide Grip Cable Row" เป็น "T-Bar Row"
         * (ผู้ใช้ซ้อม T-Bar Row มาตลอดแต่บันทึกในชื่อเดิม) · ข้ามถ้ามีท่าชื่อ "T-Bar Row" อยู่แล้ว
         * · ไม่ใช่บาร์เบลปกติ (ใส่แผ่นปลายเดียว) จึงใช้อุปกรณ์ "T-Bar" เพื่อไม่ให้ตัวช่วย Warm-up คำนวณแผ่นต่อข้าง
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    UPDATE exercises
                    SET name = ?, targetMuscle = ?, equipment = ?, formNotes = ?
                    WHERE name = ?
                      AND NOT EXISTS (SELECT 1 FROM exercises WHERE name = ?)
                    """.trimIndent(),
                    arrayOf<Any>(
                        SeedData.T_BAR_ROW, SeedData.T_BAR_ROW_TARGET, SeedData.T_BAR_ROW_EQUIPMENT,
                        SeedData.T_BAR_ROW_FORM_NOTES, SeedData.OLD_WIDE_GRIP_ROW, SeedData.T_BAR_ROW,
                    ),
                )
            }
        }

        /**
         * 5 → 6: เปลี่ยนชื่อท่า "Incline Bench Press" เป็น "Incline Dumbbell Press"
         * (ผู้ใช้เล่นดัมเบลมาตลอดแต่บันทึกในชื่อบาร์เบล) · id เดิม ประวัติอยู่ครบ · ข้ามถ้ามีท่าชื่อใหม่อยู่แล้ว
         * · อุปกรณ์เป็น "Dumbbell" ตัวช่วย Warm-up จึงไม่คิดแผ่นต่อข้างของบาร์
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    UPDATE exercises
                    SET name = ?, equipment = ?, formNotes = ?
                    WHERE name = ?
                      AND NOT EXISTS (SELECT 1 FROM exercises WHERE name = ?)
                    """.trimIndent(),
                    arrayOf<Any>(
                        SeedData.INCLINE_DB_PRESS, SeedData.INCLINE_DB_PRESS_EQUIPMENT,
                        SeedData.INCLINE_DB_PRESS_FORM_NOTES, SeedData.OLD_INCLINE_BENCH, SeedData.INCLINE_DB_PRESS,
                    ),
                )
            }
        }

        /** Singleton: ทั้งแอปใช้ฐานข้อมูลตัวเดียวกัน */
        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "workout.db")
                    .addCallback(SeedCallback)
                    .addMigrations(MIGRATION_4_5, MIGRATION_5_6)
                    // ล้างได้เฉพาะฐานข้อมูลของ v0.1 (ไม่เข้ากับโครงสร้างใหม่) version อื่นต้องมี migration
                    .fallbackToDestructiveMigrationFrom(dropAllTables = false, 1)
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
