package com.erns.alertauni.security

import com.erns.alertauni.BuildConfig
import com.erns.alertauni.domain.manager.DataStoreHelper
import dagger.Lazy
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.gotrue.SessionStatus
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.gotrue.providers.Google
import io.github.jan.supabase.gotrue.providers.builtin.Email
import io.github.jan.supabase.gotrue.providers.builtin.IDToken
import io.ktor.client.call.body
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

data class SessionUser(val id: String, val email: String, val role: String, val name: String)
sealed interface SharedSessionState {
    data object Checking : SharedSessionState
    data object SignedOut : SharedSessionState
    data class Authorized(val user: SessionUser) : SharedSessionState
    data class Unavailable(val message: String) : SharedSessionState
}
@Serializable
private data class SessionProfile(
    val user_id: String, val user_email: String, val user_type: String,
    val firstname: String, val surname: String
)
@Serializable private data class SessionResponse(val data: SessionProfile)

/** Shared identity for all modules. The SDK owns tokens, persistence and refresh. */
@Singleton
class SharedSessionRepository @Inject constructor(
    private val client: Lazy<SupabaseClient>,
    private val cache: DataStoreHelper
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow<SharedSessionState>(SharedSessionState.Checking)
    val state = mutableState.asStateFlow()
    val configured = BuildConfig.SUPABASE_URL.startsWith("https://") && BuildConfig.SUPABASE_PUBLIC_KEY.isNotBlank()

    init {
        if (!configured) mutableState.value = SharedSessionState.SignedOut
        else scope.launch {
            client.get().auth.sessionStatus.collectLatest { status ->
                when (status) {
                    is SessionStatus.Authenticated -> loadProfile(status.session.user?.id)
                    is SessionStatus.NotAuthenticated -> {
                        cache.clearAccount()
                        mutableState.value = SharedSessionState.SignedOut
                    }
                    SessionStatus.NetworkError -> mutableState.value = SharedSessionState.Unavailable(
                        "No se pudo renovar la sesión. Revisa tu conexión y reintenta."
                    )
                    SessionStatus.LoadingFromStorage -> mutableState.value = SharedSessionState.Checking
                }
            }
        }
    }

    private suspend fun loadProfile(expectedId: String?) {
        val previous = (mutableState.value as? SharedSessionState.Authorized)?.user?.id
        if (previous != expectedId) {
            mutableState.value = SharedSessionState.Checking
            cache.clearAccount()
        }
        try {
            val response = client.get().functions.invoke("service-check-profile")
            val p = response.body<SessionResponse>().data
            check(p.user_id == expectedId && p.user_id == client.get().auth.currentUserOrNull()?.id)
            check(p.user_type in setOf("PROFESSOR", "STUDENT"))
            cache.saveActiveUser(p.user_id, p.user_email, p.firstname, p.surname, p.user_type)
            mutableState.value = SharedSessionState.Authorized(
                SessionUser(p.user_id, p.user_email, p.user_type, "${p.firstname} ${p.surname}".trim())
            )
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            cache.clearAccount()
            mutableState.value = SharedSessionState.Unavailable(
                "No se pudo verificar el perfil. Comprueba la conexión y que el administrador haya habilitado la cuenta."
            )
        }
    }

    suspend fun signIn(email: String, password: String) {
        check(configured) { "Falta configurar la conexión con Supabase." }
        client.get().auth.signInWith(Email) { this.email = email.trim(); this.password = password }
    }
    suspend fun signInWithGoogle(idToken: String) {
        check(configured) { "Falta configurar la conexión con Supabase." }
        client.get().auth.signInWith(IDToken) { this.idToken = idToken; provider = Google }
    }
    suspend fun retry() {
        if (configured) {
            client.get().auth.awaitInitialization()
            val id = client.get().auth.currentUserOrNull()?.id
            if (id != null) loadProfile(id) else mutableState.value = SharedSessionState.SignedOut
        }
    }
    suspend fun signOut() {
        if (configured) {
            // Member 4 uses the same installationId() for registration.
            // Do not report remote logout complete if deregistration fails.
            if (client.get().auth.currentUserOrNull() != null) {
                client.get().functions.invoke("service-device-unregister", buildJsonObject {
                    put("installation_id", cache.installationId())
                })
            }
            client.get().auth.signOut()
        }
        cache.clearAccount()
        mutableState.value = SharedSessionState.SignedOut
    }
    /** Workers must never publish an old account's pending item as another user. */
    fun requireOwner(ownerId: String): SessionUser {
        val user = (state.value as? SharedSessionState.Authorized)?.user
        check(user != null && user.id == ownerId && client.get().auth.currentUserOrNull()?.id == ownerId) {
            "El pendiente requiere la sesión de su autor original."
        }
        return user
    }
}
