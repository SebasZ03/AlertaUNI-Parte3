package com.erns.alertauni.screen.detail

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.remote.PostNotAvailableException
import com.erns.alertauni.data.repository.PostRepository
import com.erns.alertauni.data.session.ActiveUserSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Detalle de un anuncio abierto por identificador, desde el muro o desde una notificación
 * (integrante 4). Consulta solo `service-post-detail` de ese ID: nunca descarga el muro
 * para buscarlo. Un privado ajeno o inexistente llega como 404 → [DetailState.NotAvailable].
 */
@HiltViewModel
class PostDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PostRepository,
    private val activeUser: ActiveUserSource
) : ViewModel() {

    sealed interface DetailState {
        data object Loading : DetailState
        data class Found(val post: PostEntity, val isMine: Boolean, val isForMe: Boolean) : DetailState
        data object NotAvailable : DetailState
        data object InvalidId : DetailState
        data class Error(val message: String) : DetailState
    }

    val postId: Long? = savedStateHandle.get<String>(ARG_POST_ID)?.toLongOrNull()?.takeIf { it > 0 }

    private val _state = MutableStateFlow<DetailState>(DetailState.Loading)
    val state: StateFlow<DetailState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        val id = postId ?: run { _state.value = DetailState.InvalidId; return }
        _state.value = DetailState.Loading
        viewModelScope.launch {
            // La ruta solo existe con sesión autorizada; esperar al usuario verificado.
            val user = activeUser.user.first { it != null }!!
            Log.i("WallRequests", "GET_POST_DETAIL post_id=$id (apertura de detalle)")
            repository.getPostDetail(id)
                .onSuccess { post ->
                    _state.value = DetailState.Found(
                        post = post,
                        isMine = post.authorId == user.id,
                        isForMe = post.receiverPrivate == user.id
                    )
                }.onFailure { e ->
                    _state.value = if (e is PostNotAvailableException) DetailState.NotAvailable
                    else DetailState.Error("No se pudo cargar el anuncio. Revisa tu conexión.")
                }
        }
    }

    fun manage(action: String) {
        val current = _state.value as? DetailState.Found ?: return
        if (!current.isMine) return
        _state.value = DetailState.Loading
        viewModelScope.launch {
            try {
                repository.managePost(current.post.id, action)
                load()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = DetailState.Error("No se pudo confirmar el cambio. Vuelve a consultar el anuncio.")
            }
        }
    }

    companion object {
        const val ARG_POST_ID = "postId"
    }
}
