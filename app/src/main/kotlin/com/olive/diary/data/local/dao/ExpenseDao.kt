package com.olive.diary.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.olive.diary.data.local.entity.ExpenseEntity
import kotlinx.coroutines.flow.Flow

/** Data access object for profile-isolated daily expense items. */
@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE profile_id = :profileId AND date_iso = :dateIso ORDER BY created_at ASC, id ASC")
    fun observeForDate(profileId: Long, dateIso: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE profile_id = :profileId ORDER BY date_iso DESC, created_at ASC, id ASC")
    fun observeByProfile(profileId: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY profile_id ASC, date_iso ASC, id ASC")
    suspend fun getAll(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(expense: ExpenseEntity): Long

    @Query(
        "UPDATE expenses SET item = :item, amount = :amount, note = :note, updated_at = :updatedAt " +
            "WHERE id = :expenseId AND profile_id = :profileId",
    )
    suspend fun update(
        expenseId: Long,
        profileId: Long,
        item: String,
        amount: Double,
        note: String,
        updatedAt: Long,
    )

    @Query("DELETE FROM expenses WHERE id = :expenseId AND profile_id = :profileId")
    suspend fun deleteById(expenseId: Long, profileId: Long)
}
