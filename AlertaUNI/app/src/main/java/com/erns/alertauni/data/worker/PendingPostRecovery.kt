package com.erns.alertauni.data.worker

import android.util.Log
import com.erns.alertauni.data.local.PendingPostDao
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

@Singleton
class PendingPostRecovery @Inject constructor(
    private val pendingPostDao: PendingPostDao,
    private val postWorkScheduler: PostWorkScheduler
) {

    suspend fun reschedulePendingPosts() {
        val pendingPosts = pendingPostDao.getPendingToProcess()

        Log.d(
            TAG,
            "Pendientes encontrados para recuperar: ${pendingPosts.size}"
        )

        pendingPosts.forEach { pending ->

            try {
                postWorkScheduler.schedule(
                    requestId = pending.requestId,
                    ownerUserId = pending.ownerUserId
                )

                Log.d(
                    TAG,
                    "Worker recuperado: ${pending.requestId}, estado: ${pending.status}"
                )

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                Log.e(
                    TAG,
                    "No se pudo recuperar el pendiente: ${pending.requestId}",
                    e
                )
            }
        }
    }

    companion object {
        private const val TAG = "PendingPostRecovery"
    }
}
