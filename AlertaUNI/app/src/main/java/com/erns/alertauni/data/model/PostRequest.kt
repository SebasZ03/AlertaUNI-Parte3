package com.erns.alertauni.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class PostRequest(
@SerialName("course_catalog_id") val courseCatalogId: String,
@SerialName("title") val title: String,
@SerialName("content") val content: String,
@SerialName("allow_comments") val allowComments: Boolean,
@SerialName("request_id") val requestId: String = UUID.randomUUID().toString())
