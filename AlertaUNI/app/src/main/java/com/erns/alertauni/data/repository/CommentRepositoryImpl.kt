package com.erns.alertauni.data.repository

import android.util.Log
import com.erns.alertauni.data.model.CommentDto
import com.erns.alertauni.data.model.CommentEntity
import com.erns.alertauni.data.model.CommentReceipt
import com.erns.alertauni.data.model.CommentRequest
import com.erns.alertauni.data.model.CommentResponse
import com.erns.alertauni.data.remote.CommentDataSource
import com.erns.alertauni.data.remote.CommentRealtimeHandle
import com.erns.alertauni.security.SharedSessionRepository
import com.erns.alertauni.security.SharedSessionState
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

class CommentRepositoryImpl @Inject constructor(
    private val commentDataSource: CommentDataSource,
    private val sessionRepository: SharedSessionRepository,
) : CommentRepository {

    private inline fun <T> safe(label: String, block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("CommentRepositoryImpl", "Error $label: ${e.message}")
        Result.failure(e)
    }

    override suspend fun sendComment(commentRequest: CommentRequest): Result<CommentReceipt> =
        safe("sending comment") { commentDataSource.callInsertEndpoint(commentRequest) }

    override suspend fun getComments(commentDto: CommentDto): Result<List<CommentEntity>> =
        safe("fetching comments") {
            commentDataSource.callCommentsEndpoint(commentDto).data.map { it.toEntity() }
        }

    override suspend fun getCommentDetail(commentId: Long): Result<CommentEntity> =
        safe("fetching comment detail") {
            commentDataSource.callCommentDetailEndpoint(commentId).toEntity()
        }

    override suspend fun openRealtime(postId: Long): Result<CommentRealtimeHandle> =
        safe("opening realtime") { commentDataSource.openCommentChannel(postId) }

    private fun CommentResponse.toEntity(): CommentEntity {
        val me = (sessionRepository.state.value as? SharedSessionState.Authorized)?.user
        val mine = me != null &&
            ((author_id.isNotBlank() && author_id == me.id) || (email.isNotBlank() && email == me.email))
        return CommentEntity(
            id = id,
            postId = post_id,
            authorName = author_name,
            content = content,
            email = email,
            isMine = mine,
            publishedDate = published_date,
            createdAt = created_at
        )
    }
}
