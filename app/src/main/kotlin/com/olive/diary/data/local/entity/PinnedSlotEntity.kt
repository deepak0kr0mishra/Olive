package com.olive.diary.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/** Maps one of the three bottom home screen pin slots (0..2) to a custom page for a profile. */
@Entity(
    tableName = "pinned_slots",
    primaryKeys = ["profile_id", "slot_index"],
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profile_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CustomPageEntity::class,
            parentColumns = ["id"],
            childColumns = ["custom_page_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["custom_page_id"]),
    ],
)
data class PinnedSlotEntity(
    @ColumnInfo(name = "profile_id")
    val profileId: Long,
    @ColumnInfo(name = "slot_index")
    val slotIndex: Int,
    @ColumnInfo(name = "custom_page_id")
    val customPageId: Long,
)
