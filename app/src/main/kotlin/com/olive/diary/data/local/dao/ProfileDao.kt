package com.olive.diary.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.olive.diary.data.local.entity.ProfileEntity
import kotlinx.coroutines.flow.Flow

/** Data access object for diary profiles. */
@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY created_at ASC, id ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY created_at ASC, id ASC")
    suspend fun getAll(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :profileId LIMIT 1")
    fun observeById(profileId: Long): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles WHERE id = :profileId LIMIT 1")
    suspend fun getById(profileId: Long): ProfileEntity?

    @Query("SELECT * FROM profiles WHERE sync_id = :syncId LIMIT 1")
    suspend fun getBySyncId(syncId: String): ProfileEntity?

    @Query("SELECT COUNT(*) FROM profiles")
    suspend fun count(): Int

    @Insert
    suspend fun insert(profile: ProfileEntity): Long

    @Query("UPDATE profiles SET name = :name, updated_at = :updatedAt WHERE id = :profileId")
    suspend fun rename(profileId: Long, name: String, updatedAt: Long = System.currentTimeMillis())

    @Query(
        "UPDATE profiles SET google_account_name = :accountName, google_calendar_id = :calendarId, " +
            "google_calendar_name = :calendarName, updated_at = :updatedAt WHERE id = :profileId",
    )
    suspend fun updateGoogleCalendar(
        profileId: Long,
        accountName: String?,
        calendarId: Long?,
        calendarName: String?,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM profiles WHERE id = :profileId")
    suspend fun deleteById(profileId: Long)

    @Query("DELETE FROM profiles")
    suspend fun deleteAll()
}
