package com.olive.diary

import android.app.Application
import com.olive.diary.data.local.OliveDatabase
import com.olive.diary.data.media.MediaStorage
import com.olive.diary.data.preferences.AppPreferences
import com.olive.diary.data.repository.OliveRepository
import com.olive.diary.data.security.AndroidKeystoreSecretCipher

/** Application container providing the 100% offline Room database, Keystore cipher, and repository. */
class OliveApplication : Application() {
    val database: OliveDatabase by lazy { OliveDatabase.build(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val mediaStorage: MediaStorage by lazy { MediaStorage(this) }
    val repository: OliveRepository by lazy {
        OliveRepository(
            database = database,
            secretCipher = AndroidKeystoreSecretCipher(),
            preferences = preferences,
            mediaStorage = mediaStorage,
        )
    }
}
