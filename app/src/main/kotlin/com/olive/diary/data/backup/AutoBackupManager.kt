package com.olive.diary.data.backup

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.olive.diary.data.preferences.AppPreferences

/**
 * Keeps an offline JSON recovery copy outside app-private storage so diary data survives
 * uninstall/reinstall via either a user-selected SAF folder or Downloads/Olive (Android 10+).
 */
class AutoBackupManager(
    context: Context,
    private val preferences: AppPreferences,
) {
    private val appContext = context.applicationContext

    fun saveTreeUriPermission(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        preferences.setAutoBackupTreeUri(treeUri.toString())
    }

    fun clearTreeUri() {
        preferences.getAutoBackupTreeUriValue()?.let { existing ->
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                appContext.contentResolver.releasePersistableUriPermission(Uri.parse(existing), flags)
            }
        }
        preferences.setAutoBackupTreeUri(null)
    }

    private fun AppPreferences.getAutoBackupTreeUriValue(): String? = autoBackupTreeUri.value

    fun hasAnySyncTarget(): Boolean =
        preferences.autoBackupTreeUri.value != null ||
            (preferences.autoMirrorDownloads.value && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)

    /** Writes [payloadJson] to configured persistent destinations and updates sync timestamp. */
    fun syncPayload(payloadJson: String): Boolean {
        var wroteAny = false
        val treeUriStr = preferences.autoBackupTreeUri.value
        if (!treeUriStr.isNullOrBlank()) {
            val ok = runCatching {
                writeToSafTree(Uri.parse(treeUriStr), payloadJson)
            }.getOrDefault(false)
            if (ok) wroteAny = true
        }

        if (preferences.autoMirrorDownloads.value && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val ok = runCatching {
                writeToDownloadsOlive(payloadJson)
            }.getOrDefault(false)
            if (ok) wroteAny = true
        }

        if (wroteAny) {
            preferences.setLastAutoBackupMs(System.currentTimeMillis())
        }
        return wroteAny
    }

    /** Reads `olive-auto-backup.json` from the active SAF folder, if present. */
    fun readFromConfiguredTree(): String? {
        val treeUriStr = preferences.autoBackupTreeUri.value ?: return null
        return readFromTree(Uri.parse(treeUriStr))
    }

    /** Reads `olive-auto-backup.json` from a newly selected folder URI (e.g. after reinstall). */
    fun readFromTree(treeUri: Uri): String? {
        val cr = appContext.contentResolver
        val fileUri = findChildDocument(treeUri, AUTO_BACKUP_FILENAME) ?: return null
        return runCatching {
            cr.openInputStream(fileUri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        }.getOrNull()
    }

    private fun writeToSafTree(treeUri: Uri, payloadJson: String): Boolean {
        val cr = appContext.contentResolver
        val existingUri = findChildDocument(treeUri, AUTO_BACKUP_FILENAME)
        val targetUri = existingUri ?: run {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            DocumentsContract.createDocument(cr, parentDocUri, "application/json", AUTO_BACKUP_FILENAME)
        } ?: return false

        cr.openOutputStream(targetUri, "wt")?.use { out ->
            out.write(payloadJson.toByteArray(Charsets.UTF_8))
            out.flush()
            return true
        }
        return false
    }

    private fun findChildDocument(treeUri: Uri, displayName: String): Uri? {
        val cr = appContext.contentResolver
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        cr.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIdx) == displayName) {
                    val docId = cursor.getString(idIdx)
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                }
            }
        }
        return null
    }

    private fun writeToDownloadsOlive(payloadJson: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val cr = appContext.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val relPath = "${Environment.DIRECTORY_DOWNLOADS}/Olive"

        // Look for existing row owned by this install so we overwrite cleanly without duplicates.
        var existingUri: Uri? = null
        val projection = arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME)
        val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ?"
        cr.query(collection, projection, selection, arrayOf(AUTO_BACKUP_FILENAME), null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID))
                existingUri = ContentUris.withAppendedId(collection, id)
            }
        }

        val targetUri = existingUri ?: run {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, AUTO_BACKUP_FILENAME)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, relPath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            cr.insert(collection, values)
        } ?: return false

        return try {
            cr.openOutputStream(targetUri, "wt")?.use { out ->
                out.write(payloadJson.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return false
            if (existingUri == null) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                cr.update(targetUri, doneValues, null, null)
            }
            true
        } catch (_: Throwable) {
            if (existingUri == null) {
                runCatching { cr.delete(targetUri, null, null) }
            }
            false
        }
    }

    companion object {
        const val AUTO_BACKUP_FILENAME = "olive-auto-backup.json"
    }
}
