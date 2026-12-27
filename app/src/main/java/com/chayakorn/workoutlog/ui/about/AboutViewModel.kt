package com.chayakorn.workoutlog.ui.about

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.data.AutoBackup
import com.chayakorn.workoutlog.data.BackupFiles
import com.chayakorn.workoutlog.data.BackupManager
import com.chayakorn.workoutlog.data.CsvFiles
import com.chayakorn.workoutlog.domain.BackupCodec
import com.chayakorn.workoutlog.domain.BackupData
import com.chayakorn.workoutlog.domain.CsvExportType
import com.chayakorn.workoutlog.domain.DeloadAdvisor
import com.chayakorn.workoutlog.domain.Format
import com.chayakorn.workoutlog.domain.Sex
import com.chayakorn.workoutlog.timer.RestTimerController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.LocalDate

data class AboutBackupUiState(
    val busy: Boolean = false,
    val pendingImport: BackupData? = null,
    val message: String? = null,
    val sessionCount: Int = 0,
    val setCount: Int = 0,
    val lastBackupAt: Long? = null,
    val lastBackupWasAuto: Boolean = false,
    val autoBackupEnabled: Boolean = false,
    val autoBackupFolderUri: String? = null,
    val autoBackupFolderLabel: String = "",
    val autoBackupFailed: Boolean = false,
    val isDeloadActive: Boolean = false,
    val deloadDaysRemaining: Int = 0,
    val csvSetCount: Int = 0,
    val csvCardioCount: Int = 0,
    val csvBodyCount: Int = 0,
) {
    val hasAutoBackupFolder: Boolean get() = !autoBackupFolderUri.isNullOrBlank()
}

class AboutViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)
    private val resolver = app.contentResolver
    private val prefs = AppPrefs(app)

    private data class ActionState(
        val busy: Boolean = false,
        val pendingImport: BackupData? = null,
        val message: String? = null,
    )

    private data class AutoBackupPrefsState(
        val lastBackupAt: Long? = null,
        val lastBackupWasAuto: Boolean = false,
        val autoBackupEnabled: Boolean = false,
        val autoBackupFolderUri: String? = null,
        val autoBackupFailed: Boolean = false,
    )

    private val actionState = MutableStateFlow(ActionState())

    private val autoBackupPrefsState = combine(
        prefs.observeLastBackupAt(),
        prefs.observeLastBackupWasAuto(),
        prefs.observeAutoBackupEnabled(),
        prefs.observeAutoBackupFolderUri(),
        prefs.observeAutoBackupFailed(),
    ) { lastAt, wasAuto, enabled, folderUri, failed ->
        AutoBackupPrefsState(
            lastBackupAt = lastAt,
            lastBackupWasAuto = wasAuto,
            autoBackupEnabled = enabled,
            autoBackupFolderUri = folderUri,
            autoBackupFailed = failed,
        )
    }

    private data class CsvCounts(
        val sets: Int = 0,
        val cardio: Int = 0,
        val body: Int = 0,
    )

    private val csvCountsFlow = combine(
        db.backupDao().observeAllFinishedSetLogCount(),
        db.backupDao().observeCardioLogCount(),
        db.backupDao().observeBodyEntryCount(),
    ) { sets, cardio, body -> CsvCounts(sets = sets, cardio = cardio, body = body) }

    val uiState: StateFlow<AboutBackupUiState> = combine(
        combine(
            actionState,
            db.backupDao().observeSessionCount(),
            db.backupDao().observeAllFinishedSetLogCount(),
            autoBackupPrefsState,
            prefs.observeDeloadStartEpochDay(),
        ) { action, sessions, sets, ab, deloadStart ->
            val todayEpochDay = LocalDate.now().toEpochDay()
            AboutBackupUiState(
                busy = action.busy,
                pendingImport = action.pendingImport,
                message = action.message,
                sessionCount = sessions,
                setCount = sets,
                lastBackupAt = ab.lastBackupAt,
                lastBackupWasAuto = ab.lastBackupWasAuto,
                autoBackupEnabled = ab.autoBackupEnabled,
                autoBackupFolderUri = ab.autoBackupFolderUri,
                autoBackupFolderLabel = AutoBackup.folderLabel(ab.autoBackupFolderUri),
                autoBackupFailed = ab.autoBackupFailed,
                isDeloadActive = DeloadAdvisor.isDeloadActive(deloadStart, todayEpochDay),
                deloadDaysRemaining = DeloadAdvisor.deloadDaysRemaining(deloadStart, todayEpochDay),
            )
        },
        csvCountsFlow,
    ) { state, csv ->
        state.copy(
            csvSetCount = csv.sets,
            csvCardioCount = csv.cardio,
            csvBodyCount = csv.body,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AboutBackupUiState())

    fun exportCsvTo(type: CsvExportType, uri: Uri) {
        if (actionState.value.busy) return
        actionState.update { it.copy(busy = true) }
        viewModelScope.launch {
            val resultMessage = try {
                val count = CsvFiles.exportToUri(getApplication(), type, uri)
                "ส่งออก CSV แล้ว (${Format.grouped(count.toLong())} ${type.unitLabel})"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "ส่งออกไม่สำเร็จ: ${e.message ?: "เกิดข้อผิดพลาด"}"
            }
            actionState.update { it.copy(busy = false, message = resultMessage) }
        }
    }

    fun exportTo(uri: Uri) {
        if (actionState.value.busy) return
        actionState.update { it.copy(busy = true) }
        viewModelScope.launch {
            val resultMessage = try {
                val data = BackupFiles.exportToUri(getApplication(), uri)
                "ส่งออกข้อมูลแล้ว (${Format.grouped(data.sessions.size.toLong())} รอบ · ${Format.grouped(data.setLogs.size.toLong())} เซ็ต)"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "ส่งออกไม่สำเร็จ: ${e.message ?: "เกิดข้อผิดพลาด"}"
            }
            actionState.update { it.copy(busy = false, message = resultMessage) }
        }
    }

    fun prepareImportFrom(uri: Uri) {
        if (actionState.value.busy) return
        actionState.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    resolver.openInputStream(uri)?.use { readBoundedUtf8(it) }
                        ?: throw IllegalStateException("ไม่สามารถเปิดไฟล์ที่เลือกได้")
                }
                // ไฟล์ที่มีประวัติหลายปีใช้เวลาแปลงเป็นวินาที ห้ามทำบน main thread
                val (data, err) = withContext(Dispatchers.Default) { BackupCodec.decode(text) }
                if (data != null) {
                    actionState.update { it.copy(busy = false, pendingImport = data) }
                } else {
                    actionState.update { it.copy(busy = false, message = err ?: "ไฟล์สำรองไม่ถูกต้อง") }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionState.update { it.copy(busy = false, message = "อ่านไฟล์ไม่สำเร็จ: ${e.message ?: "เกิดข้อผิดพลาด"}") }
            } catch (e: OutOfMemoryError) {
                actionState.update { it.copy(busy = false, message = "อ่านไฟล์ไม่สำเร็จ: ไฟล์ใหญ่เกินหน่วยความจำของเครื่อง") }
            }
        }
    }

    fun confirmImport() {
        val data = actionState.value.pendingImport ?: return
        actionState.update { it.copy(pendingImport = null, busy = true) }
        RestTimerController.skip()
        viewModelScope.launch {
            val msg = try {
                withContext(Dispatchers.IO) { BackupManager.restore(db, data) }
                // ไฟล์เวอร์ชันเก่าไม่มี settings, deload หรือโปรไฟล์ ให้คงค่าเดิมในเครื่องไว้
                data.settings?.let { settings ->
                    prefs.goalWeightKg = settings.goalWeightKg
                    settings.weeklyGoal?.let { prefs.weeklyGoal = it }
                    settings.deload?.let { deload ->
                        prefs.deloadStartEpochDay = deload.startEpochDay
                        prefs.deloadSnoozeUntilEpochDay = deload.snoozeUntilEpochDay
                    }
                    settings.weeklyCardioGoalMinutes?.let { prefs.weeklyCardioGoalMinutes = it }
                    settings.profile?.let { profile ->
                        prefs.heightCm = profile.heightCm
                        prefs.birthYear = profile.birthYear
                        prefs.sex = profile.sex?.let { runCatching { Sex.valueOf(it) }.getOrNull() }
                    }
                }
                prefs.lastBackupAt = data.exportedAt
                prefs.lastBackupWasAuto = false
                "กู้คืนข้อมูลสำเร็จ (${Format.grouped(data.sessions.size.toLong())} รอบ · ${Format.grouped(data.setLogs.size.toLong())} เซ็ต)"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "กู้คืนไม่สำเร็จ: ${e.message ?: "เกิดข้อผิดพลาด"}"
            }
            actionState.update { it.copy(busy = false, message = msg) }
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        if (enabled) {
            if (prefs.autoBackupFolderUri.isNullOrBlank()) return
            prefs.autoBackupEnabled = true
            AutoBackup.runIfDue(getApplication())
        } else {
            prefs.autoBackupEnabled = false
            prefs.autoBackupFailed = false
        }
    }

    fun onAutoBackupFolderSelected(uri: Uri) {
        if (actionState.value.busy) return
        actionState.update { it.copy(busy = true) }
        viewModelScope.launch {
            val resultMessage = try {
                withContext(Dispatchers.IO) {
                    AutoBackup.setFolder(getApplication(), uri)
                }
                formatAutoBackupResult(AutoBackup.runNow(getApplication()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "ตั้งค่าโฟลเดอร์ไม่สำเร็จ: ${e.message ?: "เกิดข้อผิดพลาด"}"
            }
            actionState.update { it.copy(busy = false, message = resultMessage) }
        }
    }

    fun runAutoBackupNow() {
        if (actionState.value.busy) return
        actionState.update { it.copy(busy = true) }
        viewModelScope.launch {
            val resultMessage = try {
                formatAutoBackupResult(AutoBackup.runNow(getApplication()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "สำรองอัตโนมัติไม่สำเร็จ: ${e.message ?: "เกิดข้อผิดพลาด"}"
            }
            actionState.update { it.copy(busy = false, message = resultMessage) }
        }
    }

    private fun formatAutoBackupResult(result: Result<BackupData?>): String =
        result.fold(
            onSuccess = { data ->
                if (data != null) {
                    "สำรองอัตโนมัติแล้ว (${Format.grouped(data.sessions.size.toLong())} รอบ · ${Format.grouped(data.setLogs.size.toLong())} เซ็ต)"
                } else {
                    "ยังไม่มีข้อมูลสำหรับสำรอง"
                }
            },
            onFailure = { e ->
                "สำรองอัตโนมัติไม่สำเร็จ: ${e.message ?: "เกิดข้อผิดพลาด"}"
            },
        )

    fun cancelImport() {
        actionState.update { it.copy(pendingImport = null) }
    }

    /** เริ่มสัปดาห์ deload 7 วันตั้งแต่วันนี้ */
    fun startDeload() {
        prefs.startDeload(LocalDate.now().toEpochDay())
    }

    /** จบสัปดาห์ deload ก่อนกำหนด */
    fun endDeload() {
        prefs.endDeload()
    }

    fun clearMessage() {
        actionState.update { it.copy(message = null) }
    }

    private fun readBoundedUtf8(input: java.io.InputStream): String {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(chunk)
            if (read <= 0) break
            total += read
            if (total > MAX_IMPORT_BYTES) {
                throw IllegalArgumentException("ไฟล์ใหญ่เกินไป (จำกัดไม่เกิน $MAX_IMPORT_MB MB)")
            }
            buffer.write(chunk, 0, read)
        }
        return buffer.toString(Charsets.UTF_8.name())
    }

    companion object {
        /** ต้องมากกว่าไฟล์ที่แอปส่งออกได้จริง ไม่งั้นจะสำรองได้แต่กู้คืนไม่ได้ (ประวัติ 5 ปี ≈ 5 MB, แบบเดิมก่อน 1.26 ≈ 9 MB) */
        private const val MAX_IMPORT_MB = 40
        private const val MAX_IMPORT_BYTES = MAX_IMPORT_MB * 1024 * 1024
    }
}
