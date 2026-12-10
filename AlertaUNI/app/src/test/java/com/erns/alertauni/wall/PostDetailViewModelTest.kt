package com.erns.alertauni.wall

import androidx.lifecycle.SavedStateHandle
import com.erns.alertauni.screen.detail.PostDetailViewModel
import com.erns.alertauni.screen.detail.PostDetailViewModel.DetailState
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
class PostDetailViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val posts = FakePostRepository()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(id: String?, user: FakeActiveUser = FakeActiveUser(STUDENT)) =
        PostDetailViewModel(SavedStateHandle(mapOf(PostDetailViewModel.ARG_POST_ID to id)), posts, user)

    @Test
    fun `abre un anuncio autorizado consultando solo su id`() = runTest(dispatcher) {
        posts.details[4] = post(4, isPrivate = true, receiver = STUDENT.id)
        val vm = vm("4")
        runCurrent()
        val state = vm.state.value as DetailState.Found
        assertTrue(state.isForMe)
        assertEquals(listOf(4L), posts.detailCalls)
        assertEquals(0, posts.getPostsCalls)
    }

    @Test
    fun `privado ajeno o inexistente se rechaza`() = runTest(dispatcher) {
        val vm = vm("99")
        runCurrent()
        assertEquals(DetailState.NotAvailable, vm.state.value)
    }

    @Test
    fun `id invalido no consulta al servidor`() = runTest(dispatcher) {
        val vm = vm("abc")
        runCurrent()
        assertEquals(DetailState.InvalidId, vm.state.value)
        assertTrue(posts.detailCalls.isEmpty())
    }

    @Test
    fun `sin sesion espera al usuario antes de consultar`() = runTest(dispatcher) {
        posts.details[4] = post(4)
        val user = FakeActiveUser(null)
        val vm = vm("4", user)
        runCurrent()
        assertEquals(DetailState.Loading, vm.state.value)
        user.state.value = STUDENT
        runCurrent()
        assertTrue(vm.state.value is DetailState.Found)
    }

    @Test
    fun `error de red permite reintentar`() = runTest(dispatcher) {
        posts.detailFailure = RuntimeException("sin red")
        val vm = vm("4")
        runCurrent()
        assertTrue(vm.state.value is DetailState.Error)
        posts.detailFailure = null
        posts.details[4] = post(4)
        vm.load()
        runCurrent()
        assertTrue(vm.state.value is DetailState.Found)
    }
}
