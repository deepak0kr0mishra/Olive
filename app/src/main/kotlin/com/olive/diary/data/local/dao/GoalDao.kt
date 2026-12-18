package com.olive.diary.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.olive.diary.data.local.entity.GoalEntity
import com.olive.diary.data.local.entity.GoalRatingEntity
import kotlinx.coroutines.flow.Flow

/** Data access object for date-bounded goals and their 1-to-5 star ratings. */
@Dao
interface GoalDao {
    @Query("SELECT * FROM goals WHERE profile_id = :profileId ORDER BY start_date_iso ASC, id ASC")
    fun observeByProfile(profileId: Long): Flow<List<GoalEntity>>

    @Query(
        "SELECT * FROM goals WHERE profile_id = :profileId " +
            "AND start_date_iso <= :dateIso AND end_date_iso >= :dateIso " +
            "ORDER BY start_date_iso ASC, id ASC",
    )
    fun observeActiveForDate(profileId: Long, dateIso: String): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals ORDER BY profile_id ASC, id ASC")
    suspend fun getAll(): List<GoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: GoalEntity): Long

    @Query(
        "UPDATE goals SET title = :title, start_date_iso = :startDateIso, " +
            "end_date_iso = :endDateIso WHERE id = :goalId",
    )
    suspend fun update(goalId: Long, title: String, startDateIso: String, endDateIso: String)

    @Query("DELETE FROM goals WHERE id = :goalId")
    suspend fun deleteById(goalId: Long)

    @Query("SELECT * FROM goal_ratings WHERE profile_id = :profileId AND date_iso = :dateIso")
    fun observeRatingsForDate(profileId: Long, dateIso: String): Flow<List<GoalRatingEntity>>

    @Query("SELECT * FROM goal_ratings WHERE profile_id = :profileId")
    fun observeAllRatingsForProfile(profileId: Long): Flow<List<GoalRatingEntity>>

    @Query("SELECT * FROM goal_ratings ORDER BY profile_id ASC, date_iso ASC")
    suspend fun getAllRatings(): List<GoalRatingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRating(rating: GoalRatingEntity)

    @Query("DELETE FROM goal_ratings WHERE goal_id = :goalId AND date_iso = :dateIso")
    suspend fun deleteRating(goalId: Long, dateIso: String)
}
