package com.erns.alertauni.navigation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.security.SharedSessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RootSessionViewModel @Inject constructor(private val session: SharedSessionRepository) : ViewModel() {
    val state = session.state
    fun signOut(onError: (String) -> Unit) {
        viewModelScope.launch {
            try { session.signOut() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { onError("No se pudo cerrar la sesión remota. Revisa tu conexión y reintenta.") }
        }
    }
}
