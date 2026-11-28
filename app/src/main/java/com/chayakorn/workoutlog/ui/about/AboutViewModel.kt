package com.chayakorn.workoutlog.ui.about

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chayakorn.workoutlog.BuildConfig
import com.chayakorn.workoutlog.data.AppDatabase
import com.chayakorn.workoutlog.data.BackupManager
import com.chayakorn.workoutlog.domain.BackupCodec
import com.chayakorn.workoutlog.domain.BackupData
import com.chayakorn.workoutlog.timer.RestTimerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class AboutBackupUiState(
    val busy: Boolean = false,
    val pendingImport: BackupData? = null,
    val message: String? = null,
)

class AboutViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.get(app)
    private val resolver = app.contentResolver

    private val _uiState = MutableStateFlow(AboutBackupUiState())
    val uiState: StateFlow<AboutBackupUiState> = _uiState.asStateFlow()

    fun exportTo(uri: Uri) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            val resultMessage = try {
                val data = withContext(Dispatchers.IO) {
                    val exported = BackupManager.export(db, BuildConfig.VERSION_NAME)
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
            _uiState.update { it.copy(busy = false, message = resultMessage) }
        }
    }

    fun prepareImportFrom(uri: Uri) {
        if (_uiState.value.busy) return
        _uiState.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    resolver.openInputStream(uri)?.use { readBoundedUtf8(it) }
                        ?: throw IllegalStateException("ไม่สามารถเปิดไฟล์ที่เลือกได้")
                }
                val (data, err) = BackupCodec.decode(text)
                if (data != null) {
                    _uiState.update { it.copy(busy = false, pendingImport = data) }
                } else {
                    _uiState.update { it.copy(busy = false, message = err ?: "ไฟล์สำรองไม่ถูกต้อง") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(busy = false, message = "อ่านไฟล์ไม่สำเร็จ: ${e.message ?: "เกิดข้อผิดพลาด"}") }
            }
        }
    }

    fun confirmImport() {
        val data = _uiState.value.pendingImport ?: return
        _uiState.update { it.copy(pendingImport = null, busy = true) }
        RestTimerController.skip()
        viewModelScope.launch {
            val msg = try {
                withContext(Dispatchers.IO) { BackupManager.restore(db, data) }
                "กู้คืนข้อมูลสำเร็จ (${data.sessions.size} รอบ · ${data.setLogs.size} เซ็ต)"
            } catch (e: Exception) {
                "กู้คืนไม่สำเร็จ: ${e.message ?: "เกิดข้อผิดพลาด"}"
            }
            _uiState.update { it.copy(busy = false, message = msg) }
        }
    }

    fun cancelImport() {
        _uiState.update { it.copy(pendingImport = null) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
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
