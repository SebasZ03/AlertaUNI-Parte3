package com.erns.alertauni.screen.contact

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.erns.alertauni.data.model.CourseCatalogRequest
import com.erns.alertauni.data.model.PostPrivateRequest
import com.erns.alertauni.data.model.PostPrivateResponse
import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.data.model.StudentEntity
import com.erns.alertauni.data.repository.AnnounceRepository
import com.erns.alertauni.data.repository.ContactRepository
import com.erns.alertauni.data.repository.StudentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import javax.inject.Inject

sealed interface PrivatePostState {
    data object Idle : PrivatePostState
    data object Loading : PrivatePostState
    data class Success(val response: PostPrivateResponse) : PrivatePostState
    data class Error(val message: String) : PrivatePostState
}
@HiltViewModel
class ContactViewModel @Inject constructor(
    private val contactRepository: ContactRepository,
    private val studentRepository: StudentRepository,
    private val announceRepository: AnnounceRepository
) : ViewModel() {
    private val TAG = "ContactViewModel"
    private val _students = MutableStateFlow<List<StudentEntity>>(emptyList())
    val students: StateFlow<List<StudentEntity>> = _students

    private val _studentEnrollmentList = MutableStateFlow<List<StudentEnrollment>>(emptyList())
    val studentEnrollmentList: StateFlow<List<StudentEnrollment>> =
        _studentEnrollmentList.asStateFlow()

    private val _privatePostState = MutableStateFlow<PrivatePostState>(PrivatePostState.Idle)

    val privatePostState: StateFlow<PrivatePostState> =
        _privatePostState.asStateFlow()

    init {
        getCourses()
    }

    private fun getCourses() {
        viewModelScope.launch {
            studentRepository.getStudentEnrollment()
                .onSuccess {
                    _studentEnrollmentList.value = it

                }.onFailure {
                    Log.d(TAG, it.message.toString())
                }
        }

    }

    private var rosterJob: Job? = null

    fun getStudentByCourse(courseCatalogRequest: CourseCatalogRequest) {
        rosterJob?.cancel()
        _students.value = emptyList()
        rosterJob = viewModelScope.launch {
            val result = contactRepository.getStudentsByCourse(courseCatalogRequest)
            if (!isActive) return@launch
            result.onSuccess { rows ->
                _students.value = rows.filter { it.course_catalog_id == courseCatalogRequest.courseCatalogId }
            }.onFailure { Log.e(TAG, "Error obteniendo estudiantes", it) }
        }
    }

    fun consumePrivateResult() {
        _privatePostState.value = PrivatePostState.Idle
    }

    fun addPostPrivate(postPrivateRequest: PostPrivateRequest) {
        if (_privatePostState.value is PrivatePostState.Loading) return
        viewModelScope.launch {
            _privatePostState.value = PrivatePostState.Loading

            announceRepository.addPostPrivate(postPrivateRequest)
                .onSuccess {
                    _privatePostState.value = PrivatePostState.Success(it)
                }
                .onFailure {
                    _privatePostState.value =
                        PrivatePostState.Error(
                            it.message ?: "No se pudo publicar el anuncio"
                        )
                }
        }
    }
}