package com.chayakorn.workoutlog.data

import android.content.Context
import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chayakorn.workoutlog.domain.BackupCodec
import com.chayakorn.workoutlog.testing.FakeFolderProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** ทดสอบสำรองอัตโนมัติกับฐานข้อมูลและ DocumentsContract จริง โดยใช้โฟลเดอร์จำลอง */
@RunWith(AndroidJUnit4::class)
class AutoBackupTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = AppPrefs(context)
    private val dao = AppDatabase.get(context).sessionDao()
    private val folder = File(context.cacheDir, "fake_backup_folder")
    private val day = 86_400_000L
    private var sessionId = 0L

    @Before
    fun setUp() = runBlocking {
        folder.deleteRecursively()
        folder.mkdirs()
        FakeFolderProvider.failWrites = false
        FakeFolderProvider.truncateOnRead = false
        prefs.autoBackupFolderUri =
            DocumentsContract.buildTreeDocumentUri(FakeFolderProvider.AUTHORITY, FakeFolderProvider.ROOT_ID).toString()
        prefs.autoBackupEnabled = true
        prefs.autoBackupFailed = false
        prefs.lastBackupAt = null
        prefs.lastAutoBackupAt = null
        prefs.lastAutoBackupHash = null
        sessionId = dao.insertSession(WorkoutSession(routineId = null, startedAt = 1_000L, endedAt = 2_000L, notes = "ทดสอบ"))
    }

    @After
    fun tearDown() = runBlocking {
        prefs.autoBackupEnabled = false
        prefs.autoBackupFolderUri = null
        dao.getSession(sessionId)?.let { dao.deleteSession(it) }
        folder.deleteRecursively()
        Unit
    }

    private fun autoFiles() = folder.list().orEmpty().filter { it.startsWith("workout-log-auto-") }.sorted()

    /** runIfDue ทำงานเบื้องหลังโดยไม่รอผล จึงต้องรอจนเงื่อนไขเป็นจริง */
    private suspend fun waitUntil(condition: () -> Boolean) = withTimeout(5_000) { while (!condition()) delay(20) }

    @Test
    fun writesReadableFileAndPrunesOnlyOldAutoFiles() = runBlocking {
        (1..9).forEach { File(folder, "workout-log-auto-2020-01-0$it-0900.json").writeText("old") }
        val manual = File(folder, "workout-log-backup-2020-01-01.json").apply { writeText("keep") }

        assertTrue(AutoBackup.runNow(context).isSuccess)

        val files = autoFiles()
        assertEquals(8, files.size)
        assertEquals("workout-log-auto-2020-01-03-0900.json", files.first())
        assertTrue(manual.exists())
        val (data, error) = BackupCodec.decode(File(folder, files.last()).readText())
        assertEquals(null, error)
        assertEquals("ทดสอบ", data!!.sessions.single { it.id == sessionId }.notes)
        assertEquals(data.exportedAt, prefs.lastBackupAt)
        assertTrue(prefs.lastBackupWasAuto)
    }

    @Test
    fun runIfDueWritesOnlyAfterAWeekAndWhenDataChanged() = runBlocking {
        AutoBackup.runIfDue(context)
        waitUntil { prefs.lastAutoBackupAt != null }
        assertEquals(1, autoFiles().size)

        // ยังไม่ครบ 7 วัน
        dao.updateNotes(sessionId, "ข้อมูลใหม่")
        prefs.lastAutoBackupAt = System.currentTimeMillis() - 6 * day
        AutoBackup.runIfDue(context)
        delay(700)
        assertEquals(1, autoFiles().size)

        // ครบแล้วและข้อมูลเปลี่ยน
        prefs.lastAutoBackupAt = System.currentTimeMillis() - 7 * day
        AutoBackup.runIfDue(context)
        waitUntil { autoFiles().size == 2 && prefs.lastAutoBackupAt!! > System.currentTimeMillis() - day }

        // ครบแล้วแต่ข้อมูลเหมือนเดิม
        prefs.lastAutoBackupAt = System.currentTimeMillis() - 30 * day
        AutoBackup.runIfDue(context)
        delay(700)
        assertEquals(2, autoFiles().size)
    }

    @Test
    fun failureKeepsOldFilesFlagsErrorAndRetriesNextTime() = runBlocking {
        (1..9).forEach { File(folder, "workout-log-auto-2020-01-0$it-0900.json").writeText("old") }

        FakeFolderProvider.truncateOnRead = true
        assertTrue(AutoBackup.runNow(context).isFailure)
        FakeFolderProvider.truncateOnRead = false
        FakeFolderProvider.failWrites = true
        assertTrue(AutoBackup.runNow(context).isFailure)

        assertEquals(9, autoFiles().size) // ไฟล์เก่าอยู่ครบ และไม่มีไฟล์เสียค้าง
        assertTrue(prefs.autoBackupFailed)
        assertEquals(null, prefs.lastBackupAt)

        // เพิ่งสำรองไป แต่ครั้งล่าสุดล้มเหลว: ลองใหม่ทันทีโดยไม่รอ 7 วัน
        FakeFolderProvider.failWrites = false
        prefs.lastAutoBackupAt = System.currentTimeMillis()
        AutoBackup.runIfDue(context)
        waitUntil { !prefs.autoBackupFailed }
        waitUntil { autoFiles().size == 8 } // ไฟล์เก่าถูกลบหลังล้างธงผิดพลาด จึงต้องรอแยก
    }

    @Test
    fun missingFolderIsReportedNotThrown() = runBlocking {
        folder.deleteRecursively()
        AutoBackup.runIfDue(context)
        waitUntil { prefs.autoBackupFailed }
        assertFalse(folder.exists())
    }
}
