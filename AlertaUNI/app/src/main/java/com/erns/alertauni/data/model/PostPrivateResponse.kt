package com.erns.alertauni.data.model
import kotlinx.serialization.Serializable
@Serializable
data class PostPrivateResponse(val published: String, val post_id: Long, val created_at: String, val request_id: String)
