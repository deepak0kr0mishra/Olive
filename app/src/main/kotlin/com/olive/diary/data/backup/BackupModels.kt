package com.olive.diary.data.backup

import kotlinx.serialization.Serializable

/** Plain JSON backup schema for Olive 2027 (excludes locked secret pages for safety). */
@Serializable
data class OliveBackup(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val app: String = "Olive",
    val year: Int = 2027,
    val exportedAtEpochMs: Long,
    val profiles: List<BackupProfile>,
    val mediaBase64: Map<String, String> = emptyMap(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

@Serializable
data class BackupProfile(
    val name: String,
    val createdAt: Long,
    val dailyEntries: List<BackupDailyEntry>,
    val customPages: List<BackupCustomPage>,
    val pinnedSlotPageIndices: List<Int?>,
    val habits: List<BackupHabit> = emptyList(),
    val goals: List<BackupGoal> = emptyList(),
    val expenses: List<BackupExpense> = emptyList(),
    val reminders: List<BackupReminder> = emptyList(),
    val googleAccountName: String? = null,
    val googleCalendarId: Long? = null,
    val googleCalendarName: String? = null,
)

@Serializable
data class BackupDailyEntry(
    val dateIso: String,
    val content: String,
    val updatedAt: Long,
)

@Serializable
data class BackupCustomPage(
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupHabit(
    val title: String,
    val createdAt: Long,
    val ratings: List<BackupDayRating> = emptyList(),
)

@Serializable
data class BackupGoal(
    val title: String,
    val startDateIso: String,
    val endDateIso: String,
    val createdAt: Long,
    val ratings: List<BackupDayRating> = emptyList(),
)

@Serializable
data class BackupDayRating(
    val dateIso: String,
    val rating: Int,
    val updatedAt: Long,
)

@Serializable
data class BackupExpense(
    val dateIso: String,
    val item: String,
    val amount: Double,
    val note: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class BackupReminder(
    val title: String,
    val note: String = "",
    val dateIso: String,
    val hour: Int,
    val minute: Int,
    val triggerAtMillis: Long,
    val isEnabled: Boolean = true,
    val createdAt: Long = 0L,
)

/** Optional passphrase-encrypted envelope wrapping a serialized [OliveBackup] JSON payload. */
@Serializable
data class OliveEncryptedBackupEnvelope(
    val format: String = FORMAT_ID,
    val schemaVersion: Int = OliveBackup.CURRENT_SCHEMA_VERSION,
    val saltBase64: String,
    val ivBase64: String,
    val ciphertextBase64: String,
) {
    companion object {
        const val FORMAT_ID = "olive-encrypted-backup-v1"
    }
}

/** Parsed summary shown to the user before confirming a backup import/overwrite. */
data class BackupPreview(
    val exportedAtEpochMs: Long,
    val profileCount: Int,
    val dailyEntryCount: Int,
    val customPageCount: Int,
    val backup: OliveBackup,
)

sealed interface BackupParseResult {
    data class Ready(val preview: BackupPreview) : BackupParseResult
    data object NeedsPassphrase : BackupParseResult
    data class Error(val message: String) : BackupParseResult
}
