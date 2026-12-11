package com.erns.alertauni

import android.app.Application
import android.util.Log
import com.erns.alertauni.services.FcmDeviceRegistration
import dagger.hilt.android.HiltAndroidApp
import com.erns.alertauni.services.NotificationContract
import androidx.work.Configuration
import androidx.hilt.work.HiltWorkerFactory
import com.erns.alertauni.data.worker.PendingPostRecovery
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

@HiltAndroidApp
class AlertUniApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var pendingPostRecovery: PendingPostRecovery

    @Inject lateinit var fcmDeviceRegistration: FcmDeviceRegistration

    private val applicationScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO
    )

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()

        NotificationContract.ensureChannel(this)
        fcmDeviceRegistration.start()

        // Recuperar operaciones pendientes de ejecuciones anteriores.
        applicationScope.launch {
            try {
                pendingPostRecovery.reschedulePendingPosts()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(
                    "AlertUniApp",
                    "Error recuperando publicaciones pendientes",
                    e
                )
            }
        }
    }
}


