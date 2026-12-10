package com.erns.alertauni.data.model
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
@Serializable
data class PostPrivateResponse(
    val published: String,
    @SerialName("post_id") val post_id: Long,
    @SerialName("created_at") val created_at: String,
    @SerialName("request_id") val request_id: String)
