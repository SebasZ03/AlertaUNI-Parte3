package com.erns.alertauni.data.model

import kotlinx.serialization.Serializable

@Serializable
data class CommentEntity (
    val id: Long,
    val postId: Long,
    val authorName: String,
    val content: String,
    val email: String,
    val isMine: Boolean,
    val publishedDate: String,
    val createdAt: String = ""
)
