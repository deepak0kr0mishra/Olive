package com.olive.diary.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.olive.diary.data.preferences.AppPreferences

/**
 * Syncs an AES-256-GCM encrypted backup solely into an explicit user-selected SAF folder.
 * Never writes readable diary text to shared storage or Downloads.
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
        preferences.autoBackupTreeUri.value?.let { existing ->
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                appContext.contentResolver.releasePersistableUriPermission(Uri.parse(existing), flags)
            }
        }
        preferences.setAutoBackupTreeUri(null)
        preferences.setAutoBackupPassphraseEncrypted(null)
    }

    fun hasAnySyncTarget(): Boolean =
        !preferences.autoBackupTreeUri.value.isNullOrBlank() &&
            !preferences.getAutoBackupPassphraseEncrypted().isNullOrBlank()

    /** Writes encrypted [payloadJson] into the user-chosen SAF folder and updates timestamp. */
    fun syncPayload(payloadJson: String): Boolean {
        val treeUriStr = preferences.autoBackupTreeUri.value ?: return false
        val ok = runCatching {
            writeToSafTree(Uri.parse(treeUriStr), payloadJson)
        }.getOrDefault(false)
        if (ok) {
            preferences.setLastAutoBackupMs(System.currentTimeMillis())
        }
        return ok
    }

    /** Reads the encrypted backup file from a selected folder URI (e.g., after reinstall). */
    fun readFromTree(treeUri: Uri): String? {
        val cr = appContext.contentResolver
        val fileUri = findChildDocument(treeUri, AUTO_BACKUP_FILENAME)
            ?: findChildDocument(treeUri, LEGACY_AUTO_BACKUP_FILENAME)
            ?: return null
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
            DocumentsContract.createDocument(cr, parentDocUri, "application/octet-stream", AUTO_BACKUP_FILENAME)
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

    companion object {
        const val AUTO_BACKUP_FILENAME = "olive-auto-backup.olive"
        const val LEGACY_AUTO_BACKUP_FILENAME = "olive-auto-backup.json"
    }
}
