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

    fun getStudentByCourse(courseCatalogRequest: CourseCatalogRequest) {
        viewModelScope.launch {
            _students.value = emptyList()

            contactRepository.getStudentsByCourse(courseCatalogRequest)
                .onSuccess {
                    _students.value = it
                }
                .onFailure {
                    _students.value = emptyList()
                    Log.e(TAG, "Error obteniendo estudiantes", it)
                }
        }
    }

    fun addPostPrivate(postPrivateRequest: PostPrivateRequest) {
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