package com.erns.alertauni.screen.course

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.model.StudentEnrollment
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
 * asignados. La matrícula es administrativa: esta pantalla solo lista, no registra.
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

    init {
        viewModelScope.launch {
            activeUser.user.distinctUntilChangedBy { it?.id }.collectLatest { user ->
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

    private companion object {
        const val TAG = "CourseViewModel"
        const val ROLE_PROFESSOR = "PROFESSOR"
    }
}
