package com.erns.alertauni.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(
    tableName = "pending_posts",
    indices = [
        Index(value = ["ownerUserId"]),
        Index(value = ["status"])
    ]
)
data class PendingPostEntity(
    @PrimaryKey
    val requestId: String,

    val ownerUserId: String,

    val courseCatalogId: String,
    val title: String,
    val content: String,

    val isPrivate: Boolean,
    val receiverPrivate: String?,

    val allowComments: Boolean,

    val status: String = "PENDING",

    val attempts: Int = 0,
    val lastError: String? = null,

    val localCreatedAt: Long = System.currentTimeMillis(),

    val postId: Long? = null,
    val serverCreatedAt: String? = null
)
