package com.erns.alertauni.data.model

import kotlinx.serialization.Serializable

@Serializable
data class CommentResponse (
    val id: Long,
    val post_id: Long,
    val author_name: String,
    val content: String,
    val email: String,
    val published_date: String,
    val request_id: String = "",
    val author_id: String = "",
    val created_at: String = ""
)
