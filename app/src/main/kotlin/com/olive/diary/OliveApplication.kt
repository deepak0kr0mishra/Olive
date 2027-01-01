package com.olive.diary

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import com.olive.diary.data.backup.AutoBackupManager
import com.olive.diary.data.calendar.GoogleCalendarSyncManager
import com.olive.diary.data.local.OliveDatabase
import com.olive.diary.data.media.MediaStorage
import com.olive.diary.data.preferences.AppPreferences
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.data.security.AndroidKeystoreSecretCipher
import com.olive.diary.notifications.OliveReminderScheduler
import kotlinx.coroutines.launch

/** Application container providing the Room database, Keystore cipher, automatic CalendarContract sync, and repository. */
class OliveApplication : Application() {
    val database: OliveDatabase by lazy { OliveDatabase.build(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val mediaStorage: MediaStorage by lazy { MediaStorage(this) }
    val autoBackupManager: AutoBackupManager by lazy { AutoBackupManager(this, preferences) }
    val reminderScheduler: OliveReminderScheduler by lazy { OliveReminderScheduler(this) }
    val googleCalendarSyncManager: GoogleCalendarSyncManager by lazy { GoogleCalendarSyncManager(this) }
    val repository: OliveRepository by lazy {
        OliveRepository(
            database = database,
            secretCipher = AndroidKeystoreSecretCipher(),
            preferences = preferences,
            mediaStorage = mediaStorage,
            autoBackupManager = autoBackupManager,
            reminderScheduler = reminderScheduler,
            googleCalendarSyncManager = googleCalendarSyncManager,
        )
    }

    override fun onCreate() {
        super.onCreate()
        registerAutoCalendarConnectivitySync()
    }

    private fun registerAutoCalendarConnectivitySync() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        runCatching {
            cm.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        repository.appScope.launch {
                            repository.syncAllLinkedProfilesToGoogleCalendar()
                        }
                    }
                },
            )
        }
    }
}
