package com.erns.alertauni.screen.login

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.BuildConfig
import com.erns.alertauni.security.SharedSessionRepository
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(private val session: SharedSessionRepository) : ViewModel() {
    val sessionState = session.state
    val configured = session.configured
    val googleConfigured = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()
    private val busy = MutableStateFlow(false)
    val loading = busy.asStateFlow()
    private val message = MutableStateFlow<String?>(null)
    val error = message.asStateFlow()
    private fun perform(action: suspend () -> Unit) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            message.value = null
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { message.value = "No se pudo ingresar. Revisa tus credenciales, conexión y habilitación de la cuenta." }
            finally { busy.value = false }
        }
    }
    fun signIn(email: String, password: String) = perform { session.signIn(email, password) }
    fun retry() = perform { session.retry() }
    fun signOut() = perform { session.signOut() }
    fun startSessionWithGoogle(context: Context) = perform {
        val option = GetGoogleIdOption.Builder().setFilterByAuthorizedAccounts(false)
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID).setAutoSelectEnabled(false).build()
        val result = CredentialManager.create(context).getCredential(context,
            GetCredentialRequest.Builder().addCredentialOption(option).build())
        session.signInWithGoogle(GoogleIdTokenCredential.createFrom(result.credential.data).idToken)
    }
}
