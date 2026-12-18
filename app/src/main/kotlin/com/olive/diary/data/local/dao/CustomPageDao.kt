package com.olive.diary.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.olive.diary.data.local.entity.CustomPageEntity
import kotlinx.coroutines.flow.Flow

/** Data access object for user custom pages outside the 365 daily entries. */
@Dao
interface CustomPageDao {
    @Query(
        "SELECT * FROM custom_pages WHERE profile_id = :profileId " +
            "ORDER BY created_at ASC, id ASC",
    )
    fun observeByProfile(profileId: Long): Flow<List<CustomPageEntity>>

    @Query(
        "SELECT * FROM custom_pages WHERE profile_id = :profileId " +
            "ORDER BY created_at ASC, id ASC",
    )
    suspend fun getByProfile(profileId: Long): List<CustomPageEntity>

    @Query("SELECT * FROM custom_pages WHERE profile_id = :profileId AND sync_id = :syncId LIMIT 1")
    suspend fun getBySyncId(profileId: Long, syncId: String): CustomPageEntity?

    @Query("SELECT * FROM custom_pages WHERE id = :pageId LIMIT 1")
    fun observeById(pageId: Long): Flow<CustomPageEntity?>

    @Query("SELECT * FROM custom_pages WHERE id = :pageId LIMIT 1")
    suspend fun getById(pageId: Long): CustomPageEntity?

    @Query("SELECT * FROM custom_pages ORDER BY profile_id ASC, id ASC")
    suspend fun getAll(): List<CustomPageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(page: CustomPageEntity): Long

    @Query("UPDATE custom_pages SET title = :title, updated_at = :updatedAt WHERE id = :pageId")
    suspend fun updateTitle(pageId: Long, title: String, updatedAt: Long)

    @Query("UPDATE custom_pages SET content = :content, updated_at = :updatedAt WHERE id = :pageId")
    suspend fun updateContent(pageId: Long, content: String, updatedAt: Long)

    @Query("DELETE FROM custom_pages WHERE id = :pageId")
    suspend fun deleteById(pageId: Long)
}
