package com.erns.alertauni.screen.course

import android.util.Log
import com.erns.alertauni.data.model.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.repository.StudentRepository
import com.erns.alertauni.data.session.ActiveUserSource
import com.erns.alertauni.security.SessionUser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Cursos del usuario actual según `service-student-enrollment`.
 *
 * El servidor (RLS) devuelve al estudiante solo sus matrículas y al docente sus cursos
 * asignados.
 */
@HiltViewModel
class CourseViewModel @Inject constructor(
    private val studentRepository: StudentRepository,
    private val activeUser: ActiveUserSource
) : ViewModel() {

    sealed interface CoursesStatus {
        data object Loading : CoursesStatus
        data object Ready : CoursesStatus
        data class Error(val message: String) : CoursesStatus
    }

    data class CoursesUiState(
        val userName: String = "",
        val isProfessor: Boolean = false,
        val status: CoursesStatus = CoursesStatus.Loading,
        val courses: List<StudentEnrollment> = emptyList()
    ) {
        val isEmpty: Boolean get() = status == CoursesStatus.Ready && courses.isEmpty()
    }

    private val _uiState = MutableStateFlow(CoursesUiState())
    val uiState: StateFlow<CoursesUiState> = _uiState.asStateFlow()

    private val retryRequests = Channel<Unit>(Channel.CONFLATED)

    private val panel = MutableStateFlow<Enrollment?>(null)
    val enrollment = panel.asStateFlow()
    private var task: Job? = null

    init {
        viewModelScope.launch {
            activeUser.user.distinctUntilChangedBy { it?.id }.collectLatest { user ->
                dismissEnrollment()
                // Nunca conservar cursos de la cuenta anterior.
                _uiState.value = CoursesUiState(
                    userName = user?.name.orEmpty(),
                    isProfessor = user?.role == ROLE_PROFESSOR
                )
                if (user == null) return@collectLatest
                load(user)
                for (request in retryRequests) load(user)
            }
        }
    }

    fun retry() {
        retryRequests.trySend(Unit)
    }

    private suspend fun load(user: SessionUser) {
        _uiState.value = _uiState.value.copy(status = CoursesStatus.Loading)
        studentRepository.getStudentEnrollment()
            .onSuccess { courses ->
                _uiState.value = _uiState.value.copy(
                    status = CoursesStatus.Ready,
                    courses = courses.sortedWith(compareBy({ it.courseCode }, { it.groupType }))
                )
            }.onFailure {
                Log.d(TAG, "Error cargando cursos de ${user.id}: ${it.message}")
                _uiState.value = _uiState.value.copy(
                    status = CoursesStatus.Error("No se pudieron cargar los cursos. Revisa tu conexión.")
                )
            }
    }

    data class Enrollment(
        val teaching: StudentEnrollment? = null,
        val invite: CourseInvite? = null,
        val roster: List<StudentEntity>? = null,
        val code: String = "",
        val found: StudentEnrollment? = null,
        val complete: Boolean = false,
        val busy: Boolean = false,
        val error: String? = null
    )
    fun dismissEnrollment() {
        task?.cancel()
        panel.value = null
    }

    fun openEnrollment(course: StudentEnrollment? = null) {
        panel.value = Enrollment(teaching = course)
        if (course != null) manage("read")
    }

    fun editCode(raw: String) {
        val code = raw.trim().uppercase()
        panel.value = if (code.matches(Regex("[A-Z0-9]{0,6}"))) Enrollment(code = code)
            else Enrollment(error = "Usa un código de seis letras o números.")
    }

    private fun runAction(action: suspend (Enrollment) -> Enrollment) {
        val current = panel.value ?: return
        if (current.busy) return
        panel.value = current.copy(busy = true, error = null)
        task = viewModelScope.launch {
            val next = try {
                action(current.copy(error = null))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is BackendException && (e.httpStatusCode == 404 || e.errorData.code == "INVALID_CODE"))
                    Enrollment(code = current.code, error = "El código no existe o las inscripciones están cerradas.")
                else current.copy(error = "No se pudo completar. Revisa tu conexión y vuelve a intentarlo.")
            }
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            panel.value = next
        }
    }

    fun manage(action: String) = runAction { state ->
        val id = requireNotNull(state.teaching).course_catalog_id
        if (action == "roster") {
            state.copy(roster = studentRepository.courseStudent(CourseCatalogRequest(id)).getOrThrow())
        } else {
            val invite = studentRepository.invite(id, action)
            state.copy(invite = invite, roster = null)
        }
    }

    fun find() = runAction { state ->
        val course = studentRepository.findCourse(ClassCodeRequest(state.code)).getOrThrow()
        state.copy(found = course, complete = course.enrolled)
    }

    fun enroll() = runAction { state ->
        val course = requireNotNull(state.found)
        val result = studentRepository.courseEnroll(CourseEnrollRequest(course.course_catalog_id, state.code)).getOrThrow()
        retry()
        state.copy(found = course.copy(enrolled = result.already), complete = true)
    }

    private companion object {
        const val TAG = "CourseViewModel"
        const val ROLE_PROFESSOR = "PROFESSOR"
    }
}
