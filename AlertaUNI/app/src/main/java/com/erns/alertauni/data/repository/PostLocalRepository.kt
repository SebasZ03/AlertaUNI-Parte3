package com.erns.alertauni.data.repository

import com.erns.alertauni.data.local.PostDraftEntity

interface PostLocalRepository {

    suspend fun saveDraft(draft: PostDraftEntity)

    suspend fun getDraft(ownerUserId: String): PostDraftEntity?

    suspend fun createPendingFromDraft(
        ownerUserId: String
    ): Result<String>
}