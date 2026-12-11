package com.erns.alertauni.services

import android.util.Log
import com.erns.alertauni.data.remote.api.ApiConstants
import com.erns.alertauni.domain.manager.DataStoreHelper
import com.erns.alertauni.security.SharedSessionRepository
import com.erns.alertauni.security.SharedSessionState
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import dagger.Lazy
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FcmDeviceRegistration @Inject constructor(
    private val session: SharedSessionRepository,
    private val dataStore: DataStoreHelper,
    private val supabaseClient: Lazy<SupabaseClient>
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val registrationMutex = Mutex()
    @Volatile
    private var started = false

    fun start() {
        if (started) return
        started = true
        scope.launch {
            session.state.collectLatest { state ->
                val user = (state as? SharedSessionState.Authorized)?.user ?: return@collectLatest
                registerWithRetry(user.id)
            }
        }
    }

    fun onTokenRefreshed(token: String) {
        scope.launch {
            if (token.isBlank()) return@launch
            val user = (session.state.value as? SharedSessionState.Authorized)?.user ?: return@launch
            registerWithRetry(user.id)
        }
    }

    private suspend fun registerWithRetry(userId: String) {
        var backoffMillis = INITIAL_RETRY_DELAY_MS
        while (currentUserId() == userId) {
            try {
                registrationMutex.withLock {
                    if (currentUserId() != userId) return
                    // Firebase mantiene su propia cache y puede rotar el token entre reintentos.
                    val token = Tasks.await(FirebaseMessaging.getInstance().token)
                    check(token.isNotBlank())
                    if (currentUserId() != userId) return
                    supabaseClient.get().functions.invoke(ApiConstants.REGISTER_DEVICE, buildJsonObject {
                        put("installation_id", dataStore.installationId())
                        put("fcm_token", token)
                    })
                }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logRegistrationFailure(e)
            }
            delay(backoffMillis)
            backoffMillis = (backoffMillis * 2).coerceAtMost(MAX_RETRY_DELAY_MS)
        }
    }

    private fun currentUserId(): String? =
        (session.state.value as? SharedSessionState.Authorized)?.user?.id

    private fun logRegistrationFailure(error: Exception) {
        Log.e(TAG, "FCM device registration failed (${error.javaClass.simpleName})")
    }

    private companion object {
        const val TAG = "FcmDeviceRegistration"
        const val INITIAL_RETRY_DELAY_MS = 1_000L
        const val MAX_RETRY_DELAY_MS = 60_000L
    }
}
