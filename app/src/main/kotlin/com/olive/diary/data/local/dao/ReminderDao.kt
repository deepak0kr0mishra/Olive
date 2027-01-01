package com.olive.diary.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.olive.diary.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

/** Data access object for profile-isolated reminders. */
@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE profile_id = :profileId ORDER BY trigger_at_millis ASC, id ASC")
    fun observeByProfile(profileId: Long): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY profile_id ASC, trigger_at_millis ASC, id ASC")
    suspend fun getAll(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE profile_id = :profileId ORDER BY trigger_at_millis ASC, id ASC")
    suspend fun getByProfile(profileId: Long): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getById(id: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE is_enabled = 1 AND trigger_at_millis > :nowMillis")
    suspend fun getEnabledFuture(nowMillis: Long): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ReminderEntity): Long

    @Query(
        "UPDATE reminders SET title = :title, note = :note, date_iso = :dateIso, " +
            "hour = :hour, minute = :minute, trigger_at_millis = :triggerAtMillis, is_enabled = :isEnabled " +
            "WHERE id = :reminderId AND profile_id = :profileId",
    )
    suspend fun update(
        reminderId: Long,
        profileId: Long,
        title: String,
        note: String,
        dateIso: String,
        hour: Int,
        minute: Int,
        triggerAtMillis: Long,
        isEnabled: Boolean,
    )

    @Query("UPDATE reminders SET is_enabled = :isEnabled WHERE id = :reminderId AND profile_id = :profileId")
    suspend fun setEnabled(reminderId: Long, profileId: Long, isEnabled: Boolean)

    @Query("UPDATE reminders SET calendar_event_id = :calendarEventId WHERE id = :reminderId AND profile_id = :profileId")
    suspend fun setCalendarEventId(reminderId: Long, profileId: Long, calendarEventId: Long?)

    @Query("DELETE FROM reminders WHERE id = :reminderId AND profile_id = :profileId")
    suspend fun deleteById(reminderId: Long, profileId: Long)
}
