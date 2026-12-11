package com.erns.alertauni.screen.post

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.local.PostDraftEntity
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.repository.PostLocalRepository
import com.erns.alertauni.data.repository.PostRepository
import com.erns.alertauni.data.worker.PostWorkScheduler
import com.erns.alertauni.security.SharedSessionRepository
import com.erns.alertauni.security.SharedSessionState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(kotlinx.coroutines.FlowPreview::class)
@HiltViewModel
class PostViewModel @Inject constructor(
    private val repository: PostRepository,
    private val postLocalRepository: PostLocalRepository,
    private val sessionRepository: SharedSessionRepository,
    private val postWorkScheduler: PostWorkScheduler
) : ViewModel() {
    private val TAG = "PostViewModel"
    private val draftMutex = Mutex()

    sealed class PostState {
        object Loading : PostState()
        object Idle : PostState()
        object Saved : PostState()
        object Queued : PostState()
        data class UnSaved(val message: String) : PostState()
    }

    private val _postState = MutableStateFlow<PostState>(PostState.Idle)
    val postState: StateFlow<PostState> = _postState.asStateFlow()
    private val _catalogCourses = MutableStateFlow<List<CatalogCourseEntity>>(emptyList())
    val catalogCourses: StateFlow<List<CatalogCourseEntity>> = _catalogCourses

    // Borrador recuperado desde Room.
    private val _draft = MutableStateFlow<PostDraftEntity?>(null)
    val draft: StateFlow<PostDraftEntity?> = _draft.asStateFlow()
    private val draftChanges = MutableStateFlow<PostDraftEntity?>(null)
    private var currentOwnerId: String? = null

    private var catalogJob: kotlinx.coroutines.Job? = null
    private val _catalogStatus = MutableStateFlow(CatalogStatus.LOADING)
    val catalogStatus = _catalogStatus.asStateFlow()
    enum class CatalogStatus { LOADING, READY, ERROR }

    init {
        // Detectar la cuenta autorizada y recuperar su borrador.
        viewModelScope.launch {
            sessionRepository.state.collectLatest { state ->
                when (state) {
                    is SharedSessionState.Authorized -> {
                        val ownerId = state.user.id

                        if (currentOwnerId != ownerId) {
                            currentOwnerId = ownerId
                            draftChanges.value = null
                            _draft.value = null

                            _catalogCourses.value = emptyList()
                            if (state.user.role == "PROFESSOR") {
                                loadDraft(ownerId)
                                getCourseCatalog(ownerId)
                            }
                        }
                    }

                    else -> {
                        currentOwnerId = null
                        _catalogCourses.value = emptyList()
                        draftChanges.value = null
                        _draft.value = null
                    }
                }
            }
        }

        // Guardado automático con retraso de 500 ms.
        viewModelScope.launch {
            draftChanges
                .debounce(500L)
                .collectLatest { changedDraft ->
                    if (changedDraft != null) {
                        draftMutex.withLock {
                            if (
                                currentOwnerId == changedDraft.ownerUserId &&
                                draftChanges.value == changedDraft
                            ) {
                                try {
                                    postLocalRepository.saveDraft(changedDraft)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Log.e(TAG, "Error al guardar el borrador", e)
                                }
                            }
                        }
                    }
                }
        }
    }

    fun createPendingPost() {
        if (_postState.value == PostState.Loading) return
        viewModelScope.launch {
            val ownerId = currentOwnerId

            if (ownerId == null) {
                _postState.value = PostState.UnSaved(
                    "No hay una sesión de usuario válida."
                )
                return@launch
            }

            val currentDraft = _draft.value

            if (currentDraft == null) {
                _postState.value = PostState.UnSaved(
                    "No existe un borrador para publicar."
                )
                return@launch
            }

            if (
                currentDraft.courseCatalogId.isBlank() ||
                currentDraft.title.isBlank() ||
                currentDraft.content.isBlank()
            ) {
                _postState.value = PostState.UnSaved(
                    "Completa todos los campos."
                )
                return@launch
            }

            if (currentDraft.title.length > 200) {
                _postState.value = PostState.UnSaved(
                    "El título no puede superar los 200 caracteres."
                )
                return@launch
            }

            if (currentDraft.content.length > 20000) {
                _postState.value = PostState.UnSaved(
                    "El contenido no puede superar los 20000 caracteres."
                )
                return@launch
            }

            if (
                currentDraft.isPrivate &&
                currentDraft.receiverPrivate.isNullOrBlank()
            ) {
                _postState.value = PostState.UnSaved(
                    "Selecciona el estudiante destinatario."
                )
                return@launch
            }

            _postState.value = PostState.Loading

            try {
                draftMutex.withLock {
                    if (currentOwnerId != ownerId) {
                        throw IllegalStateException(
                            "La sesión del usuario cambió."
                        )
                    }

                    // Cancelamos el guardado automático pendiente.
                    draftChanges.value = null

                    // Persistimos la última versión del formulario.
                    postLocalRepository.saveDraft(currentDraft)

                    // Primero creamos la operación pendiente en Room.
                    val result =
                        postLocalRepository.createPendingFromDraft(ownerId)

                    result
                        .onSuccess { requestId ->

                            Log.d(
                                TAG,
                                "Publicación guardada en cola: $requestId"
                            )

                            // La transacción de Room ya terminó.
                            // Ahora programamos el envío.
                            try {
                                postWorkScheduler.schedule(
                                    requestId = requestId,
                                    ownerUserId = ownerId
                                )

                                Log.d(
                                    TAG,
                                    "Worker programado para: $requestId"
                                )

                            } catch (e: Exception) {
                                // El pendiente sigue guardado en Room.
                                // No debemos informar que se perdió.
                                Log.e(
                                    TAG,
                                    "No se pudo programar el Worker",
                                    e
                                )
                            }

                            _draft.value = null
                            _postState.value = PostState.Queued
                        }
                        .onFailure { exception ->
                            Log.e(
                                TAG,
                                "Error al crear publicación pendiente",
                                exception
                            )

                            _postState.value = PostState.UnSaved(
                                exception.message
                                    ?: "No se pudo guardar la publicación."
                            )
                        }
                }

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                Log.e(TAG, "Error al preparar publicación", e)

                _postState.value = PostState.UnSaved(
                    e.message
                        ?: "No se pudo preparar la publicación."
                )
            }
        }
    }

    fun onDraftChanged(
        courseCatalogId: String,
        title: String,
        content: String,
        isPrivate: Boolean,
        receiverPrivate: String?,
        allowComments: Boolean
    ) {
        val ownerId = currentOwnerId ?: return

        val updatedDraft = PostDraftEntity(
            ownerUserId = ownerId,
            courseCatalogId = courseCatalogId,
            title = title,
            content = content,
            isPrivate = isPrivate,
            receiverPrivate = receiverPrivate,
            allowComments = allowComments
        )

        _draft.value = updatedDraft
        draftChanges.value = updatedDraft
    }

    private fun loadDraft(ownerId: String) {
        viewModelScope.launch {
            try {
                val savedDraft = postLocalRepository.getDraft(ownerId)

                // Evita aplicar un resultado de una cuenta anterior.
                if (currentOwnerId == ownerId && _draft.value == null) {
                    _draft.value = savedDraft
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error al recuperar el borrador", e)
            }
        }
    }

    fun consumeResult() { _postState.value = PostState.Idle }

    fun flushDraft() {
        val draft = _draft.value ?: return
        viewModelScope.launch {
            draftMutex.withLock {
                if (draftChanges.value == draft && currentOwnerId == draft.ownerUserId) {
                    try {
                        postLocalRepository.saveDraft(draft)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _postState.value = PostState.UnSaved("No se pudo guardar el borrador")
                    }
                }
            }
        }
    }

    fun retryCatalog() {
        currentOwnerId?.let { getCourseCatalog(it) }
    }

    private fun getCourseCatalog(ownerId: String) {
        catalogJob?.cancel()
        _catalogStatus.value = CatalogStatus.LOADING
        catalogJob = viewModelScope.launch {
            val result = repository.getCourseCatalog()
            if (currentOwnerId != ownerId) return@launch
            result.onSuccess {
                _catalogCourses.value = it
                _catalogStatus.value = CatalogStatus.READY
            }.onFailure {
                if (it is CancellationException) throw it
                _catalogStatus.value = CatalogStatus.ERROR
            }
        }
    }
}
