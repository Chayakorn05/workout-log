package com.chayakorn.workoutlog.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
            it.moveToFirst()
            assertEquals(60.0, it.getDouble(0), 0.0)
            assertEquals(8, it.getInt(1))
        }
        db.query("SELECT COUNT(*) FROM set_drafts").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
        db.close()
    }

    @Test
    fun roomOpensMigratedDatabase_andDraftsWork() = runBlocking {
        helper.createDatabase(dbName, 2).apply {
            execSQL("INSERT INTO workout_sessions (id, routineId, startedAt, endedAt, notes) VALUES (5, NULL, 1000, NULL, '')")
            close()
        }
        // เปิดด้วย Room จริง (ใช้ migration ของแอป) แล้วใช้งานตาราง draft
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbName).build()
        val dao = room.sessionDao()
        assertEquals(5L, dao.getUnfinishedSession()?.id)
        dao.replaceDrafts(5, 1, listOf(SetDraft(5, 1, 0, false, "60", "8", 2.0, null)))
        assertEquals("60", dao.getDrafts(5).single().weightText)
        room.close()
    }
}
