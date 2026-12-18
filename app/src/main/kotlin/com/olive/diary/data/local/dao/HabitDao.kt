package com.olive.diary.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.olive.diary.data.local.entity.HabitEntity
import com.olive.diary.data.local.entity.HabitRatingEntity
import kotlinx.coroutines.flow.Flow

/** Data access object for daily habits and their 1-to-5 star ratings. */
@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE profile_id = :profileId ORDER BY created_at ASC, id ASC")
    fun observeByProfile(profileId: Long): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE profile_id = :profileId ORDER BY created_at ASC, id ASC")
    suspend fun getByProfile(profileId: Long): List<HabitEntity>

    @Query("SELECT * FROM habits ORDER BY profile_id ASC, id ASC")
    suspend fun getAll(): List<HabitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(habit: HabitEntity): Long

    @Query("UPDATE habits SET title = :title WHERE id = :habitId")
    suspend fun rename(habitId: Long, title: String)

    @Query("DELETE FROM habits WHERE id = :habitId")
    suspend fun deleteById(habitId: Long)

    @Query("SELECT * FROM habit_ratings WHERE profile_id = :profileId AND date_iso = :dateIso")
    fun observeRatingsForDate(profileId: Long, dateIso: String): Flow<List<HabitRatingEntity>>

    @Query("SELECT * FROM habit_ratings WHERE profile_id = :profileId")
    fun observeAllRatingsForProfile(profileId: Long): Flow<List<HabitRatingEntity>>

    @Query("SELECT * FROM habit_ratings ORDER BY profile_id ASC, date_iso ASC")
    suspend fun getAllRatings(): List<HabitRatingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRating(rating: HabitRatingEntity)

    @Query("DELETE FROM habit_ratings WHERE habit_id = :habitId AND date_iso = :dateIso")
    suspend fun deleteRating(habitId: Long, dateIso: String)
}
