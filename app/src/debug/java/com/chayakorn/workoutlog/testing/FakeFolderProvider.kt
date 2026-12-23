package com.chayakorn.workoutlog.testing

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract.Document
import android.provider.DocumentsProvider
import java.io.File
import java.io.FileNotFoundException

/**
 * โฟลเดอร์จำลองใน cacheDir ให้ AutoBackupTest เขียนไฟล์ผ่าน DocumentsContract จริงโดยไม่ต้องขอสิทธิ์
 * ไม่ประกาศ intent-filter จึงไม่โผล่ในหน้าเลือกไฟล์ของระบบ
 */
class FakeFolderProvider : DocumentsProvider() {

    private val root: File get() = File(context!!.cacheDir, "fake_backup_folder")

    override fun onCreate(): Boolean = true

    override fun queryRoots(projection: Array<out String>?): Cursor = MatrixCursor(emptyArray())

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor =
        MatrixCursor(COLUMNS).apply { addFile(fileOf(documentId)) }

    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor =
        MatrixCursor(COLUMNS).apply { fileOf(parentDocumentId).listFiles().orEmpty().forEach { addFile(it) } }

    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
        val file = fileOf(documentId)
        if ('w' in mode && failWrites) throw FileNotFoundException("จำลองการเขียนไม่ได้")
        // จำลองที่เก็บข้อมูลที่คืนเนื้อหาไม่ครบ
        if (mode == "r" && truncateOnRead) file.writeBytes(file.readBytes().dropLast(1).toByteArray())
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
    }

    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        val parent = fileOf(parentDocumentId)
        var file = File(parent, displayName)
        var n = 1
        while (file.exists()) file = File(parent, displayName.replace(".json", " (${n++}).json"))
        file.createNewFile()
        return file.name
    }

    override fun deleteDocument(documentId: String) {
        fileOf(documentId).delete()
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean = true

    private fun fileOf(id: String): File {
        val file = if (id == ROOT_ID) root else File(root, id)
        if (!file.exists()) throw FileNotFoundException(id)
        return file
    }

    private fun MatrixCursor.addFile(file: File) {
        val isRoot = file == root
        addRow(arrayOf(if (isRoot) ROOT_ID else file.name, file.name, if (isRoot) Document.MIME_TYPE_DIR else "application/json"))
    }

    companion object {
        const val AUTHORITY = "com.chayakorn.workoutlog.testfolder"
        const val ROOT_ID = "root"

        @Volatile var failWrites = false
        @Volatile var truncateOnRead = false

        private val COLUMNS = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE)
    }
}
