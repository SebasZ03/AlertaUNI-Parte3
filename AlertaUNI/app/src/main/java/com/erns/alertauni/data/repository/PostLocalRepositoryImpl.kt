package com.erns.alertauni.data.repository

import androidx.room.withTransaction
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import com.erns.alertauni.data.local.AppDatabase
import com.erns.alertauni.data.local.PendingPostDao
import com.erns.alertauni.data.local.PendingPostEntity
import com.erns.alertauni.data.local.PostDraftDao
import com.erns.alertauni.data.local.PostDraftEntity
import com.erns.alertauni.security.SharedSessionRepository


@Singleton
class PostLocalRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val postDraftDao: PostDraftDao,
    private val pendingPostDao: PendingPostDao,
    private val sessionRepository: SharedSessionRepository
) : PostLocalRepository {

    override suspend fun saveDraft(draft: PostDraftEntity) {
        sessionRepository.requireOwner(draft.ownerUserId)
        postDraftDao.saveDraft(draft)
    }

    override suspend fun getDraft(
        ownerUserId: String
    ): PostDraftEntity? {
        sessionRepository.requireOwner(ownerUserId)
        return postDraftDao.getDraft(ownerUserId)
    }

    override suspend fun createPendingFromDraft(
        ownerUserId: String
    ): Result<String> {

        return try {
            // Verificamos que la sesión corresponda al dueño del borrador.
            sessionRepository.requireOwner(ownerUserId)

            // Este UUID se genera una sola vez para esta operación.
            val requestId = UUID.randomUUID().toString()

            database.withTransaction {

                val draft = postDraftDao.getDraft(ownerUserId)
                    ?: throw IllegalStateException(
                        "No existe un borrador para enviar."
                    )

                val pending = PendingPostEntity(
                    requestId = requestId,
                    ownerUserId = draft.ownerUserId,
                    courseCatalogId = draft.courseCatalogId,
                    title = draft.title,
                    content = draft.content,
                    isPrivate = draft.isPrivate,
                    receiverPrivate = draft.receiverPrivate,
                    allowComments = draft.allowComments,
                    status = "PENDING",
                    attempts = 0,
                    lastError = null,
                    localCreatedAt = System.currentTimeMillis(),
                    postId = null,
                    serverCreatedAt = null
                )

                // 1. Insertamos la operación pendiente.
                pendingPostDao.insertPending(pending)

                // 2. Eliminamos el borrador.
                postDraftDao.deleteDraft(ownerUserId)
            }

            Result.success(requestId)

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}