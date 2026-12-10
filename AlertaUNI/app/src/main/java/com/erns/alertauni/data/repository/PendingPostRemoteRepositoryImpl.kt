package com.erns.alertauni.data.repository

import com.erns.alertauni.data.local.PendingPostEntity
import com.erns.alertauni.data.model.PostAddResponse
import com.erns.alertauni.data.model.PostPrivateRequest
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.data.remote.AnnounceDataSource
import com.erns.alertauni.data.remote.PostDataSource
import kotlin.coroutines.cancellation.CancellationException
import javax.inject.Inject
import com.erns.alertauni.data.model.PostPrivateResponse

class PendingPostRemoteRepositoryImpl @Inject constructor(
    private val postDataSource: PostDataSource,
    private val announceDataSource: AnnounceDataSource
) : PendingPostRemoteRepository {

    override suspend fun sendPublic(
        post: PendingPostEntity
    ): Result<PostAddResponse> {

        return try {
            val request = PostRequest(
                courseCatalogId = post.courseCatalogId,
                title = post.title,
                content = post.content,
                allowComments = post.allowComments,
                requestId = post.requestId
            )

            val response = postDataSource.callInsertEndpoint(request)

            Result.success(response.data)

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendPrivate(
        post: PendingPostEntity
    ): Result<PostPrivateResponse> {

        return try {
            val receiverId = post.receiverPrivate
                ?: throw IllegalArgumentException(
                    "La publicación privada no tiene destinatario."
                )

            val request = PostPrivateRequest(
                courseCatalogId = post.courseCatalogId,
                title = post.title,
                content = post.content,
                receiverPrivate = receiverId,
                allowComments = post.allowComments,
                request_id = post.requestId
            )

            val response = announceDataSource.addPostPrivate(request)

            Result.success(response.data)

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}