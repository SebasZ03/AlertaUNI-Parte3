package com.erns.alertauni.wall

import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.screen.course.CourseViewModel
import com.erns.alertauni.screen.course.CourseViewModel.CoursesStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CourseViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val students = FakeStudentRepository()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun course(code: String) = StudentEnrollment(
        "cat-$code", "c-$code", code, "Curso $code", "2026-B", "Teoría", "A", "Docente", "Uno", "doc@unsa.edu.pe"
    )

    @Test
    fun `lista las matriculas reales del estudiante`() = runTest(dispatcher) {
        students.enrollment = Result.success(listOf(course("B"), course("A")))
        val vm = CourseViewModel(students, FakeActiveUser(STUDENT))
        runCurrent()
        assertEquals(CoursesStatus.Ready, vm.uiState.value.status)
        assertEquals(listOf("A", "B"), vm.uiState.value.courses.map { it.courseCode })
        assertEquals(false, vm.uiState.value.isProfessor)
    }

    @Test
    fun `sin matriculas es vacio, no error`() = runTest(dispatcher) {
        val vm = CourseViewModel(students, FakeActiveUser(STUDENT))
        runCurrent()
        assertTrue(vm.uiState.value.isEmpty)
    }

    @Test
    fun `error y reintento`() = runTest(dispatcher) {
        students.enrollment = Result.failure(RuntimeException("sin red"))
        val vm = CourseViewModel(students, FakeActiveUser(STUDENT))
        runCurrent()
        assertTrue(vm.uiState.value.status is CoursesStatus.Error)
        students.enrollment = Result.success(listOf(course("A")))
        vm.retry()
        runCurrent()
        assertEquals(1, vm.uiState.value.courses.size)
    }

    @Test
    fun `cambio de cuenta no conserva cursos anteriores`() = runTest(dispatcher) {
        students.enrollment = Result.success(listOf(course("A")))
        val user = FakeActiveUser(STUDENT)
        val vm = CourseViewModel(students, user)
        runCurrent()
        students.enrollment = Result.success(emptyList())
        user.state.value = PROFESSOR
        runCurrent()
        assertTrue(vm.uiState.value.isProfessor)
        assertTrue(vm.uiState.value.courses.isEmpty())
        assertEquals(2, students.enrollmentCalls)
    }
}
