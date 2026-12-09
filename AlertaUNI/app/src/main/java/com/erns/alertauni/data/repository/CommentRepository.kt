package com.erns.alertauni.data.repository

import com.erns.alertauni.data.model.CommentDto
import com.erns.alertauni.data.model.CommentEntity
import com.erns.alertauni.data.model.CommentReceipt
import com.erns.alertauni.data.model.CommentRequest
import com.erns.alertauni.data.remote.CommentRealtimeHandle

interface CommentRepository {
    suspend fun sendComment(commentRequest: CommentRequest): Result<CommentReceipt>
    suspend fun getComments(commentDto: CommentDto): Result<List<CommentEntity>>
    suspend fun getCommentDetail(commentId: Long): Result<CommentEntity>
    suspend fun openRealtime(postId: Long): Result<CommentRealtimeHandle>
}
