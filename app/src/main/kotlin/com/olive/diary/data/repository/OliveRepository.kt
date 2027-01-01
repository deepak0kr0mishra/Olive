package com.olive.diary.data.repository

import android.net.Uri
import androidx.room.withTransaction
import com.olive.diary.data.backup.AutoBackupManager
import com.olive.diary.data.backup.BackupCustomPage
import com.olive.diary.data.backup.BackupDailyEntry
import com.olive.diary.data.backup.BackupDayRating
import com.olive.diary.data.backup.BackupExpense
import com.olive.diary.data.backup.BackupGoal
import com.olive.diary.data.backup.BackupHabit
import com.olive.diary.data.backup.BackupParseResult
import com.olive.diary.data.backup.BackupPreview
import com.olive.diary.data.backup.BackupProfile
import com.olive.diary.data.backup.BackupReminder
import com.olive.diary.data.backup.OliveBackup
import com.olive.diary.data.backup.OliveEncryptedBackupEnvelope
import com.olive.diary.data.calendar.CalendarEventItem
import com.olive.diary.data.calendar.DeviceCalendar
import com.olive.diary.data.calendar.GoogleCalendarSyncManager
import com.olive.diary.data.local.OliveDatabase
import com.olive.diary.data.local.dao.PinnedSlotWithPage
import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.data.local.entity.DailyEntryEntity
import com.olive.diary.data.local.entity.ExpenseEntity
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.GoalRatingEntity
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.local.entity.HabitRatingEntity
import com.olive.diary.data.local.entity.PinnedSlotEntity
import com.olive.diary.data.local.entity.ProfileEntity
import com.olive.diary.data.local.entity.ReminderEntity
import com.olive.diary.data.local.entity.SecretEntryEntity
import com.olive.diary.data.local.entity.SecretPageEntity
import com.olive.diary.data.media.MediaStorage
import com.olive.diary.data.model.PageDocument
import com.olive.diary.data.preferences.AppPreferences
import com.olive.diary.data.preferences.ThemeMode
import com.olive.diary.data.security.BackupCrypto
import com.olive.diary.data.security.PinHasher
import com.olive.diary.data.security.SecretCipher
import com.olive.diary.notifications.OliveReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.YearMonth

sealed interface SecretPatternUnlockResult {
    data object Unlocked : SecretPatternUnlockResult
    data object WrongPattern : SecretPatternUnlockResult
    data object NoPatternSet : SecretPatternUnlockResult
}

data class SecretPageSummary(
    val id: Long,
    val profileId: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
)

data class DecryptedSecretPage(
    val id: Long,
    val profileId: Long,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Single source of truth coordinating Room persistence, Keystore encryption, and backups. */
class OliveRepository(
    private val database: OliveDatabase,
    private val secretCipher: SecretCipher,
    private val preferences: AppPreferences,
    val mediaStorage: MediaStorage? = null,
    val autoBackupManager: AutoBackupManager? = null,
    val reminderScheduler: OliveReminderScheduler? = null,
    val googleCalendarSyncManager: GoogleCalendarSyncManager? = null,
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val profileDao = database.profileDao()
    private val dailyEntryDao = database.dailyEntryDao()
    private val customPageDao = database.customPageDao()
    private val pinnedSlotDao = database.pinnedSlotDao()
    private val secretEntryDao = database.secretEntryDao()
    private val secretPageDao = database.secretPageDao()
    private val habitDao = database.habitDao()
    private val goalDao = database.goalDao()
    private val expenseDao = database.expenseDao()
    private val reminderDao = database.reminderDao()

    private val initMutex = Mutex()
    private val autoBackupMutex = Mutex()
    private val calendarSyncMutex = Mutex()
    private var autoBackupJob: Job? = null
    private var calendarRetryJob: Job? = null
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val activeProfileId: StateFlow<Long?> = preferences.activeProfileId
    val themeMode: StateFlow<ThemeMode> = preferences.themeMode
    val autoBackupTreeUri: StateFlow<String?> = preferences.autoBackupTreeUri
    val lastAutoBackupMs: StateFlow<Long> = preferences.lastAutoBackupMs

    fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    fun configureEncryptedAutoBackup(treeUri: Uri, passphrase: String) {
        val trimmed = passphrase.trim()
        if (trimmed.isEmpty()) return
        val encPass = secretCipher.encrypt(AUTO_BACKUP_KEY_SLOT, trimmed)
        preferences.setAutoBackupPassphraseEncrypted(encPass)
        autoBackupManager?.saveTreeUriPermission(treeUri)
            ?: preferences.setAutoBackupTreeUri(treeUri.toString())
        scheduleAutoBackup()
    }

    fun clearAutoBackupTree() {
        autoBackupManager?.clearTreeUri() ?: run {
            preferences.setAutoBackupTreeUri(null)
            preferences.setAutoBackupPassphraseEncrypted(null)
        }
    }

    private fun scheduleAutoBackup() {
        val manager = autoBackupManager ?: return
        if (!manager.hasAnySyncTarget()) return
        autoBackupJob?.cancel()
        autoBackupJob = appScope.launch {
            delay(2_000L)
            syncAutoBackupNow()
        }
    }

    suspend fun syncAutoBackupNow(): Boolean {
        val manager = autoBackupManager ?: return false
        if (!manager.hasAnySyncTarget()) return false
        val encPass = preferences.getAutoBackupPassphraseEncrypted() ?: return false
        val passphrase = runCatching {
            secretCipher.decrypt(AUTO_BACKUP_KEY_SLOT, encPass)
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return false

        return autoBackupMutex.withLock {
            withContext(Dispatchers.IO) {
                runCatching {
                    val encryptedPayload = exportBackup(passphrase = passphrase)
                    manager.syncPayload(encryptedPayload)
                }.getOrDefault(false)
            }
        }
    }

    fun observeProfiles(): Flow<List<ProfileEntity>> = profileDao.observeAll()

    fun observeProfile(profileId: Long): Flow<ProfileEntity?> = profileDao.observeById(profileId)

    /** Ensures at least one profile exists with pre-seeded custom pages and pinned slots. */
    suspend fun ensureInitialized(): Long = initMutex.withLock {
        val profileId = withContext(Dispatchers.IO) {
            val existing = profileDao.getAll()
            if (existing.isEmpty()) {
                val createdId = createProfileInternal(DEFAULT_PROFILE_NAME)
                preferences.setActiveProfileId(createdId)
                return@withContext createdId
            }

            val savedActive = preferences.activeProfileId.value
            val validActive = existing.firstOrNull { it.id == savedActive }?.id ?: existing.first().id
            if (savedActive != validActive) {
                preferences.setActiveProfileId(validActive)
            }
            validActive
        }
        triggerAutoCalendarSync(profileId)
        return profileId
    }

    fun switchProfile(profileId: Long) {
        preferences.setActiveProfileId(profileId)
        triggerAutoCalendarSync(profileId)
    }

    suspend fun createProfile(name: String): Long {
        val trimmed = name.trim().ifEmpty { "Profile" }
        return withContext(Dispatchers.IO) {
            val id = createProfileInternal(trimmed)
            preferences.setActiveProfileId(id)
            scheduleAutoBackup()
            id
        }
    }

    suspend fun renameProfile(profileId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        withContext(Dispatchers.IO) {
            profileDao.rename(profileId, trimmed)
            scheduleAutoBackup()
        }
    }

    /** Deletes a profile and its Keystore secret key if more than one profile exists. */
    suspend fun deleteProfile(profileId: Long): Boolean {
        return withContext(Dispatchers.IO) {
            val all = profileDao.getAll()
            if (all.size <= 1) return@withContext false

            database.withTransaction {
                profileDao.deleteById(profileId)
            }
            runCatching { secretCipher.deleteKey(profileId) }

            val remaining = profileDao.getAll()
            if (preferences.activeProfileId.value == profileId && remaining.isNotEmpty()) {
                preferences.setActiveProfileId(remaining.first().id)
            }
            scheduleAutoBackup()
            true
        }
    }

    private suspend fun createProfileInternal(name: String): Long {
        val now = System.currentTimeMillis()
        return database.withTransaction {
            val profileId = profileDao.insert(ProfileEntity(name = name, createdAt = now))
            DEFAULT_CUSTOM_PAGES.forEachIndexed { index, title ->
                val pageId = customPageDao.insert(
                    CustomPageEntity(
                        profileId = profileId,
                        title = title,
                        content = "",
                        createdAt = now + index,
                        updatedAt = now,
                    ),
                )
                pinnedSlotDao.upsert(
                    PinnedSlotEntity(
                        profileId = profileId,
                        slotIndex = index,
                        customPageId = pageId,
                    ),
                )
            }
            profileId
        }
    }

    // --- 2027 Daily Pages ---

    fun observeNonEmptyDatesForMonth(profileId: Long, yearMonth: YearMonth): Flow<Set<String>> {
        val prefix = String.format("%04d-%02d-", yearMonth.year, yearMonth.monthValue)
        return dailyEntryDao.observeNonEmptyDatesForMonth(profileId, prefix).map { it.toSet() }
    }

    fun observeDailyEntries(profileId: Long): Flow<List<DailyEntryEntity>> =
        dailyEntryDao.observeByProfile(profileId)

    suspend fun getDailyEntryContent(profileId: Long, dateIso: String): String {
        return withContext(Dispatchers.IO) {
            dailyEntryDao.getEntry(profileId, dateIso)?.content ?: ""
        }
    }

    suspend fun saveDailyEntry(profileId: Long, dateIso: String, content: String) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                if (content.isEmpty()) {
                    dailyEntryDao.deleteEntry(profileId, dateIso)
                } else {
                    dailyEntryDao.upsert(
                        DailyEntryEntity(
                            profileId = profileId,
                            dateIso = dateIso,
                            content = content,
                            updatedAt = System.currentTimeMillis(),
                        ),
                    )
                }
            }
            scheduleAutoBackup()
        }
    }

    // --- Custom Pages & 3 Pinned Slots ---

    fun observeCustomPages(profileId: Long): Flow<List<CustomPageEntity>> =
        customPageDao.observeByProfile(profileId)

    fun observeCustomPage(pageId: Long): Flow<CustomPageEntity?> =
        customPageDao.observeById(pageId)

    suspend fun getCustomPage(pageId: Long): CustomPageEntity? =
        withContext(Dispatchers.IO) { customPageDao.getById(pageId) }

    suspend fun createCustomPage(profileId: Long, title: String): Long {
        val trimmed = title.trim().ifEmpty { "Untitled Page" }
        val now = System.currentTimeMillis()
        return withContext(Dispatchers.IO) {
            customPageDao.insert(
                CustomPageEntity(
                    profileId = profileId,
                    title = trimmed,
                    content = "",
                    createdAt = now,
                    updatedAt = now,
                ),
            ).also { scheduleAutoBackup() }
        }
    }

    suspend fun renameCustomPage(pageId: Long, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        withContext(Dispatchers.IO) {
            customPageDao.updateTitle(pageId, trimmed, System.currentTimeMillis())
            scheduleAutoBackup()
        }
    }

    suspend fun saveCustomPageContent(pageId: Long, content: String) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                customPageDao.updateContent(pageId, content, System.currentTimeMillis())
            }
            scheduleAutoBackup()
        }
    }

    suspend fun deleteCustomPage(pageId: Long) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                customPageDao.deleteById(pageId)
            }
            scheduleAutoBackup()
        }
    }

    /** Returns a fixed 3-element list representing slots 0, 1, and 2 (null if unpinned). */
    fun observePinnedSlots(profileId: Long): Flow<List<CustomPageEntity?>> {
        return pinnedSlotDao.observeByProfile(profileId).map { rows: List<PinnedSlotWithPage> ->
            val byIndex = rows.associate { it.slot.slotIndex to it.page }
            listOf(byIndex[0], byIndex[1], byIndex[2])
        }
    }

    suspend fun pinPageToSlot(profileId: Long, slotIndex: Int, customPageId: Long) {
        require(slotIndex in 0..2) { "Slot index must be 0, 1, or 2." }
        withContext(Dispatchers.IO) {
            database.withTransaction {
                pinnedSlotDao.upsert(
                    PinnedSlotEntity(
                        profileId = profileId,
                        slotIndex = slotIndex,
                        customPageId = customPageId,
                    ),
                )
            }
            scheduleAutoBackup()
        }
    }

    // --- Hidden Secret Pages (4-dot Pattern + Keystore AES-256-GCM) ---

    fun observeHasSecretPattern(profileId: Long): Flow<Boolean> =
        secretEntryDao.observeHasPin(profileId)

    suspend fun setupSecretPattern(profileId: Long, dots: List<Int>) {
        require(PinHasher.isValidPattern(dots)) { "Pattern must connect 4 distinct dots." }
        val hashed = PinHasher.hashPattern(dots)
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val existing = secretEntryDao.getByProfile(profileId)
                secretEntryDao.upsert(
                    SecretEntryEntity(
                        profileId = profileId,
                        pinHashBase64 = hashed.hashBase64,
                        pinSaltBase64 = hashed.saltBase64,
                        encryptedContentBase64 = existing?.encryptedContentBase64 ?: "",
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    suspend fun resetSecretPatternAfterAccountAuth(profileId: Long, newDots: List<Int>) {
        setupSecretPattern(profileId, newDots)
    }

    suspend fun unlockSecretPagesWithPattern(profileId: Long, dots: List<Int>): SecretPatternUnlockResult {
        return withContext(Dispatchers.IO) {
            val entry = secretEntryDao.getByProfile(profileId)
                ?: return@withContext SecretPatternUnlockResult.NoPatternSet
            if (!PinHasher.verifyPattern(dots, entry.pinSaltBase64, entry.pinHashBase64)) {
                return@withContext SecretPatternUnlockResult.WrongPattern
            }

            // Migrate legacy single-page secret entry (if any) into unlimited secret_pages.
            if (entry.encryptedContentBase64.isNotEmpty() && secretPageDao.getByProfile(profileId).isEmpty()) {
                val now = System.currentTimeMillis()
                val encryptedTitle = secretCipher.encrypt(profileId, "Secret Note")
                database.withTransaction {
                    secretPageDao.insert(
                        SecretPageEntity(
                            profileId = profileId,
                            titleEncryptedBase64 = encryptedTitle,
                            contentEncryptedBase64 = entry.encryptedContentBase64,
                            createdAt = now,
                            updatedAt = now,
                        ),
                    )
                    secretEntryDao.updateEncryptedContent(profileId, "", now)
                }
            }
            SecretPatternUnlockResult.Unlocked
        }
    }

    fun observeSecretPages(profileId: Long): Flow<List<SecretPageSummary>> {
        return secretPageDao.observeByProfile(profileId).map { entities ->
            entities.map { entity ->
                val title = runCatching {
                    secretCipher.decrypt(profileId, entity.titleEncryptedBase64)
                }.getOrDefault("Secret Page")
                SecretPageSummary(
                    id = entity.id,
                    profileId = entity.profileId,
                    title = title.ifBlank { "Untitled Secret" },
                    createdAt = entity.createdAt,
                    updatedAt = entity.updatedAt,
                )
            }
        }
    }

    suspend fun createSecretPage(profileId: Long, title: String): Long {
        val cleanTitle = title.trim().ifEmpty { "Secret Page" }
        val now = System.currentTimeMillis()
        return withContext(Dispatchers.IO) {
            val encTitle = secretCipher.encrypt(profileId, cleanTitle)
            secretPageDao.insert(
                SecretPageEntity(
                    profileId = profileId,
                    titleEncryptedBase64 = encTitle,
                    contentEncryptedBase64 = "",
                    createdAt = now,
                    updatedAt = now,
                ),
            )
        }
    }

    suspend fun getSecretPage(profileId: Long, pageId: Long): DecryptedSecretPage? {
        return withContext(Dispatchers.IO) {
            val entity = secretPageDao.getById(pageId) ?: return@withContext null
            if (entity.profileId != profileId) return@withContext null
            val title = runCatching { secretCipher.decrypt(profileId, entity.titleEncryptedBase64) }
                .getOrDefault("Secret Page")
            val content = runCatching { secretCipher.decrypt(profileId, entity.contentEncryptedBase64) }
                .getOrDefault("")
            DecryptedSecretPage(
                id = entity.id,
                profileId = entity.profileId,
                title = title,
                content = content,
                createdAt = entity.createdAt,
                updatedAt = entity.updatedAt,
            )
        }
    }

    suspend fun renameSecretPage(profileId: Long, pageId: Long, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        withContext(Dispatchers.IO) {
            val encTitle = secretCipher.encrypt(profileId, clean)
            secretPageDao.updateTitle(pageId, encTitle, System.currentTimeMillis())
        }
    }

    suspend fun saveSecretPageContent(profileId: Long, pageId: Long, plaintext: String) {
        withContext(Dispatchers.IO) {
            val encContent = secretCipher.encrypt(profileId, plaintext)
            database.withTransaction {
                secretPageDao.updateContent(pageId, encContent, System.currentTimeMillis())
            }
        }
    }

    suspend fun deleteSecretPage(pageId: Long) {
        withContext(Dispatchers.IO) {
            secretPageDao.deleteById(pageId)
        }
    }

    fun getSecretFailedAttempts(profileId: Long): Int =
        preferences.getSecretFailedAttempts(profileId)

    fun recordFailedSecretAttempt(profileId: Long): Int {
        val next = preferences.getSecretFailedAttempts(profileId) + 1
        preferences.setSecretFailedAttempts(profileId, next)
        return next
    }

    fun resetSecretFailedAttempts(profileId: Long) {
        preferences.setSecretFailedAttempts(profileId, 0)
    }

    /**
     * Erases all encrypted secret pages, secret media, and the secret pattern hash
     * for [profileId] so the user can set up a fresh 4-dot pattern offline.
     */
    suspend fun eraseAllSecretDataAndResetPattern(profileId: Long) {
        withContext(Dispatchers.IO) {
            val pages = secretPageDao.getByProfile(profileId)
            val secretMediaFiles = pages.flatMap { entity ->
                val raw = runCatching {
                    secretCipher.decrypt(profileId, entity.contentEncryptedBase64)
                }.getOrDefault("")
                PageDocument.deserialize(raw).imageFileNames()
            }
            mediaStorage?.deleteSecretMediaFiles(secretMediaFiles)

            database.withTransaction {
                secretPageDao.deleteByProfile(profileId)
                secretEntryDao.deleteByProfile(profileId)
            }
            runCatching { secretCipher.deleteKey(profileId) }
            preferences.setSecretFailedAttempts(profileId, 0)
        }
    }

    // --- Habit Tracker & Date-Bounded Goal Tracker ---

    fun observeHabits(profileId: Long): Flow<List<HabitEntity>> =
        habitDao.observeByProfile(profileId)

    fun observeHabitRatingsForDate(profileId: Long, dateIso: String): Flow<Map<Long, Int>> =
        habitDao.observeRatingsForDate(profileId, dateIso).map { list ->
            list.associate { it.habitId to it.rating }
        }

    fun observeAllHabitRatings(profileId: Long): Flow<List<HabitRatingEntity>> =
        habitDao.observeAllRatingsForProfile(profileId)

    suspend fun createHabit(profileId: Long, title: String): Long {
        val clean = title.trim().ifEmpty { "Habit" }
        return withContext(Dispatchers.IO) {
            habitDao.insert(
                HabitEntity(
                    profileId = profileId,
                    title = clean,
                    createdAt = System.currentTimeMillis(),
                ),
            ).also { scheduleAutoBackup() }
        }
    }

    suspend fun renameHabit(habitId: Long, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        withContext(Dispatchers.IO) {
            habitDao.rename(habitId, clean)
            scheduleAutoBackup()
        }
    }

    suspend fun deleteHabit(habitId: Long) {
        withContext(Dispatchers.IO) {
            habitDao.deleteById(habitId)
            scheduleAutoBackup()
        }
    }

    suspend fun setHabitRating(profileId: Long, habitId: Long, dateIso: String, rating: Int?) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                if (rating == null || rating !in 1..5) {
                    habitDao.deleteRating(habitId, dateIso)
                } else {
                    habitDao.upsertRating(
                        HabitRatingEntity(
                            habitId = habitId,
                            profileId = profileId,
                            dateIso = dateIso,
                            rating = rating,
                            updatedAt = System.currentTimeMillis(),
                        ),
                    )
                }
            }
            scheduleAutoBackup()
        }
    }

    fun observeGoals(profileId: Long): Flow<List<GoalEntity>> =
        goalDao.observeByProfile(profileId)

    fun observeActiveGoalsForDate(profileId: Long, dateIso: String): Flow<List<GoalEntity>> =
        goalDao.observeActiveForDate(profileId, dateIso)

    fun observeGoalRatingsForDate(profileId: Long, dateIso: String): Flow<Map<Long, Int>> =
        goalDao.observeRatingsForDate(profileId, dateIso).map { list ->
            list.associate { it.goalId to it.rating }
        }

    fun observeAllGoalRatings(profileId: Long): Flow<List<GoalRatingEntity>> =
        goalDao.observeAllRatingsForProfile(profileId)

    suspend fun createGoal(
        profileId: Long,
        title: String,
        startDateIso: String,
        endDateIso: String,
    ): Long {
        val clean = title.trim().ifEmpty { "Goal" }
        val start = minOf(startDateIso, endDateIso)
        val end = maxOf(startDateIso, endDateIso)
        return withContext(Dispatchers.IO) {
            goalDao.insert(
                GoalEntity(
                    profileId = profileId,
                    title = clean,
                    startDateIso = start,
                    endDateIso = end,
                    createdAt = System.currentTimeMillis(),
                ),
            ).also { scheduleAutoBackup() }
        }
    }

    suspend fun updateGoal(
        goalId: Long,
        title: String,
        startDateIso: String,
        endDateIso: String,
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val start = minOf(startDateIso, endDateIso)
        val end = maxOf(startDateIso, endDateIso)
        withContext(Dispatchers.IO) {
            goalDao.update(goalId, clean, start, end)
            scheduleAutoBackup()
        }
    }

    suspend fun deleteGoal(goalId: Long) {
        withContext(Dispatchers.IO) {
            goalDao.deleteById(goalId)
            scheduleAutoBackup()
        }
    }

    suspend fun setGoalRating(profileId: Long, goalId: Long, dateIso: String, rating: Int?) {
        withContext(Dispatchers.IO) {
            database.withTransaction {
                if (rating == null || rating !in 1..5) {
                    goalDao.deleteRating(goalId, dateIso)
                } else {
                    goalDao.upsertRating(
                        GoalRatingEntity(
                            goalId = goalId,
                            profileId = profileId,
                            dateIso = dateIso,
                            rating = rating,
                            updatedAt = System.currentTimeMillis(),
                        ),
                    )
                }
            }
            scheduleAutoBackup()
        }
    }

    // --- Daily Expenses ---

    fun observeExpensesForDate(profileId: Long, dateIso: String): Flow<List<ExpenseEntity>> =
        expenseDao.observeForDate(profileId, dateIso)

    fun observeAllExpenses(profileId: Long): Flow<List<ExpenseEntity>> =
        expenseDao.observeByProfile(profileId)

    suspend fun addExpense(
        profileId: Long,
        dateIso: String,
        item: String,
        amount: Double,
        note: String,
    ): Long {
        val cleanItem = item.trim().ifEmpty { "Expense" }
        val cleanNote = note.trim()
        val safeAmount = amount.coerceAtLeast(0.0)
        val now = System.currentTimeMillis()
        return withContext(Dispatchers.IO) {
            expenseDao.insert(
                ExpenseEntity(
                    profileId = profileId,
                    dateIso = dateIso,
                    item = cleanItem,
                    amount = safeAmount,
                    note = cleanNote,
                    createdAt = now,
                    updatedAt = now,
                ),
            ).also { scheduleAutoBackup() }
        }
    }

    suspend fun updateExpense(
        profileId: Long,
        expenseId: Long,
        item: String,
        amount: Double,
        note: String,
    ) {
        val cleanItem = item.trim().ifEmpty { "Expense" }
        val cleanNote = note.trim()
        val safeAmount = amount.coerceAtLeast(0.0)
        withContext(Dispatchers.IO) {
            expenseDao.update(
                expenseId = expenseId,
                profileId = profileId,
                item = cleanItem,
                amount = safeAmount,
                note = cleanNote,
                updatedAt = System.currentTimeMillis(),
            )
            scheduleAutoBackup()
        }
    }

    suspend fun deleteExpense(profileId: Long, expenseId: Long) {
        withContext(Dispatchers.IO) {
            expenseDao.deleteById(expenseId, profileId)
            scheduleAutoBackup()
        }
    }

    // --- Reminders (Offline AlarmManager + Room) ---

    fun observeReminders(profileId: Long): Flow<List<ReminderEntity>> =
        reminderDao.observeByProfile(profileId)

    suspend fun createReminder(
        profileId: Long,
        title: String,
        note: String,
        dateIso: String,
        hour: Int,
        minute: Int,
        triggerAtMillis: Long,
    ): Long {
        val cleanTitle = title.trim().ifEmpty { "Reminder" }
        val cleanNote = note.trim()
        val now = System.currentTimeMillis()
        val entity = ReminderEntity(
            profileId = profileId,
            title = cleanTitle,
            note = cleanNote,
            dateIso = dateIso,
            hour = hour.coerceIn(0, 23),
            minute = minute.coerceIn(0, 59),
            triggerAtMillis = triggerAtMillis,
            isEnabled = true,
            createdAt = now,
        )
        return withContext(Dispatchers.IO) {
            val id = reminderDao.insert(entity)
            val savedEntity = entity.copy(id = id)
            reminderScheduler?.schedule(savedEntity)
            syncSingleReminderUpsert(profileId, savedEntity)
            scheduleAutoBackup()
            id
        }
    }

    suspend fun updateReminder(
        profileId: Long,
        reminderId: Long,
        title: String,
        note: String,
        dateIso: String,
        hour: Int,
        minute: Int,
        triggerAtMillis: Long,
        isEnabled: Boolean,
    ) {
        val cleanTitle = title.trim().ifEmpty { "Reminder" }
        val cleanNote = note.trim()
        withContext(Dispatchers.IO) {
            reminderDao.update(
                reminderId = reminderId,
                profileId = profileId,
                title = cleanTitle,
                note = cleanNote,
                dateIso = dateIso,
                hour = hour.coerceIn(0, 23),
                minute = minute.coerceIn(0, 59),
                triggerAtMillis = triggerAtMillis,
                isEnabled = isEnabled,
            )
            reminderDao.getById(reminderId)?.let { rem ->
                if (rem.isEnabled) {
                    reminderScheduler?.schedule(rem)
                    syncSingleReminderUpsert(profileId, rem)
                } else {
                    reminderScheduler?.cancel(reminderId)
                    rem.calendarEventId?.let { evId ->
                        googleCalendarSyncManager?.deleteEvent(evId)
                        reminderDao.setCalendarEventId(reminderId, profileId, null)
                        requestGoogleSyncIfLinked(profileId)
                    }
                }
            }
            scheduleAutoBackup()
        }
    }

    suspend fun toggleReminderEnabled(profileId: Long, reminderId: Long, isEnabled: Boolean) {
        withContext(Dispatchers.IO) {
            val existing = reminderDao.getById(reminderId)
            reminderDao.setEnabled(reminderId, profileId, isEnabled)
            if (isEnabled) {
                reminderDao.getById(reminderId)?.let { rem ->
                    reminderScheduler?.schedule(rem)
                    syncSingleReminderUpsert(profileId, rem)
                }
            } else {
                reminderScheduler?.cancel(reminderId)
                existing?.calendarEventId?.let { evId ->
                    googleCalendarSyncManager?.deleteEvent(evId)
                    reminderDao.setCalendarEventId(reminderId, profileId, null)
                    requestGoogleSyncIfLinked(profileId)
                }
            }
            scheduleAutoBackup()
        }
    }

    suspend fun deleteReminder(profileId: Long, reminderId: Long) {
        withContext(Dispatchers.IO) {
            val existing = reminderDao.getById(reminderId)
            reminderScheduler?.cancel(reminderId)
            existing?.calendarEventId?.let { evId ->
                googleCalendarSyncManager?.deleteEvent(evId)
                requestGoogleSyncIfLinked(profileId)
            }
            reminderDao.deleteById(reminderId, profileId)
            scheduleAutoBackup()
        }
    }

    // --- Google Calendar Sync (Per-Profile, via CalendarContract) ---

    fun hasCalendarPermissions(): Boolean =
        googleCalendarSyncManager?.hasCalendarPermissions() == true

    suspend fun listDeviceCalendars(): List<DeviceCalendar> = withContext(Dispatchers.IO) {
        googleCalendarSyncManager?.listGoogleCalendars().orEmpty()
    }

    suspend fun linkGoogleCalendar(profileId: Long, calendar: DeviceCalendar): Int {
        return withContext(Dispatchers.IO) {
            profileDao.updateGoogleCalendar(
                profileId = profileId,
                accountName = calendar.accountName,
                calendarId = calendar.calendarId,
                calendarName = calendar.displayName,
            )
            val syncedCount = syncProfileRemindersToGoogleCalendar(profileId)
            scheduleAutoBackup()
            syncedCount
        }
    }

    suspend fun unlinkGoogleCalendar(profileId: Long) {
        withContext(Dispatchers.IO) {
            profileDao.updateGoogleCalendar(
                profileId = profileId,
                accountName = null,
                calendarId = null,
                calendarName = null,
            )
            scheduleAutoBackup()
        }
    }

    fun triggerAutoCalendarSync(profileId: Long? = preferences.activeProfileId.value) {
        val targetId = profileId ?: return
        val manager = googleCalendarSyncManager ?: return
        if (!manager.hasCalendarPermissions()) return
        calendarRetryJob?.cancel()
        calendarRetryJob = appScope.launch {
            runCatching {
                syncProfileRemindersToGoogleCalendar(targetId)
            }
        }
    }

    suspend fun syncAllLinkedProfilesToGoogleCalendar() {
        val manager = googleCalendarSyncManager ?: return
        if (!manager.hasCalendarPermissions()) return
        withContext(Dispatchers.IO) {
            profileDao.getAll()
                .filter { it.googleCalendarId != null }
                .forEach { profile ->
                    runCatching { syncProfileRemindersToGoogleCalendar(profile.id) }
                }
        }
    }

    suspend fun syncProfileRemindersToGoogleCalendar(profileId: Long): Int {
        val manager = googleCalendarSyncManager ?: return 0
        if (!manager.hasCalendarPermissions()) return 0
        return calendarSyncMutex.withLock {
            withContext(Dispatchers.IO) {
                val profile = profileDao.getById(profileId) ?: return@withContext 0
                val calendarId = profile.googleCalendarId ?: return@withContext 0
                manager.ensureSyncEnabled(profile.googleAccountName)
                val reminders = reminderDao.getByProfile(profileId).filter { it.isEnabled }
                var syncedCount = 0
                reminders.forEach { reminder ->
                    val eventId = manager.upsertReminderEvent(
                        calendarId = calendarId,
                        existingEventId = reminder.calendarEventId,
                        reminder = reminder,
                    )
                    if (eventId != null && eventId != reminder.calendarEventId) {
                        reminderDao.setCalendarEventId(reminder.id, profileId, eventId)
                    }
                    if (eventId != null) syncedCount++
                }
                manager.requestCalendarSync(profile.googleAccountName)
                scheduleDelayedSyncRetry(profile.googleAccountName)
                syncedCount
            }
        }
    }

    suspend fun loadGoogleEventsForDate(profileId: Long, dateIso: String): List<CalendarEventItem> {
        val manager = googleCalendarSyncManager ?: return emptyList()
        if (!manager.hasCalendarPermissions()) return emptyList()
        return withContext(Dispatchers.IO) {
            val profile = profileDao.getById(profileId) ?: return@withContext emptyList()
            val calendarId = profile.googleCalendarId ?: return@withContext emptyList()
            val calName = profile.googleCalendarName ?: profile.googleAccountName ?: "Google Calendar"
            manager.loadEventsForDate(calendarId, dateIso, calName)
        }
    }

    private suspend fun syncSingleReminderUpsert(profileId: Long, reminder: ReminderEntity) {
        val manager = googleCalendarSyncManager ?: return
        if (!manager.hasCalendarPermissions() || !reminder.isEnabled) return
        val profile = profileDao.getById(profileId) ?: return
        val calendarId = profile.googleCalendarId ?: return
        val eventId = manager.upsertReminderEvent(
            calendarId = calendarId,
            existingEventId = reminder.calendarEventId,
            reminder = reminder,
        )
        if (eventId != null && eventId != reminder.calendarEventId) {
            reminderDao.setCalendarEventId(reminder.id, profileId, eventId)
        }
        manager.requestCalendarSync(profile.googleAccountName)
        scheduleDelayedSyncRetry(profile.googleAccountName)
    }

    private suspend fun requestGoogleSyncIfLinked(profileId: Long) {
        val manager = googleCalendarSyncManager ?: return
        val profile = profileDao.getById(profileId) ?: return
        if (profile.googleCalendarId != null) {
            manager.requestCalendarSync(profile.googleAccountName)
            scheduleDelayedSyncRetry(profile.googleAccountName)
        }
    }

    private fun scheduleDelayedSyncRetry(accountName: String?) {
        val manager = googleCalendarSyncManager ?: return
        val clean = accountName?.trim().orEmpty()
        if (clean.isEmpty()) return
        appScope.launch {
            delay(3_500L)
            manager.requestCalendarSync(clean)
        }
    }

    // --- Backup & Restore ---

    suspend fun exportBackup(passphrase: String? = null): String {
        return withContext(Dispatchers.IO) {
            val profiles = profileDao.getAll()
            val dailyByProfile = dailyEntryDao.getAll().groupBy { it.profileId }
            val pagesByProfile = customPageDao.getAll().groupBy { it.profileId }
            val pinsByProfile = pinnedSlotDao.getAll().groupBy { it.profileId }
            val habitsByProfile = habitDao.getAll().groupBy { it.profileId }
            val habitRatingsByHabit = habitDao.getAllRatings().groupBy { it.habitId }
            val goalsByProfile = goalDao.getAll().groupBy { it.profileId }
            val goalRatingsByGoal = goalDao.getAllRatings().groupBy { it.goalId }
            val expensesByProfile = expenseDao.getAll().groupBy { it.profileId }
            val remindersByProfile = reminderDao.getAll().groupBy { it.profileId }

            val backupProfiles = profiles.map { profile ->
                val pages = pagesByProfile[profile.id].orEmpty()
                val pageIdToIndex = pages.mapIndexed { index, page -> page.id to index }.toMap()
                val pins = pinsByProfile[profile.id].orEmpty().associateBy { it.slotIndex }
                val slotIndices = (0..2).map { slotIdx ->
                    pins[slotIdx]?.customPageId?.let { pageIdToIndex[it] }
                }

                BackupProfile(
                    name = profile.name,
                    createdAt = profile.createdAt,
                    dailyEntries = dailyByProfile[profile.id].orEmpty().map { entry ->
                        BackupDailyEntry(
                            dateIso = entry.dateIso,
                            content = entry.content,
                            updatedAt = entry.updatedAt,
                        )
                    },
                    customPages = pages.map { page ->
                        BackupCustomPage(
                            title = page.title,
                            content = page.content,
                            createdAt = page.createdAt,
                            updatedAt = page.updatedAt,
                        )
                    },
                    pinnedSlotPageIndices = slotIndices,
                    habits = habitsByProfile[profile.id].orEmpty().map { habit ->
                        BackupHabit(
                            title = habit.title,
                            createdAt = habit.createdAt,
                            ratings = habitRatingsByHabit[habit.id].orEmpty().map { r ->
                                BackupDayRating(r.dateIso, r.rating, r.updatedAt)
                            },
                        )
                    },
                    goals = goalsByProfile[profile.id].orEmpty().map { goal ->
                        BackupGoal(
                            title = goal.title,
                            startDateIso = goal.startDateIso,
                            endDateIso = goal.endDateIso,
                            createdAt = goal.createdAt,
                            ratings = goalRatingsByGoal[goal.id].orEmpty().map { r ->
                                BackupDayRating(r.dateIso, r.rating, r.updatedAt)
                            },
                        )
                    },
                    expenses = expensesByProfile[profile.id].orEmpty().map { exp ->
                        BackupExpense(
                            dateIso = exp.dateIso,
                            item = exp.item,
                            amount = exp.amount,
                            note = exp.note,
                            createdAt = exp.createdAt,
                            updatedAt = exp.updatedAt,
                        )
                    },
                    reminders = remindersByProfile[profile.id].orEmpty().map { rem ->
                        BackupReminder(
                            title = rem.title,
                            note = rem.note,
                            dateIso = rem.dateIso,
                            hour = rem.hour,
                            minute = rem.minute,
                            triggerAtMillis = rem.triggerAtMillis,
                            isEnabled = rem.isEnabled,
                            createdAt = rem.createdAt,
                        )
                    },
                    googleAccountName = profile.googleAccountName,
                    googleCalendarId = profile.googleCalendarId,
                    googleCalendarName = profile.googleCalendarName,
                )
            }

            val mediaMap = mutableMapOf<String, String>()
            if (mediaStorage != null) {
                val referencedFiles = (
                    dailyByProfile.values.flatten().map { it.content } +
                        pagesByProfile.values.flatten().map { it.content }
                    ).flatMap { PageDocument.deserialize(it).imageFileNames() }.distinct()
                referencedFiles.forEach { fileName ->
                    mediaStorage.readStandardMediaBytes(fileName)?.let { bytes ->
                        mediaMap[fileName] = java.util.Base64.getEncoder().encodeToString(bytes)
                    }
                }
            }

            val payload = OliveBackup(
                exportedAtEpochMs = System.currentTimeMillis(),
                profiles = backupProfiles,
                mediaBase64 = mediaMap,
            )
            val plainJson = json.encodeToString(OliveBackup.serializer(), payload)
            val trimmedPass = passphrase?.trim().orEmpty()
            if (trimmedPass.isEmpty()) {
                plainJson
            } else {
                val encrypted = BackupCrypto.encrypt(plainJson, trimmedPass)
                val envelope = OliveEncryptedBackupEnvelope(
                    saltBase64 = encrypted.saltBase64,
                    ivBase64 = encrypted.ivBase64,
                    ciphertextBase64 = encrypted.ciphertextBase64,
                )
                json.encodeToString(OliveEncryptedBackupEnvelope.serializer(), envelope)
            }
        }
    }

    fun parseBackup(rawText: String, passphrase: String? = null): BackupParseResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return BackupParseResult.Error("Backup file is empty.")
        }

        // Check if encrypted envelope
        if (trimmed.contains(OliveEncryptedBackupEnvelope.FORMAT_ID)) {
            val envelope = runCatching {
                json.decodeFromString(OliveEncryptedBackupEnvelope.serializer(), trimmed)
            }.getOrNull()
            if (envelope != null && envelope.format == OliveEncryptedBackupEnvelope.FORMAT_ID) {
                if (passphrase.isNullOrEmpty()) {
                    return BackupParseResult.NeedsPassphrase
                }
                val decryptedJson = runCatching {
                    BackupCrypto.decrypt(
                        BackupCrypto.EncryptedPayload(
                            saltBase64 = envelope.saltBase64,
                            ivBase64 = envelope.ivBase64,
                            ciphertextBase64 = envelope.ciphertextBase64,
                        ),
                        passphrase,
                    )
                }.getOrElse {
                    return BackupParseResult.Error("Incorrect passphrase or corrupted encrypted backup.")
                }
                return parsePlainBackup(decryptedJson)
            }
        }

        return parsePlainBackup(trimmed)
    }

    private fun parsePlainBackup(rawJson: String): BackupParseResult {
        val backup = runCatching {
            json.decodeFromString(OliveBackup.serializer(), rawJson)
        }.getOrElse {
            return BackupParseResult.Error("File is not a valid Olive 2027 backup.")
        }

        if (backup.app != "Olive" || backup.profiles.isEmpty()) {
            return BackupParseResult.Error("Backup contains no Olive profiles.")
        }

        return BackupParseResult.Ready(
            BackupPreview(
                exportedAtEpochMs = backup.exportedAtEpochMs,
                profileCount = backup.profiles.size,
                dailyEntryCount = backup.profiles.sumOf { it.dailyEntries.size },
                customPageCount = backup.profiles.sumOf { it.customPages.size },
                backup = backup,
            ),
        )
    }

    /** Atomically replaces local diary profiles/entries/pages/pins from a validated backup. */
    suspend fun restoreBackup(backup: OliveBackup) {
        withContext(Dispatchers.IO) {
            val previousProfiles = profileDao.getAll()
            database.withTransaction {
                profileDao.deleteAll()
                var firstNewProfileId: Long? = null

                for (backupProfile in backup.profiles) {
                    val profileId = profileDao.insert(
                        ProfileEntity(
                            name = backupProfile.name.trim().ifEmpty { DEFAULT_PROFILE_NAME },
                            createdAt = backupProfile.createdAt,
                            googleAccountName = backupProfile.googleAccountName,
                            googleCalendarId = backupProfile.googleCalendarId,
                            googleCalendarName = backupProfile.googleCalendarName,
                        ),
                    )
                    if (firstNewProfileId == null) firstNewProfileId = profileId

                    for (entry in backupProfile.dailyEntries) {
                        if (entry.content.isNotEmpty()) {
                            dailyEntryDao.upsert(
                                DailyEntryEntity(
                                    profileId = profileId,
                                    dateIso = entry.dateIso,
                                    content = entry.content,
                                    updatedAt = entry.updatedAt,
                                ),
                            )
                        }
                    }

                    val insertedPageIds = backupProfile.customPages.map { page ->
                        customPageDao.insert(
                            CustomPageEntity(
                                profileId = profileId,
                                title = page.title.trim().ifEmpty { "Untitled Page" },
                                content = page.content,
                                createdAt = page.createdAt,
                                updatedAt = page.updatedAt,
                            ),
                        )
                    }

                    backupProfile.pinnedSlotPageIndices.take(3).forEachIndexed { slotIndex, pageIdx ->
                        val pageId = pageIdx?.let { insertedPageIds.getOrNull(it) }
                        if (pageId != null) {
                            pinnedSlotDao.upsert(
                                PinnedSlotEntity(
                                    profileId = profileId,
                                    slotIndex = slotIndex,
                                    customPageId = pageId,
                                ),
                            )
                        }
                    }

                    backupProfile.habits.forEach { backupHabit ->
                        val habitId = habitDao.insert(
                            HabitEntity(
                                profileId = profileId,
                                title = backupHabit.title.trim().ifEmpty { "Habit" },
                                createdAt = backupHabit.createdAt,
                            ),
                        )
                        backupHabit.ratings.forEach { r ->
                            if (r.rating in 1..5) {
                                habitDao.upsertRating(
                                    HabitRatingEntity(
                                        habitId = habitId,
                                        profileId = profileId,
                                        dateIso = r.dateIso,
                                        rating = r.rating,
                                        updatedAt = r.updatedAt,
                                    ),
                                )
                            }
                        }
                    }

                    backupProfile.goals.forEach { backupGoal ->
                        val goalId = goalDao.insert(
                            GoalEntity(
                                profileId = profileId,
                                title = backupGoal.title.trim().ifEmpty { "Goal" },
                                startDateIso = backupGoal.startDateIso,
                                endDateIso = backupGoal.endDateIso,
                                createdAt = backupGoal.createdAt,
                            ),
                        )
                        backupGoal.ratings.forEach { r ->
                            if (r.rating in 1..5) {
                                goalDao.upsertRating(
                                    GoalRatingEntity(
                                        goalId = goalId,
                                        profileId = profileId,
                                        dateIso = r.dateIso,
                                        rating = r.rating,
                                        updatedAt = r.updatedAt,
                                    ),
                                )
                            }
                        }
                    }

                    backupProfile.expenses.forEach { exp ->
                        expenseDao.insert(
                            ExpenseEntity(
                                profileId = profileId,
                                dateIso = exp.dateIso,
                                item = exp.item.trim().ifEmpty { "Expense" },
                                amount = exp.amount.coerceAtLeast(0.0),
                                note = exp.note.trim(),
                                createdAt = exp.createdAt,
                                updatedAt = exp.updatedAt,
                            ),
                        )
                    }

                    backupProfile.reminders.forEach { rem ->
                        val remEntity = ReminderEntity(
                            profileId = profileId,
                            title = rem.title.trim().ifEmpty { "Reminder" },
                            note = rem.note.trim(),
                            dateIso = rem.dateIso,
                            hour = rem.hour.coerceIn(0, 23),
                            minute = rem.minute.coerceIn(0, 59),
                            triggerAtMillis = rem.triggerAtMillis,
                            isEnabled = rem.isEnabled,
                            createdAt = rem.createdAt,
                        )
                        val newRemId = reminderDao.insert(remEntity)
                        reminderScheduler?.schedule(remEntity.copy(id = newRemId))
                    }
                }

                if (firstNewProfileId != null) {
                    preferences.setActiveProfileId(firstNewProfileId)
                }
            }

            // Restore embedded standard media files and clean up old Keystore keys.
            if (mediaStorage != null) {
                mediaStorage.clearAllStandardMedia()
                backup.mediaBase64.forEach { (fileName, b64) ->
                    runCatching {
                        val bytes = java.util.Base64.getDecoder().decode(b64)
                        mediaStorage.writeStandardMediaBytes(fileName, bytes)
                    }
                }
            }
            previousProfiles.forEach { old ->
                runCatching { secretCipher.deleteKey(old.id) }
            }
            triggerAutoCalendarSync(preferences.activeProfileId.value)
        }
    }

    companion object {
        const val DEFAULT_PROFILE_NAME = "Personal"
        val DEFAULT_CUSTOM_PAGES = listOf("Wish List", "To Buy", "To Learn")
        private const val AUTO_BACKUP_KEY_SLOT = 0L
    }
}
