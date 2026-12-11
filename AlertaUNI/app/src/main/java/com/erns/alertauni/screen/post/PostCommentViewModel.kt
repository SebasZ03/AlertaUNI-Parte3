package com.erns.alertauni.screen.post

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.model.CommentChangeRecord
import com.erns.alertauni.data.model.CommentDto
import com.erns.alertauni.data.model.CommentEntity
import com.erns.alertauni.data.model.CommentReceipt
import com.erns.alertauni.data.model.CommentRequest
import com.erns.alertauni.data.repository.CommentRepository
import com.erns.alertauni.domain.manager.DataStoreHelper
import com.erns.alertauni.security.SharedSessionRepository
import com.erns.alertauni.security.SharedSessionState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.CoroutineStart
import com.erns.alertauni.screen.wall.WallMerger
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

@HiltViewModel
class PostCommentViewModel @Inject constructor(
    private val repository: CommentRepository,
    private val sessionRepository: SharedSessionRepository,
    savedStateHandle: SavedStateHandle,
    private val dataStoreHelper: DataStoreHelper
) : ViewModel() {
    private val TAG = "CommentViewModel"

    companion object { const val MAX_LENGTH = 5000 }

    data class UiState(
        val isLoading: Boolean = false,
        val loadError: String? = null,
        val isSending: Boolean = false,
        val sendError: String? = null,
        /** Increments after each confirmed send so the screen can clear its input. */
        val sentCount: Int = 0
    )

    /** postId from the navigation route; the screen forwards it through [setPostId]. */
    val routePostId: String? = savedStateHandle["postId"]

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState
    private val _comments = MutableStateFlow<List<CommentEntity>>(emptyList())
    val comments: StateFlow<List<CommentEntity>> = _comments
    private val _username = MutableStateFlow("")
    val username: StateFlow<String> = _username

    private var currentPostId: Long? = null
    private var sessionJob: Job? = null
    private var sendJob: Job? = null
    private val mergeMutex = Mutex()
    /** Request kept across retries of the same text so the server stays idempotent. */
    private var pendingRequest: CommentRequest? = null

    init {
        viewModelScope.launch {
            _username.value = dataStoreHelper.getFirstname() + " " + dataStoreHelper.getSurname()
        }
    }

    /** Starts (or restarts) the conversation of [postId]; no-op if already active for it. */
    fun setPostId(postId: String) {
        val id = postId.toLongOrNull()
        if (id == null) {
            stopRealtime()
            currentPostId = null
            _comments.value = emptyList()
            _uiState.value = UiState(loadError = "Anuncio inválido")
            return
        }
        if (id == currentPostId && sessionJob?.isActive == true) return
        stopRealtime()
        currentPostId = id
        pendingRequest = null
        _comments.value = emptyList()
        _uiState.value = UiState(isLoading = true)
        sessionJob = viewModelScope.launch {
            sessionRepository.state
                .map { (it as? SharedSessionState.Authorized)?.user?.id }
                .distinctUntilChanged()
                .collectLatest { userId ->
                    sendJob?.cancel()
                    pendingRequest = null
                    _comments.value = emptyList()
                    if (userId == null) {
                        _uiState.update { it.copy(isLoading = false) }
                    } else {
                        _uiState.value = UiState(isLoading = true)
                        runConversation(id)
                    }
                }
        }
    }

    fun retry() {
        val id = currentPostId ?: return
        stopRealtime()
        currentPostId = null
        setPostId(id.toString())
    }

    /** Cancels the realtime job; its `finally` releases the channel. */
    fun stopRealtime() {
        Log.d("CommentsRealtime", "stopRealtime llamado")
        sendJob?.cancel()
        sessionJob?.cancel()
        Log.d("CommentsRealtime", "Job cancelado")
        sessionJob = null
        // Drop everything tied to the abandoned conversation so nothing stale stays visible.
        currentPostId = null
        pendingRequest = null
        _comments.value = emptyList()
        _uiState.value = UiState()
    }

    private suspend fun runConversation(postId: Long) = coroutineScope {
        var firstAttempt = true
        while (true) {
            currentCoroutineContext().ensureActive()
            val handle = repository.openRealtime(postId).getOrNull()
            if (handle == null) {
                if (firstAttempt) loadSnapshot(postId)
                firstAttempt = false
                delay(5_000)
                continue
            }
            try {
                coroutineScope {
                    // Un marcador sin datos pide una sincronización tras recuperar el canal.
                    val queue = Channel<CommentChangeRecord?>(Channel.UNLIMITED)
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        handle.events.collect { queue.send(it) }
                    }
                    launch(start = CoroutineStart.UNDISPATCHED) {
                        handle.rejoined.collect { queue.send(null) }
                    }
                    loadSnapshot(postId)
                    for (event in queue) {
                        if (event == null) loadSnapshot(postId) else handleEvent(event)
                    }
                }
            } finally {
                handle.close()
            }
        }
    }

    private suspend fun loadSnapshot(postId: Long) {
        Log.d(TAG, "GET_COMMENTS post=$postId")
        repository.getComments(CommentDto(post_id = postId)).onSuccess { list ->
            currentCoroutineContext().ensureActive()
            mergeMutex.withLock { _comments.update { merge(it, list) } }
            _uiState.update { it.copy(isLoading = false, loadError = null) }
        }.onFailure {
            _uiState.update { s -> s.copy(isLoading = false, loadError = "No se pudieron cargar los comentarios") }
        }
    }

    private suspend fun handleEvent(event: CommentChangeRecord) {
        currentCoroutineContext().ensureActive() // never merge after cancellation
        if (event.post_id != currentPostId) return
        mergeComment(event.comment_id)
    }

    /** Resolves one comment via GET_COMMENT_DETAIL only if it is not already present. */
    private suspend fun mergeComment(commentId: Long, fallback: CommentReceipt? = null) {
        mergeMutex.withLock {
            if (_comments.value.any { it.id == commentId }) return
            Log.d(TAG, "GET_COMMENT_DETAIL id=$commentId")
            repository.getCommentDetail(commentId).onSuccess { entity ->
                if (entity.postId == currentPostId) _comments.update { merge(it, listOf(entity)) }
            }.onFailure {
                Log.d(TAG, "Detail failed for $commentId: ${it.message}")
                if (fallback != null && fallback.post_id == currentPostId) {
                    val me = (sessionRepository.state.value as? SharedSessionState.Authorized)?.user
                    val entity = CommentEntity(
                        id = fallback.comment_id, postId = fallback.post_id,
                        authorName = me?.name.orEmpty(), content = pendingRequest?.content.orEmpty(),
                        email = me?.email.orEmpty(), isMine = true,
                        publishedDate = fallback.created_at, createdAt = fallback.created_at
                    )
                    _comments.update { merge(it, listOf(entity)) }
                }
            }
        }
    }

    private fun merge(current: List<CommentEntity>, incoming: List<CommentEntity>): List<CommentEntity> =
        (current + incoming)
            .distinctBy { it.id }
            .sortedWith(compareBy<CommentEntity>({ WallMerger.parseInstant(it.createdAt) ?: WallMerger.parseInstant(it.publishedDate) }, { it.id }))

    fun sendComment(comment: String, isPrivate: Boolean = false) {
        val text = comment.trim()
        val postId = currentPostId ?: return
        if (_uiState.value.isSending) return
        if (text.isEmpty()) return
        if (text.length > MAX_LENGTH) {
            _uiState.update { it.copy(sendError = "Máximo $MAX_LENGTH caracteres") }
            return
        }
        val request = pendingRequest?.takeIf { it.content == text && it.post_id == postId.toString() }
            ?: CommentRequest(post_id = postId.toString(), content = text, is_private = isPrivate)
        pendingRequest = request
        _uiState.update { it.copy(isSending = true, sendError = null) }

        sendJob = viewModelScope.launch {
            repository.sendComment(request).onSuccess { receipt ->
                if (receipt.post_id == currentPostId) {
                    // Realtime may have delivered it already; merge is idempotent by ID.
                    mergeComment(receipt.comment_id, receipt)
                }
                pendingRequest = null
                _uiState.update { it.copy(isSending = false, sentCount = it.sentCount + 1) }
            }.onFailure {
                Log.d(TAG, it.message.toString())
                _uiState.update { s -> s.copy(isSending = false, sendError = "No se pudo enviar. Intenta de nuevo.") }
            }
        }
    }

    override fun onCleared() {
        stopRealtime()
        super.onCleared()
    }
}
