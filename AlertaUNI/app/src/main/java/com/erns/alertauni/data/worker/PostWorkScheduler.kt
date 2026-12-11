package com.erns.alertauni.data.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import java.util.concurrent.TimeUnit

@Singleton
class PostWorkScheduler @Inject constructor(
    @ApplicationContext context: Context
) {

    private val workManager by lazy { WorkManager.getInstance(context) }

    fun schedule(requestId: String, ownerUserId: String) {

        require(requestId.isNotBlank()) {
            "requestId no puede estar vacío"
        }

        require(ownerUserId.isNotBlank()) {
            "ownerUserId no puede estar vacío"
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<PendingPostWorker>()
            .setInputData(
                workDataOf(
                    KEY_REQUEST_ID to requestId,
                    KEY_OWNER_USER_ID to ownerUserId
                )
            )
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30,
                TimeUnit.SECONDS
            )
            .addTag(TAG_PENDING_POST)
            .build()

        workManager.enqueueUniqueWork(
            UNIQUE_WORK_PREFIX + requestId,
            ExistingWorkPolicy.KEEP,
            workRequest
        )
    }

    companion object {
        const val KEY_REQUEST_ID = "request_id"
        const val KEY_OWNER_USER_ID = "owner_user_id"

        const val TAG_PENDING_POST = "pending_post"
        const val UNIQUE_WORK_PREFIX = "pending_post_"
    }
}
