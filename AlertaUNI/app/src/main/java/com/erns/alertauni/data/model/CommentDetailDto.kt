package com.erns.alertauni.data.model

import kotlinx.serialization.Serializable

/** Body of GET_COMMENT_DETAIL: {"comment_id":"456"}. */
@Serializable
data class CommentDetailDto(val comment_id: String)
