package com.erns.alertauni.screen.wall

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.local.LocalPendingPost
import com.erns.alertauni.data.local.PendingPostSource
import com.erns.alertauni.data.model.CourseCatalogRequest
import com.erns.alertauni.data.model.PostChangeRecord
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.remote.PostNotAvailableException
import com.erns.alertauni.data.remote.PostRealtimeEvent
import com.erns.alertauni.data.remote.PostRealtimeSource
import com.erns.alertauni.data.repository.PostRepository
import com.erns.alertauni.data.repository.StudentRepository
import com.erns.alertauni.data.session.ActiveUserSource
import com.erns.alertauni.security.SessionUser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface WallStatus {
    data object Loading : WallStatus
    data object Ready : WallStatus
    data class Error(val message: String) : WallStatus
}

/** Estado del canal de actualización automática, visible para el usuario. */
enum class LiveStatus { CONNECTING, LIVE, OFFLINE }

@Immutable
data class WallUiState(
    val userId: String? = null,
    val userName: String = "",
    val isProfessor: Boolean = false,
    val status: WallStatus = WallStatus.Loading,
    val items: List<WallItem> = emptyList(),
    val live: LiveStatus = LiveStatus.CONNECTING,
    /** UUID de estudiante → nombre visible, solo para privados del docente. */
    val recipientNames: Map<String, String> = emptyMap()
) {
    /** Lista vacía válida: distinta de un error de red. */
    val isEmpty: Boolean get() = status == WallStatus.Ready && items.isEmpty()
}

/** Lo que pinta la pantalla: estado del muro + filtros locales ya aplicados. */
@Immutable
data class WallScreenState(
    val wall: WallUiState = WallUiState(),
    val filters: WallFilters = WallFilters(),
    val visibleItems: List<WallItem> = emptyList(),
    val courseOptions: List<CourseOption> = emptyList(),
    val archived: Boolean = false
) {
    /** Hay anuncios, pero ninguno coincide con la búsqueda o los filtros. */
    val noResults: Boolean get() = filters.isActive && visibleItems.isEmpty() && wall.items.isNotEmpty()
}

/**
 * Fuente única del muro de ambos perfiles.
 *
 * Ciclo por cuenta (se reinicia con `collectLatest` al cambiar de usuario, cancelando
 * canal, consultas y estado del anterior):
 * 1. Se abre el canal Realtime de `public.post` y, mientras se descarga el snapshot,
 *    los eventos se guardan en un búfer.
 * 2. Al confirmarse la unión del canal se pide `GET_POSTS` una vez.
 * 3. Se aplica el búfer y luego cada evento en vivo, fusionando por `post_id`:
 *    INSERT → `GET_POST_DETAIL` solo de ese ID; UPDATE → contador sin recargar.
 * 4. Si el canal se interrumpe, al volver a unirse se resincroniza con un snapshot
 *    (los eventos del intervalo no son recuperables de otro modo).
 *
 * El ViewModel vive mientras la entrada del muro esté en la pila de navegación: navegar
 * al detalle o a otra pestaña reutiliza la misma suscripción; `onCleared` la libera.
 */
@HiltViewModel
class WallViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val activeUser: ActiveUserSource,
    private val postRepository: PostRepository,
    private val studentRepository: StudentRepository,
    private val realtime: PostRealtimeSource,
    private val pendingSource: PendingPostSource
) : ViewModel() {

    private val _uiState = MutableStateFlow(WallUiState())
    val uiState: StateFlow<WallUiState> = _uiState.asStateFlow()

    /** Filtros guardados en SavedStateHandle: sobreviven a rotación y muerte de proceso. */
    private val _filters = MutableStateFlow(restoreFilters())
    val filters: StateFlow<WallFilters> = _filters.asStateFlow()

    private val archiveMode = MutableStateFlow(false)
    private val archiveFilters = MutableStateFlow(WallFilters())

    private val courseLabels = MutableStateFlow<Map<String, String>>(emptyMap())
    fun setCourseLabels(labels: Map<String, String>) { courseLabels.value = labels }

    fun toggleArchive() { archiveMode.value = !archiveMode.value }

    /** Filtrado en el ViewModel (no en la composición): se recalcula solo si cambian datos o filtros. */
    val screen: StateFlow<WallScreenState> = combine(_uiState, _filters, archiveFilters, archiveMode, courseLabels) { source, active, saved, mode, labels ->
        val archived = source.isProfessor && mode
        val filters = if (archived) saved else active
        val wall = if (!source.isProfessor) source else source.copy(items = source.items.filter {
            ((it as? WallItem.Confirmed)?.post?.archived == true) == archived
        }.map { item ->
            if (item !is WallItem.Pending) item else {
                val label = labels[item.pending.courseCatalogId] ?: item.pending.courseCode
                item.copy(pending = item.pending.copy(courseCode = label))
            }
        })
        WallScreenState(
            wall = wall,
            archived = archived,
            filters = filters,
            visibleItems = WallFilter.apply(wall.items, filters, wall.recipientNames),
            courseOptions = WallFilter.courseOptions(wall.items)
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, WallScreenState())

    private var session: WallSession? = null

    init {
        viewModelScope.launch {
            activeUser.user.distinctUntilChangedBy { it?.id }.collectLatest { user ->
                session = null
                archiveMode.value = false
                archiveFilters.value = WallFilters()
                if (_uiState.value.userId != null && _uiState.value.userId != user?.id) updateFilters { WallFilters() }
                // Nunca mostrar anuncios de la cuenta anterior.
                _uiState.value = WallUiState(
                    userId = user?.id,
                    userName = user?.name.orEmpty(),
                    isProfessor = user?.role == ROLE_PROFESSOR
                )
                if (user != null) coroutineScope {
                    val current = WallSession(user, this)
                    session = current
                    current.run()
                }
            }
        }
    }

    /** Reintento manual tras un error de carga: solo vuelve a pedir el snapshot. */
    fun retry() {
        session?.startSync(reason = "reintento")
    }

    fun onQueryChange(query: String) = updateFilters { it.copy(query = query.take(MAX_QUERY)) }
    fun onVisibilityChange(visibility: VisibilityFilter) = updateFilters { it.copy(visibility = visibility) }
    fun onCourseSelected(courseCatalogId: String?) = updateFilters { it.copy(courseCatalogId = courseCatalogId) }
    fun clearFilters() = updateFilters { WallFilters() }

    private fun updateFilters(change: (WallFilters) -> WallFilters) {
        if (archiveMode.value) {
            archiveFilters.value = change(archiveFilters.value)
            return
        }
        val next = change(_filters.value)
        _filters.value = next
        savedStateHandle[KEY_QUERY] = next.query
        savedStateHandle[KEY_VISIBILITY] = next.visibility.name
        savedStateHandle[KEY_COURSE] = next.courseCatalogId
    }

    private fun restoreFilters() = WallFilters(
        query = savedStateHandle.get<String>(KEY_QUERY).orEmpty(),
        visibility = savedStateHandle.get<String>(KEY_VISIBILITY)
            ?.let { runCatching { VisibilityFilter.valueOf(it) }.getOrNull() } ?: VisibilityFilter.ALL,
        courseCatalogId = savedStateHandle.get<String>(KEY_COURSE)
    )

    private inner class WallSession(val user: SessionUser, val scope: CoroutineScope) {
        private var confirmed: Map<Long, PostEntity> = emptyMap()
        private var pending: List<LocalPendingPost> = emptyList()
        /** No nulo mientras hay un snapshot en curso: eventos recibidos en ese intervalo. */
        private var buffer: MutableList<PostRealtimeEvent>? = null
        private var syncJob: Job? = null
        private var synced = false
        private val detailsInFlight = HashSet<Long>()
        private val updatesDuringDetail = mutableMapOf<Long, PostChangeRecord>()
        private val requestedCourses = HashSet<String>()

        suspend fun run() {
            scope.launch {
                pendingSource.observePending(user.id).collect {
                    pending = it.filter { p -> p.ownerId == user.id }
                    publish()
                }
            }
            // Si el canal no se une a tiempo, cargar igualmente: el muro no queda bloqueado.
            scope.launch {
                delay(SUBSCRIBE_TIMEOUT_MS)
                if (!synced && syncJob == null) startSync(reason = "canal no disponible")
            }
            observeRealtime()
        }

        private suspend fun observeRealtime() {
            var attempt = 0
            while (true) {
                try {
                    realtime.events(user.id).collect { event ->
                        attempt = 0
                        onRealtimeEvent(event)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Canal Realtime falló: ${e.message}")
                }
                // El flujo terminó o falló: los eventos siguientes podrían perderse.
                markInterrupted()
                delay(RECONNECT_DELAYS_MS[minOf(attempt++, RECONNECT_DELAYS_MS.lastIndex)])
            }
        }

        private fun onRealtimeEvent(event: PostRealtimeEvent) {
            when (event) {
                PostRealtimeEvent.Subscribed -> {
                    _uiState.update { it.copy(live = LiveStatus.LIVE) }
                    startSync(reason = if (synced) "resincronización tras reconexión" else "carga inicial")
                }
                PostRealtimeEvent.Interrupted -> markInterrupted()
                is PostRealtimeEvent.Inserted, is PostRealtimeEvent.Updated -> {
                    val pendingBuffer = buffer
                    if (pendingBuffer != null) pendingBuffer.add(event) else apply(event, buffered = false)
                }
            }
        }

        private fun markInterrupted() {
            _uiState.update { it.copy(live = LiveStatus.OFFLINE) }
        }

        /** Descarga el snapshot completo una vez; los eventos concurrentes quedan en búfer. */
        fun startSync(reason: String) {
            syncJob?.cancel()
            if (buffer == null) buffer = mutableListOf()
            if (!synced || _uiState.value.status is WallStatus.Error) {
                _uiState.update { it.copy(status = WallStatus.Loading) }
            }
            syncJob = scope.launch {
                Log.i(REQUEST_TAG, "GET_POSTS ($reason) usuario=${user.id}")
                postRepository.getPosts()
                    .onSuccess { posts ->
                        confirmed = WallMerger.snapshot(posts)
                        synced = true
                        _uiState.update { it.copy(status = WallStatus.Ready) }
                    }.onFailure { e ->
                        if (e is CancellationException) throw e
                        Log.w(TAG, "Error de snapshot: ${e.message}")
                        _uiState.update {
                            it.copy(status = WallStatus.Error("No se pudieron cargar los anuncios. Revisa tu conexión."))
                        }
                    }
                // Con o sin éxito, aplicar lo recibido para no perder eventos.
                val received = buffer.orEmpty()
                buffer = null
                received.forEach { apply(it, buffered = true) }
                publish()
                resolveRecipients()
            }
        }

        private fun apply(event: PostRealtimeEvent, buffered: Boolean) {
            when (event) {
                is PostRealtimeEvent.Inserted -> onInserted(event.record, buffered)
                is PostRealtimeEvent.Updated -> {
                    if (event.record.post_id in detailsInFlight) {
                        updatesDuringDetail[event.record.post_id] = event.record
                    }
                    confirmed = WallMerger.applyUpdate(confirmed, event.record, buffered)
                    publish()
                }
                else -> Unit
            }
        }

        private fun onInserted(record: PostChangeRecord, buffered: Boolean) {
            val id = record.post_id
            if (id in confirmed) {
                // Evento repetido o ya incluido en el snapshot: solo puede traer contador.
                confirmed = WallMerger.applyUpdate(confirmed, record, buffered)
                publish()
                return
            }
            if (!detailsInFlight.add(id)) return
            scope.launch {
                Log.i(REQUEST_TAG, "GET_POST_DETAIL post_id=$id (INSERT en vivo, sin GET_POSTS)")
                val result = postRepository.getPostDetail(id)
                detailsInFlight.remove(id)
                val update = updatesDuringDetail.remove(id)
                result.onSuccess { post ->
                    confirmed = WallMerger.upsert(confirmed, post)
                }.onFailure { e ->
                    if (e is CancellationException) throw e
                    if (e is PostNotAvailableException) {
                        Log.d(TAG, "Anuncio $id no visible para este usuario; se ignora")
                    } else {
                        // Sin red para el detalle: mostrar el registro crudo antes que perderlo.
                        confirmed = WallMerger.upsert(confirmed, WallMerger.fromRecord(record))
                    }
                }
                // Un comentario puede llegar antes que la respuesta HTTP del anuncio.
                if (update != null) confirmed = WallMerger.applyUpdate(confirmed, update, buffered = true)
                publish()
                resolveRecipients()
            }
        }

        private fun publish() {
            if (session !== this) return
            _uiState.update {
                it.copy(items = WallMerger.buildItems(confirmed.values, pending))
            }
        }

        /** Nombre del destinatario de privados para el docente; una consulta por curso. */
        private fun resolveRecipients() {
            if (user.role != ROLE_PROFESSOR) return
            val known = _uiState.value.recipientNames
            val courses = confirmed.values
                .filter { it.isPrivate && !it.receiverPrivate.isNullOrBlank() && it.receiverPrivate !in known }
                .map { it.courseCatalogId }
                .filter { it.isNotBlank() && requestedCourses.add(it) }
                .toSet()
            courses.forEach { courseId ->
                scope.launch {
                    studentRepository.courseStudent(CourseCatalogRequest(courseId)).onSuccess { students ->
                        val names = students.associate { it.student_id to "${it.firstname} ${it.surname}".trim() }
                        _uiState.update { it.copy(recipientNames = it.recipientNames + names) }
                    }.onFailure {
                        requestedCourses.remove(courseId)
                        Log.d(TAG, "No se resolvieron destinatarios de $courseId: ${it.message}")
                    }
                }
            }
        }
    }

    private companion object {
        const val TAG = "WallViewModel"
        /** Etiqueta de Logcat para evidenciar qué consultas se hacen y por qué. */
        const val REQUEST_TAG = "WallRequests"
        const val ROLE_PROFESSOR = "PROFESSOR"
        const val SUBSCRIBE_TIMEOUT_MS = 8_000L
        const val MAX_QUERY = 100
        const val KEY_QUERY = "wall_query"
        const val KEY_VISIBILITY = "wall_visibility"
        const val KEY_COURSE = "wall_course"
        val RECONNECT_DELAYS_MS = longArrayOf(2_000, 5_000, 15_000, 30_000)
    }
}
