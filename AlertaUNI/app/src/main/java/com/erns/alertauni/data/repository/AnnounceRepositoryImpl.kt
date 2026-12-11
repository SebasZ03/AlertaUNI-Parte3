package com.erns.alertauni.data.repository

import com.erns.alertauni.data.model.PostPrivateRequest
import com.erns.alertauni.data.model.PostPrivateResponse
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.data.remote.AnnounceDataSource
import com.erns.alertauni.data.remote.PostDataSource
import com.erns.alertauni.data.model.PostAddResponse
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

class AnnounceRepositoryImpl @Inject constructor
    (
    private val announceDataSource: AnnounceDataSource,
    private val postDataSource: PostDataSource
) : AnnounceRepository {
    override suspend fun addPostPrivate(postPrivateRequest: PostPrivateRequest): Result<PostPrivateResponse> {
        return try {
            val success = announceDataSource.addPostPrivate(postPrivateRequest)
            Result.success(success.data)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addPostPublic(postRequest: PostRequest): Result<PostAddResponse> {
        return try {
            val response = postDataSource.callInsertEndpoint(postRequest)
            Result.success(response.data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}