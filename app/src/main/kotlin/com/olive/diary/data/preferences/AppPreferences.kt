package com.olive.diary.data.preferences

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The 7 calm paper and dark-charcoal themes available across Olive. */
enum class ThemeMode(val label: String, val subtitle: String) {
    OLIVE_PAPER("Olive Paper", "Warm off-white & olive ink"),
    DARK_CHARCOAL("Dark Charcoal", "Deep charcoal & muted sage"),
    WARM_CREAM("Warm Cream", "Sepia stationery & walnut"),
    SLATE_PAPER("Slate Paper", "Cool paper & slate blue"),
    MIDNIGHT_ESPRESSO("Midnight Espresso", "Dark espresso & warm sand"),
    ROSE_PAPER("Rose Paper", "Soft blush paper & dusty rose ink"),
    CRIMSON_PAPER("Terracotta Paper", "Warm parchment & crimson ink"),
}

/** Lightweight local preferences storing active profile ID, theme choice, and secret attempt counter. */
class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _activeProfileId = MutableStateFlow(readProfileId())
    val activeProfileId: StateFlow<Long?> = _activeProfileId.asStateFlow()

    private val _themeMode = MutableStateFlow(readThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _autoBackupTreeUri = MutableStateFlow(prefs.getString(KEY_AUTO_BACKUP_TREE_URI, null))
    val autoBackupTreeUri: StateFlow<String?> = _autoBackupTreeUri.asStateFlow()

    private val _lastAutoBackupMs = MutableStateFlow(prefs.getLong(KEY_LAST_AUTO_BACKUP_MS, 0L))
    val lastAutoBackupMs: StateFlow<Long> = _lastAutoBackupMs.asStateFlow()

    fun setActiveProfileId(profileId: Long) {
        prefs.edit().putLong(KEY_ACTIVE_PROFILE_ID, profileId).apply()
        _activeProfileId.value = profileId
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setAutoBackupTreeUri(uriString: String?) {
        prefs.edit().putString(KEY_AUTO_BACKUP_TREE_URI, uriString).apply()
        _autoBackupTreeUri.value = uriString
    }

    fun getAutoBackupPassphraseEncrypted(): String? =
        prefs.getString(KEY_AUTO_BACKUP_PASSPHRASE_ENC, null)

    fun setAutoBackupPassphraseEncrypted(cipherBase64: String?) {
        if (cipherBase64 == null) {
            prefs.edit().remove(KEY_AUTO_BACKUP_PASSPHRASE_ENC).apply()
        } else {
            prefs.edit().putString(KEY_AUTO_BACKUP_PASSPHRASE_ENC, cipherBase64).apply()
        }
    }

    fun setLastAutoBackupMs(epochMs: Long) {
        prefs.edit().putLong(KEY_LAST_AUTO_BACKUP_MS, epochMs).apply()
        _lastAutoBackupMs.value = epochMs
    }

    fun getSecretFailedAttempts(profileId: Long): Int =
        prefs.getInt(failedAttemptsKey(profileId), 0)

    fun setSecretFailedAttempts(profileId: Long, count: Int) {
        prefs.edit().putInt(failedAttemptsKey(profileId), count.coerceAtLeast(0)).apply()
    }

    private fun failedAttemptsKey(profileId: Long): String = "secret_failed_attempts_$profileId"

    private fun readProfileId(): Long? {
        if (!prefs.contains(KEY_ACTIVE_PROFILE_ID)) return null
        val id = prefs.getLong(KEY_ACTIVE_PROFILE_ID, -1L)
        return id.takeIf { it > 0L }
    }

    private fun readThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.OLIVE_PAPER.name)
        return when (raw) {
            "DARK" -> ThemeMode.DARK_CHARCOAL
            "LIGHT", "SYSTEM" -> ThemeMode.OLIVE_PAPER
            else -> ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.OLIVE_PAPER
        }
    }

    companion object {
        private const val PREFS_NAME = "olive_prefs"
        private const val KEY_ACTIVE_PROFILE_ID = "active_profile_id"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_AUTO_BACKUP_TREE_URI = "auto_backup_tree_uri"
        private const val KEY_AUTO_BACKUP_PASSPHRASE_ENC = "auto_backup_passphrase_enc"
        private const val KEY_LAST_AUTO_BACKUP_MS = "last_auto_backup_ms"
    }
}
