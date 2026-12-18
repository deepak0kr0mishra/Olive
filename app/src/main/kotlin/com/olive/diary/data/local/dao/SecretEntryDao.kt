package com.olive.diary.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.olive.diary.data.local.entity.SecretEntryEntity
import kotlinx.coroutines.flow.Flow

/** Data access object for per-profile PIN-locked encrypted secret entries. */
@Dao
interface SecretEntryDao {
    @Query("SELECT EXISTS(SELECT 1 FROM secret_entries WHERE profile_id = :profileId)")
    fun observeHasPin(profileId: Long): Flow<Boolean>

    @Query("SELECT * FROM secret_entries WHERE profile_id = :profileId LIMIT 1")
    suspend fun getByProfile(profileId: Long): SecretEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SecretEntryEntity)

    @Query(
        "UPDATE secret_entries SET encrypted_content_base64 = :encryptedContentBase64, " +
            "updated_at = :updatedAt WHERE profile_id = :profileId",
    )
    suspend fun updateEncryptedContent(
        profileId: Long,
        encryptedContentBase64: String,
        updatedAt: Long,
    )

    @Query(
        "UPDATE secret_entries SET pin_hash_base64 = :pinHashBase64, " +
            "pin_salt_base64 = :pinSaltBase64, updated_at = :updatedAt " +
            "WHERE profile_id = :profileId",
    )
    suspend fun updatePinHash(
        profileId: Long,
        pinHashBase64: String,
        pinSaltBase64: String,
        updatedAt: Long,
    )

    @Query("DELETE FROM secret_entries WHERE profile_id = :profileId")
    suspend fun deleteByProfile(profileId: Long)
}
