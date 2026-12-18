package com.olive.diary.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import com.olive.diary.data.local.entity.CustomPageEntity
import com.olive.diary.data.local.entity.PinnedSlotEntity
import kotlinx.coroutines.flow.Flow

/** Joined representation of a pinned home slot and its target custom page. */
data class PinnedSlotWithPage(
    @Embedded val slot: PinnedSlotEntity,
    @Relation(
        parentColumn = "custom_page_id",
        entityColumn = "id",
    )
    val page: CustomPageEntity?,
)

/** Data access object for the three home screen pinned slots per profile. */
@Dao
interface PinnedSlotDao {
    @androidx.room.Transaction
    @Query(
        "SELECT * FROM pinned_slots WHERE profile_id = :profileId " +
            "ORDER BY slot_index ASC",
    )
    fun observeByProfile(profileId: Long): Flow<List<PinnedSlotWithPage>>

    @Query("SELECT * FROM pinned_slots WHERE profile_id = :profileId ORDER BY slot_index ASC")
    suspend fun getByProfile(profileId: Long): List<PinnedSlotEntity>

    @Query("SELECT * FROM pinned_slots ORDER BY profile_id ASC, slot_index ASC")
    suspend fun getAll(): List<PinnedSlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(slot: PinnedSlotEntity)

    @Query("DELETE FROM pinned_slots WHERE profile_id = :profileId AND slot_index = :slotIndex")
    suspend fun deleteSlot(profileId: Long, slotIndex: Int)
}
