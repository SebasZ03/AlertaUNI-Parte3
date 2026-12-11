package com.erns.alertauni.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "post_drafts")
data class PostDraftEntity(
    @PrimaryKey
    val ownerUserId: String,

    val courseCatalogId: String,
    val title: String,
    val content: String,

    val isPrivate: Boolean,
    val receiverPrivate: String?,

    val allowComments: Boolean,

    val updatedAt: Long = System.currentTimeMillis()
)
