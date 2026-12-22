package com.chayakorn.workoutlog.ui.about

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.BuildConfig
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.AppPrefs
import com.chayakorn.workoutlog.data.BackupManager
import com.chayakorn.workoutlog.domain.BackupCodec
import com.chayakorn.workoutlog.domain.BackupData
import com.chayakorn.workoutlog.domain.BackupDeload
import com.chayakorn.workoutlog.domain.BackupProfile
import com.chayakorn.workoutlog.domain.BackupSettings
import com.chayakorn.workoutlog.domain.Sex
import com.chayakorn.workoutlog.timer.RestTimerController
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

data class AboutBackupUiState(
    val busy: Boolean = false,
    val pendingImport: BackupData? = null,
    val message: String? = null,
    val sessionCount: Int = 0,
    val setCount: Int = 0,
)

class AboutViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)
    private val resolver = app.contentResolver
    private val prefs = AppPrefs(app)

    private data class ActionState(
        val busy: Boolean = false,
        val pendingImport: BackupData? = null,
        val message: String? = null,
    )

    private val actionState = MutableStateFlow(ActionState())

    val uiState: StateFlow<AboutBackupUiState> = combine(
        actionState,
        db.backupDao().observeSessionCount(),
        db.backupDao().observeSetLogCount(),
    ) { action, sessions, sets ->
        AboutBackupUiState(
            busy = action.busy,
            pendingImport = action.pendingImport,
            message = action.message,
            sessionCount = sessions,
            setCount = sets,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AboutBackupUiState())

    fun exportTo(uri: Uri) {
        if (actionState.value.busy) return
        actionState.update { it.copy(busy = true) }
        viewModelScope.launch {
            val resultMessage = try {
                val data = withContext(Dispatchers.IO) {
                    val exported = BackupManager.export(
                        db,
                        BuildConfig.VERSION_NAME,
                        settings = BackupSettings(
                            goalWeightKg = prefs.goalWeightKg,
                            weeklyGoal = prefs.weeklyGoal,
                            deload = BackupDeload(
                                startEpochDay = prefs.deloadStartEpochDay,
                                snoozeUntilEpochDay = prefs.deloadSnoozeUntilEpochDay,
                            ),
                            weeklyCardioGoalMinutes = prefs.weeklyCardioGoalMinutes,
                            profile = BackupProfile(
                                heightCm = prefs.heightCm,
                                birthYear = prefs.birthYear,
                                sex = prefs.sex?.name,
                            ),
                        ),
                    )
                    val json = BackupCodec.encode(exported)
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("ไม่สามารถเปิดไฟล์ปลายทางเพื่อเขียนได้")
                    exported
                }
                "ส่งออกข้อมูลแล้ว (${data.sessions.size} รอบ · ${data.setLogs.size} เซ็ต)"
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
                val (data, err) = BackupCodec.decode(text)
                if (data != null) {
                    actionState.update { it.copy(busy = false, pendingImport = data) }
                } else {
                    actionState.update { it.copy(busy = false, message = err ?: "ไฟล์สำรองไม่ถูกต้อง") }
                }
            } catch (e: Exception) {
                actionState.update { it.copy(busy = false, message = "อ่านไฟล์ไม่สำเร็จ: ${e.message ?: "เกิดข้อผิดพลาด"}") }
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
                "กู้คืนข้อมูลสำเร็จ (${data.sessions.size} รอบ · ${data.setLogs.size} เซ็ต)"
            } catch (e: Exception) {
                "กู้คืนไม่สำเร็จ: ${e.message ?: "เกิดข้อผิดพลาด"}"
            }
            actionState.update { it.copy(busy = false, message = msg) }
        }
    }

    fun cancelImport() {
        actionState.update { it.copy(pendingImport = null) }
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
                throw IllegalArgumentException("ไฟล์ใหญ่เกินไป (จำกัดไม่เกิน 10 MB)")
            }
            buffer.write(chunk, 0, read)
        }
        return buffer.toString(Charsets.UTF_8.name())
    }

    companion object {
        private const val MAX_IMPORT_BYTES = 10 * 1024 * 1024
    }
}
