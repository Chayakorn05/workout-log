package com.chayakorn.workoutlog.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ทดสอบว่าอัปเดตแอปแล้วข้อมูลเดิมไม่หาย (รันบน emulator/มือถือ: gradlew connectedDebugAndroidTest)
 * ทุกครั้งที่เพิ่ม version ฐานข้อมูล ให้เพิ่มเทสต์ของ version นั้นที่นี่
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun migrate2To3_keepsWorkoutHistory() {
        // ฐานข้อมูล version 2 ที่มีข้อมูลจริง: ตาราง 1 ท่า 1 รอบ 1 เซ็ต
        helper.createDatabase(dbName, 2).apply {
            execSQL("INSERT INTO routines (id, name, description, isActive, createdAt) VALUES (1, 'Full Body', '', 1, 0)")
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (1, 'RDL', 'Hamstrings', 'HAMSTRINGS', 'GLUTES', 'Barbell', 5.0, 150, '', 0)"
            )
            execSQL(
                "INSERT INTO routine_exercises (id, routineId, exerciseId, position, targetSets, minReps, maxReps, " +
                    "targetRir, restSeconds, incrementKgOverride) VALUES (1, 1, 1, 1, 2, 6, 8, 2.0, 150, NULL)"
            )
            execSQL("INSERT INTO workout_sessions (id, routineId, startedAt, endedAt, notes) VALUES (1, 1, 1000, 2000, 'note')")
            execSQL(
                "INSERT INTO set_logs (id, sessionId, exerciseId, setOrder, isWarmup, weightKg, reps, rir, note, loggedAt) " +
                    "VALUES (1, 1, 1, 1, 0, 60.0, 8, 2.0, '', 1500)"
            )
            close()
        }

        // migrate + ตรวจว่า schema ตรงกับ version 3 ที่ Room คาดไว้ทุกตาราง
        val db = helper.runMigrationsAndValidate(dbName, 3, true)
        db.query("SELECT weightKg, reps FROM set_logs WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(60.0, it.getDouble(0), 0.0)
            assertEquals(8, it.getInt(1))
        }
        db.query("SELECT COUNT(*) FROM set_drafts").use {
            assertTrue(it.moveToFirst())
            assertEquals(0, it.getInt(0))
        }
        db.close()
    }

    @Test
    fun migrate3To4_keepsDataAndSetsRotationOrderNull() {
        // ฐานข้อมูล version 3 ที่มีข้อมูลจริง: ตาราง + ท่า + รอบ + เซ็ต
        helper.createDatabase(dbName, 3).apply {
            execSQL("INSERT INTO routines (id, name, description, isActive, createdAt) VALUES (1, 'Full Body', 'desc', 1, 100)")
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (1, 'RDL', 'Hamstrings', 'HAMSTRINGS', 'GLUTES', 'Barbell', 5.0, 150, '', 0)"
            )
            execSQL(
                "INSERT INTO routine_exercises (id, routineId, exerciseId, position, targetSets, minReps, maxReps, " +
                    "targetRir, restSeconds, incrementKgOverride) VALUES (1, 1, 1, 1, 2, 6, 8, 2.0, 150, NULL)"
            )
            execSQL("INSERT INTO workout_sessions (id, routineId, startedAt, endedAt, notes) VALUES (1, 1, 1000, 2000, 'note')")
            execSQL(
                "INSERT INTO set_logs (id, sessionId, exerciseId, setOrder, isWarmup, weightKg, reps, rir, note, loggedAt) " +
                    "VALUES (1, 1, 1, 1, 0, 60.0, 8, 2.0, '', 1500)"
            )
            close()
        }

        // migrate 3 -> 4 + ตรวจว่า schema ตรงกับ version 4 และข้อมูลเดิมอยู่ครบ
        val db = helper.runMigrationsAndValidate(dbName, 4, true)
        db.query("SELECT name, isActive, rotationOrder FROM routines WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals("Full Body", it.getString(0))
            assertEquals(1, it.getInt(1))
            assertTrue(it.isNull(2))
        }
        db.query("SELECT routineId, endedAt, notes FROM workout_sessions WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(1L, it.getLong(0))
            assertEquals(2000L, it.getLong(1))
            assertEquals("note", it.getString(2))
        }
        db.query("SELECT weightKg, reps FROM set_logs WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(60.0, it.getDouble(0), 0.0)
            assertEquals(8, it.getInt(1))
        }
        db.close()
    }

    @Test
    fun migrate4To5_renamesWideGripRowAndKeepsItsHistory() {
        helper.createDatabase(dbName, 4).apply {
            execSQL("INSERT INTO routines (id, name, description, isActive, createdAt, rotationOrder) VALUES (1, 'Full Body', '', 1, 100, NULL)")
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (6, 'Wide Grip Cable Row', 'Mid-Back & Traps', 'BACK', NULL, 'Cable', 2.5, 120, 'old', 0)"
            )
            execSQL(
                "INSERT INTO routine_exercises (id, routineId, exerciseId, position, targetSets, minReps, maxReps, " +
                    "targetRir, restSeconds, incrementKgOverride) VALUES (1, 1, 6, 6, 2, 10, 12, 1.5, 120, NULL)"
            )
            execSQL("INSERT INTO workout_sessions (id, routineId, startedAt, endedAt, notes) VALUES (1, 1, 1000, 2000, '')")
            execSQL(
                "INSERT INTO set_logs (id, sessionId, exerciseId, setOrder, isWarmup, weightKg, reps, rir, note, loggedAt) " +
                    "VALUES (1, 1, 6, 1, 0, 40.0, 11, 2.0, '', 1500)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 5, true, AppDatabase.MIGRATION_4_5)
        db.query("SELECT name, equipment, primaryGroup, defaultRestSeconds FROM exercises WHERE id = 6").use {
            assertTrue(it.moveToFirst())
            assertEquals("T-Bar Row", it.getString(0))
            assertEquals("T-Bar", it.getString(1))
            assertEquals("BACK", it.getString(2))
            assertEquals(120, it.getInt(3))
        }
        // id เดิม -> ตารางและประวัติเซ็ตยังชี้มาที่ท่าเดียวกัน
        db.query("SELECT exerciseId, position FROM routine_exercises WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(6L, it.getLong(0))
            assertEquals(6, it.getInt(1))
        }
        db.query("SELECT exerciseId, weightKg, reps FROM set_logs WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(6L, it.getLong(0))
            assertEquals(40.0, it.getDouble(1), 0.0)
            assertEquals(11, it.getInt(2))
        }
        db.close()
    }

    @Test
    fun migrate4To5_skipsWhenTBarRowAlreadyExists() {
        helper.createDatabase(dbName, 4).apply {
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (6, 'Wide Grip Cable Row', 'Mid-Back', 'BACK', NULL, 'Cable', 2.5, 120, '', 0)"
            )
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (20, 'T-Bar Row', 'Back', 'BACK', NULL, 'Machine', 2.5, 120, '', 0)"
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 5, true, AppDatabase.MIGRATION_4_5)
        db.query("SELECT name FROM exercises ORDER BY id").use {
            assertTrue(it.moveToFirst()); assertEquals("Wide Grip Cable Row", it.getString(0))
            assertTrue(it.moveToNext()); assertEquals("T-Bar Row", it.getString(0))
        }
        db.close()
    }

    @Test
    fun migrate5To6_renamesInclineBenchToDumbbellAndKeepsHistory() {
        helper.createDatabase(dbName, 5).apply {
            execSQL("INSERT INTO routines (id, name, description, isActive, createdAt, rotationOrder) VALUES (1, 'Full Body', '', 1, 100, NULL)")
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (3, 'Incline Bench Press', 'Upper Chest', 'CHEST', NULL, 'Barbell', 2.5, 120, 'old', 0)"
            )
            execSQL(
                "INSERT INTO routine_exercises (id, routineId, exerciseId, position, targetSets, minReps, maxReps, " +
                    "targetRir, restSeconds, incrementKgOverride) VALUES (1, 1, 3, 3, 2, 8, 10, 1.5, 120, NULL)"
            )
            execSQL("INSERT INTO workout_sessions (id, routineId, startedAt, endedAt, notes) VALUES (1, 1, 1000, 2000, '')")
            execSQL(
                "INSERT INTO set_logs (id, sessionId, exerciseId, setOrder, isWarmup, weightKg, reps, rir, note, loggedAt) " +
                    "VALUES (1, 1, 3, 1, 0, 24.0, 9, 2.0, '', 1500)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 6, true, AppDatabase.MIGRATION_5_6)
        db.query("SELECT name, equipment, targetMuscle, primaryGroup, defaultIncrementKg FROM exercises WHERE id = 3").use {
            assertTrue(it.moveToFirst())
            assertEquals("Incline Dumbbell Press", it.getString(0))
            assertEquals("Dumbbell", it.getString(1))
            assertEquals("Upper Chest", it.getString(2))
            assertEquals("CHEST", it.getString(3))
            assertEquals(2.5, it.getDouble(4), 0.0)
        }
        db.query("SELECT exerciseId, weightKg, reps FROM set_logs WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(3L, it.getLong(0))
            assertEquals(24.0, it.getDouble(1), 0.0)
            assertEquals(9, it.getInt(2))
        }
        db.query("SELECT exerciseId FROM routine_exercises WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(3L, it.getLong(0))
        }
        db.close()
    }

    @Test
    fun migrate5To6_skipsWhenDumbbellPressAlreadyExists() {
        helper.createDatabase(dbName, 5).apply {
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (3, 'Incline Bench Press', 'Upper Chest', 'CHEST', NULL, 'Barbell', 2.5, 120, '', 0)"
            )
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (20, 'Incline Dumbbell Press', 'Chest', 'CHEST', NULL, 'Dumbbell', 2.0, 120, '', 0)"
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 6, true, AppDatabase.MIGRATION_5_6)
        db.query("SELECT name FROM exercises ORDER BY id").use {
            assertTrue(it.moveToFirst()); assertEquals("Incline Bench Press", it.getString(0))
            assertTrue(it.moveToNext()); assertEquals("Incline Dumbbell Press", it.getString(0))
        }
        db.close()
    }

    @Test
    fun migrate6To7_addsBodyWeightTableAndKeepsData() {
        helper.createDatabase(dbName, 6).apply {
            execSQL("INSERT INTO routines (id, name, description, isActive, createdAt, rotationOrder) VALUES (1, 'Full Body', '', 1, 100, NULL)")
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (1, 'RDL', 'Hamstrings', 'HAMSTRINGS', 'GLUTES', 'Barbell', 5.0, 150, '', 0)"
            )
            execSQL(
                "INSERT INTO routine_exercises (id, routineId, exerciseId, position, targetSets, minReps, maxReps, " +
                    "targetRir, restSeconds, incrementKgOverride) VALUES (1, 1, 1, 1, 2, 6, 8, 2.0, 150, NULL)"
            )
            execSQL("INSERT INTO workout_sessions (id, routineId, startedAt, endedAt, notes) VALUES (1, 1, 1000, 2000, 'ok')")
            execSQL(
                "INSERT INTO set_logs (id, sessionId, exerciseId, setOrder, isWarmup, weightKg, reps, rir, note, loggedAt) " +
                    "VALUES (1, 1, 1, 1, 0, 80.0, 8, 2.0, '', 1500)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 7, true)
        db.query("SELECT name FROM routines WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals("Full Body", it.getString(0))
        }
        db.query("SELECT name FROM exercises WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals("RDL", it.getString(0))
        }
        db.query("SELECT weightKg, reps FROM set_logs WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(80.0, it.getDouble(0), 0.0)
            assertEquals(8, it.getInt(1))
        }

        // ทดสอบตารางใหม่ body_weight_logs และ unique index บน epochDay
        db.execSQL("INSERT INTO body_weight_logs (epochDay, weightKg, loggedAt) VALUES (20000, 72.4, 5000)")
        var duplicateRejected = false
        try {
            db.execSQL("INSERT INTO body_weight_logs (epochDay, weightKg, loggedAt) VALUES (20000, 73.0, 6000)")
        } catch (_: SQLiteConstraintException) {
            duplicateRejected = true
        }
        assertTrue(duplicateRejected)

        db.execSQL("INSERT OR REPLACE INTO body_weight_logs (epochDay, weightKg, loggedAt) VALUES (20000, 73.0, 6000)")
        db.query("SELECT COUNT(*), MAX(weightKg) FROM body_weight_logs WHERE epochDay = 20000").use {
            assertTrue(it.moveToFirst())
            assertEquals(1, it.getInt(0))
            assertEquals(73.0, it.getDouble(1), 0.0)
        }
        db.close()
    }

    @Test
    fun migrate7To8_addsIsDeloadDefaultFalseAndKeepsData() {
        helper.createDatabase(dbName, 7).apply {
            execSQL("INSERT INTO routines (id, name, description, isActive, createdAt, rotationOrder) VALUES (1, 'Full Body', '', 1, 100, NULL)")
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (1, 'RDL', 'Hamstrings', 'HAMSTRINGS', 'GLUTES', 'Barbell', 5.0, 150, '', 0)"
            )
            execSQL(
                "INSERT INTO routine_exercises (id, routineId, exerciseId, position, targetSets, minReps, maxReps, " +
                    "targetRir, restSeconds, incrementKgOverride) VALUES (1, 1, 1, 1, 2, 6, 8, 2.0, 150, NULL)"
            )
            execSQL("INSERT INTO workout_sessions (id, routineId, startedAt, endedAt, notes) VALUES (1, 1, 1000, 2000, 'ok')")
            execSQL(
                "INSERT INTO set_logs (id, sessionId, exerciseId, setOrder, isWarmup, weightKg, reps, rir, note, loggedAt) " +
                    "VALUES (1, 1, 1, 1, 0, 80.0, 8, 2.0, '', 1500)"
            )
            execSQL("INSERT INTO body_weight_logs (epochDay, weightKg, loggedAt) VALUES (20000, 72.4, 5000)")
            close()
        }

        val db = helper.runMigrationsAndValidate(
            dbName,
            8,
            true,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6,
        )
        db.query("SELECT routineId, startedAt, endedAt, notes, isDeload FROM workout_sessions WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(1L, it.getLong(0))
            assertEquals(1000L, it.getLong(1))
            assertEquals(2000L, it.getLong(2))
            assertEquals("ok", it.getString(3))
            assertEquals(0, it.getInt(4))
        }
        db.query("SELECT weightKg, reps FROM set_logs WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(80.0, it.getDouble(0), 0.0)
            assertEquals(8, it.getInt(1))
        }
        db.query("SELECT epochDay, weightKg FROM body_weight_logs WHERE epochDay = 20000").use {
            assertTrue(it.moveToFirst())
            assertEquals(20000L, it.getLong(0))
            assertEquals(72.4, it.getDouble(1), 0.0)
        }
        db.close()
    }

    @Test
    fun migrate8To9_addsCardioTableAndKeepsData() {
        helper.createDatabase(dbName, 8).apply {
            execSQL("INSERT INTO routines (id, name, description, isActive, createdAt, rotationOrder) VALUES (1, 'Full Body', '', 1, 100, NULL)")
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (1, 'RDL', 'Hamstrings', 'HAMSTRINGS', 'GLUTES', 'Barbell', 5.0, 150, '', 0)"
            )
            execSQL(
                "INSERT INTO routine_exercises (id, routineId, exerciseId, position, targetSets, minReps, maxReps, " +
                    "targetRir, restSeconds, incrementKgOverride) VALUES (1, 1, 1, 1, 2, 6, 8, 2.0, 150, NULL)"
            )
            execSQL("INSERT INTO workout_sessions (id, routineId, startedAt, endedAt, notes, isDeload) VALUES (1, 1, 1000, 2000, 'ok', 1)")
            execSQL(
                "INSERT INTO set_logs (id, sessionId, exerciseId, setOrder, isWarmup, weightKg, reps, rir, note, loggedAt) " +
                    "VALUES (1, 1, 1, 1, 0, 80.0, 8, 2.0, '', 1500)"
            )
            execSQL("INSERT INTO body_weight_logs (epochDay, weightKg, loggedAt) VALUES (20000, 72.4, 5000)")
            close()
        }

        val db = helper.runMigrationsAndValidate(
            dbName,
            9,
            true,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6,
        )
        db.query("SELECT notes, isDeload FROM workout_sessions WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals("ok", it.getString(0))
            assertEquals(1, it.getInt(1))
        }
        db.query("SELECT weightKg, reps FROM set_logs WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(80.0, it.getDouble(0), 0.0)
            assertEquals(8, it.getInt(1))
        }
        db.query("SELECT epochDay, weightKg FROM body_weight_logs WHERE epochDay = 20000").use {
            assertTrue(it.moveToFirst())
            assertEquals(20000L, it.getLong(0))
            assertEquals(72.4, it.getDouble(1), 0.0)
        }

        // ทดสอบตารางใหม่ cardio_logs
        db.execSQL(
            "INSERT INTO cardio_logs (type, startedAt, durationSeconds, intensity, distanceKm, avgHeartRate, machineKcal, note, loggedAt) " +
                "VALUES ('TREADMILL', 10000, 1800, 'MODERATE', 4.5, 145, 290, 'zone 2', 12000)"
        )
        db.query("SELECT type, durationSeconds, intensity, distanceKm, avgHeartRate, machineKcal, note FROM cardio_logs").use {
            assertTrue(it.moveToFirst())
            assertEquals("TREADMILL", it.getString(0))
            assertEquals(1800, it.getInt(1))
            assertEquals("MODERATE", it.getString(2))
            assertEquals(4.5, it.getDouble(3), 0.0)
            assertEquals(145, it.getInt(4))
            assertEquals(290, it.getInt(5))
            assertEquals("zone 2", it.getString(6))
        }
        db.close()
    }

    @Test
    fun migrate9To10_addsSessionExercisesTableAndKeepsData() {
        helper.createDatabase(dbName, 9).apply {
            execSQL("INSERT INTO routines (id, name, description, isActive, createdAt, rotationOrder) VALUES (1, 'Full Body', '', 1, 100, NULL)")
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (1, 'RDL', 'Hamstrings', 'HAMSTRINGS', 'GLUTES', 'Barbell', 5.0, 150, '', 0)"
            )
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (2, 'Leg Curl', 'Hamstrings', 'HAMSTRINGS', NULL, 'Machine', 2.5, 90, '', 0)"
            )
            execSQL(
                "INSERT INTO routine_exercises (id, routineId, exerciseId, position, targetSets, minReps, maxReps, " +
                    "targetRir, restSeconds, incrementKgOverride) VALUES (1, 1, 1, 1, 2, 6, 8, 2.0, 150, NULL)"
            )
            execSQL("INSERT INTO workout_sessions (id, routineId, startedAt, endedAt, notes, isDeload) VALUES (1, 1, 1000, NULL, 'ok', 0)")
            execSQL(
                "INSERT INTO set_logs (id, sessionId, exerciseId, setOrder, isWarmup, weightKg, reps, rir, note, loggedAt) " +
                    "VALUES (1, 1, 1, 1, 0, 80.0, 8, 2.0, '', 1500)"
            )
            execSQL("INSERT INTO body_weight_logs (epochDay, weightKg, loggedAt) VALUES (20000, 72.4, 5000)")
            execSQL(
                "INSERT INTO cardio_logs (type, startedAt, durationSeconds, intensity, distanceKm, avgHeartRate, machineKcal, note, loggedAt) " +
                    "VALUES ('TREADMILL', 10000, 1800, 'MODERATE', 4.5, 145, 290, 'zone 2', 12000)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            dbName,
            10,
            true,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6,
        )
        db.query("SELECT notes, isDeload FROM workout_sessions WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals("ok", it.getString(0))
            assertEquals(0, it.getInt(1))
        }
        db.query("SELECT weightKg, reps FROM set_logs WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(80.0, it.getDouble(0), 0.0)
            assertEquals(8, it.getInt(1))
        }
        db.query("SELECT epochDay, weightKg FROM body_weight_logs WHERE epochDay = 20000").use {
            assertTrue(it.moveToFirst())
            assertEquals(20000L, it.getLong(0))
            assertEquals(72.4, it.getDouble(1), 0.0)
        }
        db.query("SELECT type, durationSeconds FROM cardio_logs").use {
            assertTrue(it.moveToFirst())
            assertEquals("TREADMILL", it.getString(0))
            assertEquals(1800, it.getInt(1))
        }

        // ทดสอบตารางใหม่ session_exercises และ composite primary key (sessionId, exerciseId)
        db.execSQL(
            "INSERT INTO session_exercises (sessionId, exerciseId, replacesExerciseId, targetSets, minReps, maxReps, targetRir, restSeconds, addedAt) " +
                "VALUES (1, 2, 1, 3, 8, 12, 2.0, 90, 5000)"
        )
        db.query(
            "SELECT sessionId, exerciseId, replacesExerciseId, targetSets, minReps, maxReps, targetRir, restSeconds, addedAt " +
                "FROM session_exercises WHERE sessionId = 1 AND exerciseId = 2"
        ).use {
            assertTrue(it.moveToFirst())
            assertEquals(1L, it.getLong(0))
            assertEquals(2L, it.getLong(1))
            assertEquals(1L, it.getLong(2))
            assertEquals(3, it.getInt(3))
            assertEquals(8, it.getInt(4))
            assertEquals(12, it.getInt(5))
            assertEquals(2.0, it.getDouble(6), 0.0)
            assertEquals(90, it.getInt(7))
            assertEquals(5000L, it.getLong(8))
        }
        db.close()
    }

    @Test
    fun roomOpensMigratedDatabase_andDraftsWork() = runBlocking {
        helper.createDatabase(dbName, 2).apply {
            execSQL("INSERT INTO routines (id, name, description, isActive, createdAt) VALUES (1, 'Full Body', '', 1, 0)")
            execSQL("INSERT INTO workout_sessions (id, routineId, startedAt, endedAt, notes) VALUES (5, 1, 1000, NULL, '')")
            close()
        }
        // เปิดด้วย Room จริง (ผ่าน migration 2→3→4→5→6→7→8 ของแอป) แล้วใช้งาน draft, rotationOrder และ bodyWeightDao
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6)
            .build()
        val sessionDao = room.sessionDao()
        val unfinished = sessionDao.getUnfinishedSession()
        assertEquals(5L, unfinished?.id)
        assertEquals(false, unfinished?.isDeload)
        sessionDao.replaceDrafts(5, 1, listOf(SetDraft(5, 1, 0, false, "60", "8", 2.0, null)))
        assertEquals("60", sessionDao.getDrafts(5).single().weightText)

        val routineDao = room.routineDao()
        assertNull(routineDao.getRoutine(1)?.rotationOrder)
        routineDao.setRotation(listOf(1))
        assertEquals(1, routineDao.getRoutine(1)?.rotationOrder)

        val bwDao = room.bodyWeightDao()
        bwDao.upsert(BodyWeightLog(epochDay = 20_000L, weightKg = 72.4, loggedAt = 1000L))
        bwDao.upsert(BodyWeightLog(epochDay = 20_000L, weightKg = 72.1, loggedAt = 2000L))
        val weights = bwDao.getAll()
        assertEquals(1, weights.size)
        assertEquals(72.1, weights.single().weightKg, 0.0)

        val cardioDao = room.cardioDao()
        cardioDao.insert(
            CardioLog(
                type = CardioType.WALK,
                startedAt = 3000L,
                durationSeconds = 1800,
                intensity = CardioIntensity.LIGHT,
                loggedAt = 4000L,
            )
        )
        assertEquals(1, cardioDao.getAll().size)
        room.close()
    }

    @Test
    fun migrate10To11_addsExerciseGoalsAndBodyMeasurementsAndKeepsData() {
        helper.createDatabase(dbName, 10).apply {
            execSQL("INSERT INTO routines (id, name, description, isActive, createdAt, rotationOrder) VALUES (1, 'Full Body', '', 1, 100, NULL)")
            execSQL(
                "INSERT INTO exercises (id, name, targetMuscle, primaryGroup, secondaryGroup, equipment, " +
                    "defaultIncrementKg, defaultRestSeconds, formNotes, isArchived) " +
                    "VALUES (1, 'RDL', 'Hamstrings', 'HAMSTRINGS', 'GLUTES', 'Barbell', 5.0, 150, '', 0)"
            )
            execSQL("INSERT INTO workout_sessions (id, routineId, startedAt, endedAt, notes, isDeload) VALUES (1, 1, 1000, 2000, 'ok', 0)")
            execSQL(
                "INSERT INTO set_logs (id, sessionId, exerciseId, setOrder, isWarmup, weightKg, reps, rir, note, loggedAt) " +
                    "VALUES (1, 1, 1, 1, 0, 80.0, 8, 2.0, '', 1500)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(
            dbName,
            11,
            true,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6,
        )
        db.query("SELECT weightKg, reps FROM set_logs WHERE id = 1").use {
            assertTrue(it.moveToFirst())
            assertEquals(80.0, it.getDouble(0), 0.0)
            assertEquals(8, it.getInt(1))
        }

        // ทดสอบเขียนตารางใหม่ exercise_goals และ body_measurements
        db.execSQL("INSERT INTO exercise_goals (exerciseId, weightKg, reps, createdAt) VALUES (1, 100.0, 8, 5000)")
        db.query("SELECT exerciseId, weightKg, reps FROM exercise_goals").use {
            assertTrue(it.moveToFirst())
            assertEquals(1L, it.getLong(0))
            assertEquals(100.0, it.getDouble(1), 0.0)
            assertEquals(8, it.getInt(2))
        }

        db.execSQL("INSERT INTO body_measurements (type, epochDay, valueCm, loggedAt) VALUES ('WAIST', 20000, 80.5, 5000)")
        var duplicateRejected = false
        try {
            db.execSQL("INSERT INTO body_measurements (type, epochDay, valueCm, loggedAt) VALUES ('WAIST', 20000, 81.0, 6000)")
        } catch (_: SQLiteConstraintException) {
            duplicateRejected = true
        }
        assertTrue(duplicateRejected)
        db.close()
    }
}
