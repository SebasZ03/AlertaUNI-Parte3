package com.erns.alertauni.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.erns.alertauni.data.local.PendingPostDao
import com.erns.alertauni.data.repository.PendingPostRemoteRepository
import com.erns.alertauni.security.SharedSessionRepository
import com.erns.alertauni.data.model.BackendException
import com.erns.alertauni.data.local.PendingPostEntity
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

@HiltWorker
class PendingPostWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val pendingPostDao: PendingPostDao,
    private val remoteRepository: PendingPostRemoteRepository,
    private val sessionRepository: SharedSessionRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {

        val requestId = inputData.getString(
            PostWorkScheduler.KEY_REQUEST_ID
        ) ?: return Result.failure()

        val ownerUserId = inputData.getString(
            PostWorkScheduler.KEY_OWNER_USER_ID
        ) ?: return Result.failure()

        val pending = pendingPostDao.getByRequestId(requestId)
            ?: return Result.success()

        // Comprobar que el trabajo pertenece al autor correcto.
        if (pending.ownerUserId != ownerUserId) {
            return failPending(
                pending,
                "El propietario del trabajo no coincide con el pendiente."
            )
        }

        // No volver a procesar operaciones terminadas.
        if (pending.status == "SENT" || pending.status == "FAILED") {
            return Result.success()
        }

        // Comprobar la sesión antes de realizar cualquier envío.
        try {
            // Si la sesión ya está autorizada, evitar otra consulta de perfil al reconectar.
            if (sessionRepository.state.value !is com.erns.alertauni.security.SharedSessionState.Authorized) {
                sessionRepository.retry()
            }
            sessionRepository.requireOwner(ownerUserId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return retryPending(
                pending,
                "Esperando la sesión del autor original: ${e.message}"
            )
        }

        // Marcar el intento actual.
        val currentAttempts = pending.attempts + 1

        pendingPostDao.updateStatus(
            requestId,
            "PROCESSING",
            currentAttempts,
            null
        )

        return try {

            if (pending.isPrivate) {

                val sendResult = remoteRepository.sendPrivate(pending)

                val response = sendResult.getOrElse { error ->
                    return handleSendError(pending, error)
                }

                // Validar la confirmación del servidor.
                if (
                    response.post_id <= 0 ||
                    response.created_at.isBlank() ||
                    response.request_id != requestId
                ) {
                    return failPending(
                        pending,
                        "La respuesta del servidor no coincide con la publicación enviada."
                    )
                }

                pendingPostDao.markAsSent(
                    requestId,
                    response.post_id,
                    response.created_at
                )

            } else {

                val sendResult = remoteRepository.sendPublic(pending)

                val response = sendResult.getOrElse { error ->
                    return handleSendError(pending, error)
                }

                if (
                    response.post_id <= 0 ||
                    response.created_at.isBlank() ||
                    response.request_id != requestId
                ) {
                    return failPending(
                        pending,
                        "La respuesta del servidor no coincide con la publicación enviada."
                    )
                }

                pendingPostDao.markAsSent(
                    requestId,
                    response.post_id,
                    response.created_at
                )
            }

            Result.success()

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            retryPending(
                pending,
                e.message ?: "Error inesperado al procesar la publicación."
            )
        }
    }

    private suspend fun handleSendError(
        pending: PendingPostEntity,
        error: Throwable
    ): Result {

        if (error is CancellationException) {
            throw error
        }

        return when (error) {

            is BackendException -> {

                when (error.httpStatusCode) {

                    400, 403, 404, 409 -> {
                        failPending(
                            pending,
                            "${error.errorData.code}: ${error.message}"
                        )
                    }

                    401 -> {
                        // Intentar recuperar la sesión original.
                        try {
                            sessionRepository.retry()
                            sessionRepository.requireOwner(pending.ownerUserId)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // Se conserva el pendiente.
                        }

                        retryPending(
                            pending,
                            "La sesión necesita recuperarse. Se volverá a intentar."
                        )
                    }

                    408, 425, 429 -> {
                        retryPending(pending, error.message ?: "Error temporal.")
                    }

                    in 500..599 -> {
                        retryPending(pending, error.message ?: "Error del servidor.")
                    }

                    else -> {
                        if (error.httpStatusCode in 400..499) {
                            failPending(
                                pending,
                                "${error.errorData.code}: ${error.message}"
                            )
                        } else {
                            retryPending(
                                pending,
                                error.message ?: "Error temporal del servidor."
                            )
                        }
                    }
                }
            }

            // Errores de red, timeout y otros errores transitorios.
            else -> {
                retryPending(
                    pending,
                    error.message ?: "Error de conexión."
                )
            }
        }
    }

    private suspend fun retryPending(
        pending: PendingPostEntity,
        message: String
    ): Result {

        pendingPostDao.updateStatus(
            pending.requestId,
            "RETRY",
            pending.attempts + 1,
            message
        )

        return Result.retry()
    }

    private suspend fun failPending(
        pending: PendingPostEntity,
        message: String
    ): Result {

        pendingPostDao.updateStatus(
            pending.requestId,
            "FAILED",
            pending.attempts + 1,
            message
        )

        return Result.failure()
    }
}