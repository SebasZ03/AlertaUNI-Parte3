package com.erns.alertauni.data.repository

import com.erns.alertauni.data.local.PendingPostEntity
import com.erns.alertauni.data.model.PostAddResponse
import com.erns.alertauni.data.model.PostPrivateResponse

interface PendingPostRemoteRepository {

    suspend fun sendPublic(
        post: PendingPostEntity
    ): Result<PostAddResponse>

    suspend fun sendPrivate(
        post: PendingPostEntity
    ): Result<PostPrivateResponse>
}