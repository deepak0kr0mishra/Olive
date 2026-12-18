package com.olive.diary.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.olive.diary.data.local.entity.SecretPageEntity
import kotlinx.coroutines.flow.Flow

/** Data access object for encrypted hidden secret pages per profile. */
@Dao
interface SecretPageDao {
    @Query("SELECT * FROM secret_pages WHERE profile_id = :profileId ORDER BY updated_at DESC, id DESC")
    fun observeByProfile(profileId: Long): Flow<List<SecretPageEntity>>

    @Query("SELECT * FROM secret_pages WHERE profile_id = :profileId ORDER BY updated_at DESC, id DESC")
    suspend fun getByProfile(profileId: Long): List<SecretPageEntity>

    @Query("SELECT * FROM secret_pages WHERE id = :pageId LIMIT 1")
    suspend fun getById(pageId: Long): SecretPageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(page: SecretPageEntity): Long

    @Query(
        "UPDATE secret_pages SET title_encrypted_base64 = :titleEncryptedBase64, " +
            "updated_at = :updatedAt WHERE id = :pageId",
    )
    suspend fun updateTitle(pageId: Long, titleEncryptedBase64: String, updatedAt: Long)

    @Query(
        "UPDATE secret_pages SET content_encrypted_base64 = :contentEncryptedBase64, " +
            "updated_at = :updatedAt WHERE id = :pageId",
    )
    suspend fun updateContent(pageId: Long, contentEncryptedBase64: String, updatedAt: Long)

    @Query("DELETE FROM secret_pages WHERE id = :pageId")
    suspend fun deleteById(pageId: Long)

    @Query("DELETE FROM secret_pages WHERE profile_id = :profileId")
    suspend fun deleteByProfile(profileId: Long)
}
