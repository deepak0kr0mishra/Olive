package com.olive.diary.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.olive.diary.data.local.entity.DailyEntryEntity
import kotlinx.coroutines.flow.Flow

/** Data access object for 2027 daily diary entries. */
@Dao
interface DailyEntryDao {
    @Query(
        "SELECT date_iso FROM daily_entries " +
            "WHERE profile_id = :profileId AND date_iso LIKE :monthPrefix || '%' " +
            "AND LENGTH(TRIM(content)) > 0 " +
            "UNION " +
            "SELECT date_iso FROM habit_ratings " +
            "WHERE profile_id = :profileId AND date_iso LIKE :monthPrefix || '%' " +
            "UNION " +
            "SELECT date_iso FROM goal_ratings " +
            "WHERE profile_id = :profileId AND date_iso LIKE :monthPrefix || '%'",
    )
    fun observeNonEmptyDatesForMonth(profileId: Long, monthPrefix: String): Flow<List<String>>

    @Query("SELECT * FROM daily_entries WHERE profile_id = :profileId ORDER BY date_iso ASC")
    fun observeByProfile(profileId: Long): Flow<List<DailyEntryEntity>>

    @Query("SELECT * FROM daily_entries WHERE profile_id = :profileId ORDER BY date_iso ASC")
    suspend fun getByProfile(profileId: Long): List<DailyEntryEntity>

    @Query(
        "SELECT * FROM daily_entries " +
            "WHERE profile_id = :profileId AND date_iso = :dateIso LIMIT 1",
    )
    suspend fun getEntry(profileId: Long, dateIso: String): DailyEntryEntity?

    @Query("SELECT * FROM daily_entries ORDER BY profile_id ASC, date_iso ASC")
    suspend fun getAll(): List<DailyEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DailyEntryEntity)

    @Query("DELETE FROM daily_entries WHERE profile_id = :profileId AND date_iso = :dateIso")
    suspend fun deleteEntry(profileId: Long, dateIso: String)
}
