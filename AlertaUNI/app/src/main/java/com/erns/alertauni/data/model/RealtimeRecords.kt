package com.erns.alertauni.data.model

import kotlinx.serialization.Serializable

/** Raw public.post row; resolve display metadata with GET_POST_DETAIL. */
@Serializable
data class PostChangeRecord(
    val post_id: Long,
    val request_id: String,
    val course_catalog_id: String,
    val author_id: String,
    val title: String,
    val content: String,
    val is_private: Boolean,
    val receiver_private: String? = null,
    val allow_comments: Boolean,
    val created_at: String,
    val comment_count: Int = 0,
    val archived: Boolean = false
)

/** Raw public.comment row; resolve author presentation with GET_COMMENT_DETAIL. */
@Serializable
data class CommentChangeRecord(
    val comment_id: Long,
    val post_id: Long,
    val author_id: String,
    val request_id: String,
    val content: String,
    val created_at: String
)

@Serializable
data class CommentReceipt(
    val comment_id: Long,
    val post_id: Long,
    val request_id: String,
    val created_at: String
)
