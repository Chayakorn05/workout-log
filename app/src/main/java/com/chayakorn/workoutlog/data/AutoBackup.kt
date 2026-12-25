package com.chayakorn.workoutlog.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.chayakorn.workoutlog.BuildConfig
import com.chayakorn.workoutlog.domain.AutoBackupPolicy
import com.chayakorn.workoutlog.domain.BackupCodec
import com.chayakorn.workoutlog.domain.BackupData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.time.ZoneId

/** ระบบสำรองข้อมูลอัตโนมัติลงโฟลเดอร์ที่ผู้ใช้เลือกผ่าน SAF (ใช้ DocumentsContract ตรงๆ) */
object AutoBackup {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    fun runIfDue(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            execute(appContext, forceWrite = false)
        }
    }

    suspend fun runNow(context: Context): Result<BackupData?> = withContext(Dispatchers.IO) {
        execute(context.applicationContext, forceWrite = true)
    }

    fun setFolder(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        val prefs = AppPrefs(appContext)
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        resolver.takePersistableUriPermission(uri, flags)

        val newUriString = uri.toString()
        val oldUriString = prefs.autoBackupFolderUri
        if (oldUriString != null && oldUriString != newUriString) {
            try {
                resolver.releasePersistableUriPermission(Uri.parse(oldUriString), flags)
            } catch (_: Exception) {
                // โฟลเดอร์เดิมอาจถูกถอนสิทธิ์ไปแล้ว
            }
        }

        prefs.autoBackupFolderUri = newUriString
        prefs.autoBackupEnabled = true
        prefs.lastAutoBackupAt = null
        prefs.lastAutoBackupHash = null
        prefs.autoBackupFailed = false
    }

    /** จุดเริ่มของหน้าเลือกโฟลเดอร์: โฟลเดอร์เดิม หรือ Documents (Android ไม่ให้เลือกรากของเครื่อง) */
    fun pickerStartUri(currentFolder: String?): Uri =
        currentFolder?.let { uriString ->
            runCatching {
                val tree = Uri.parse(uriString)
                DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            }.getOrNull()
        } ?: DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents")

    fun folderLabel(uriString: String?): String {
        if (uriString.isNullOrBlank()) return ""
        val docId = runCatching {
            DocumentsContract.getTreeDocumentId(Uri.parse(uriString))
        }.getOrElse { uriString }
        val colonIndex = docId.indexOf(':')
        if (colonIndex < 0) {
            return docId.ifBlank { "ที่เก็บข้อมูลในเครื่อง" }
        }
        val path = docId.substring(colonIndex + 1).trim('/')
        return when {
            path.isEmpty() -> "ที่เก็บข้อมูลในเครื่อง"
            else -> path
        }
    }

    private suspend fun execute(appContext: Context, forceWrite: Boolean): Result<BackupData?> = mutex.withLock {
        val prefs = AppPrefs(appContext)
        if (!prefs.autoBackupEnabled) {
            return@withLock Result.failure(IllegalStateException("ยังไม่ได้เปิดการสำรองอัตโนมัติ"))
        }
        val folderUriString = prefs.autoBackupFolderUri
            ?: return@withLock Result.failure(IllegalStateException("ยังไม่ได้เลือกโฟลเดอร์สำรอง"))

        val nowMillis = System.currentTimeMillis()
        val wasFailed = prefs.autoBackupFailed
        // เมื่อครั้งก่อนล้มเหลว (failed=true) ให้ถือว่าถึงกำหนดเสมอและห้ามข้ามด้วย hash
        if (!forceWrite && !wasFailed && !AutoBackupPolicy.isDue(prefs.lastAutoBackupAt, nowMillis)) {
            return@withLock Result.success(null)
        }

        // งานเบื้องหลังนี้ไม่มีใครรับ exception ต่อ: อ่านฐานข้อมูลไม่ได้ต้องนับเป็นสำรองไม่สำเร็จ ไม่ใช่ทำแอปล้ม
        val exported = try {
            BackupManager.export(
                AppDatabase.get(appContext),
                BuildConfig.VERSION_NAME,
                nowMillis = nowMillis,
                settings = BackupFiles.currentSettings(prefs),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            prefs.autoBackupFailed = true
            return@withLock Result.failure(e)
        }
        if (
            exported.sessions.isEmpty() &&
            exported.cardioLogs.orEmpty().isEmpty() &&
            exported.bodyWeights.isEmpty() &&
            exported.bodyMeasurements.orEmpty().isEmpty() &&
            exported.exerciseGoals.orEmpty().isEmpty()
        ) {
            return@withLock Result.success(null)
        }

        val hashInput = BackupCodec.encode(exported.copy(exportedAt = 0L, appVersion = ""))
        val hash = sha256Hex(hashInput.toByteArray(Charsets.UTF_8))
        if (!forceWrite && !wasFailed && hash == prefs.lastAutoBackupHash) {
            return@withLock Result.success(null)
        }

        val resolver = appContext.contentResolver
        val treeUri = Uri.parse(folderUriString)
        var createdUri: Uri? = null
        val actualName: String
        try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            val fileName = AutoBackupPolicy.fileName(exported.exportedAt, ZoneId.systemDefault())
            val docUri = DocumentsContract.createDocument(
                resolver,
                parentDocUri,
                "application/json",
                fileName,
            ) ?: error("ไม่สามารถสร้างไฟล์ในโฟลเดอร์ที่เลือกได้")
            createdUri = docUri

            actualName = queryDisplayName(resolver, docUri) ?: fileName
            val jsonBytes = BackupCodec.encode(exported).toByteArray(Charsets.UTF_8)
            resolver.openOutputStream(docUri)?.use { out ->
                out.write(jsonBytes)
                out.flush()
            } ?: error("ไม่สามารถเขียนไฟล์สำรองได้")

            val readBack = resolver.openInputStream(docUri)?.use { it.readBytes() }
                ?: error("ไม่สามารถอ่านไฟล์สำรองเพื่อตรวจสอบได้")
            if (!jsonBytes.contentEquals(readBack)) {
                error("ตรวจสอบไฟล์สำรองไม่ผ่าน")
            }

            prefs.lastBackupAt = exported.exportedAt
            prefs.lastAutoBackupAt = exported.exportedAt
            prefs.lastBackupWasAuto = true
            prefs.lastAutoBackupHash = hash
            prefs.autoBackupFailed = false
            prefs.backupSnoozeUntilEpochDay = null
        } catch (e: CancellationException) {
            createdUri?.let { deleteDocumentBestEffort(resolver, it) }
            throw e
        } catch (e: Exception) {
            createdUri?.let { deleteDocumentBestEffort(resolver, it) }
            prefs.autoBackupFailed = true
            return@withLock Result.failure(e)
        }

        deleteOldAutoFiles(resolver, treeUri, actualName)
        Result.success(exported)
    }

    private fun deleteOldAutoFiles(resolver: ContentResolver, treeUri: Uri, justWritten: String) {
        try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
            val children = mutableListOf<Pair<String, String>>()
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                if (idCol >= 0 && nameCol >= 0) {
                    while (cursor.moveToNext()) {
                        val mime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                        val docId = cursor.getString(idCol) ?: continue
                        val name = cursor.getString(nameCol) ?: continue
                        children += docId to name
                    }
                }
            }
            val toDelete = AutoBackupPolicy.filesToDelete(
                names = children.map { it.second },
                justWritten = justWritten,
            ).toSet()
            if (toDelete.isEmpty()) return
            children.forEach { (docId, name) ->
                if (name in toDelete) {
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    try {
                        DocumentsContract.deleteDocument(resolver, docUri)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // ลบไฟล์เก่าไม่ได้ ไม่ถือว่าสำรองล้มเหลว
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // ลบไฟล์เก่าไม่ได้ ไม่ถือว่าสำรองล้มเหลว
        }
    }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? =
        try {
            resolver.query(
                uri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }

    private fun deleteDocumentBestEffort(resolver: ContentResolver, uri: Uri) {
        try {
            DocumentsContract.deleteDocument(resolver, uri)
        } catch (_: Exception) {
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
