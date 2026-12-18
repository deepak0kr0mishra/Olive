package com.olive.diary.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

/** Stores a profile's PBKDF2-hashed PIN and AES-256-GCM encrypted secret page ciphertext. */
@Entity(
    tableName = "secret_entries",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SecretEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "profile_id")
    val profileId: Long,
    @ColumnInfo(name = "pin_hash_base64")
    val pinHashBase64: String,
    @ColumnInfo(name = "pin_salt_base64")
    val pinSaltBase64: String,
    @ColumnInfo(name = "encrypted_content_base64")
    val encryptedContentBase64: String,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
