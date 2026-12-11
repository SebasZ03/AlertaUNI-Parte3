package com.erns.alertauni.wall

import androidx.lifecycle.SavedStateHandle
import com.erns.alertauni.data.local.LocalPendingPost
import com.erns.alertauni.data.local.PendingState
import com.erns.alertauni.data.model.StudentEntity
import com.erns.alertauni.data.remote.PostRealtimeEvent
import com.erns.alertauni.screen.wall.LiveStatus
import com.erns.alertauni.screen.wall.WallItem
import com.erns.alertauni.screen.wall.WallStatus
import com.erns.alertauni.screen.wall.VisibilityFilter
import com.erns.alertauni.screen.wall.WallViewModel
import com.erns.alertauni.screen.wall.visibilityLabel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
class WallViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var user: FakeActiveUser
    private lateinit var posts: FakePostRepository
    private lateinit var students: FakeStudentRepository
    private lateinit var realtime: FakeRealtime
    private lateinit var pending: FakePending

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        user = FakeActiveUser(PROFESSOR)
        posts = FakePostRepository()
        students = FakeStudentRepository()
        realtime = FakeRealtime()
        pending = FakePending()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(saved: SavedStateHandle = SavedStateHandle()) =
        WallViewModel(saved, user, posts, students, realtime, pending)

    private fun WallViewModel.keys() = uiState.value.items.map { it.key }

    /** Crea el ViewModel, une el canal y completa la carga inicial. */
    private suspend fun TestScope.ready(vararg snapshot: com.erns.alertauni.data.model.PostEntity): WallViewModel {
        posts.snapshot = Result.success(snapshot.toList())
        val vm = viewModel()
        runCurrent()
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Subscribed)
        runCurrent()
        return vm
    }

    @Test
    fun `carga inicial tras autenticar ordenada y con canal activo`() = runTest(dispatcher) {
        val vm = ready(post(1, "2026-12-08T10:00:00.000000Z"), post(2), post(3))
        assertEquals(WallStatus.Ready, vm.uiState.value.status)
        assertEquals(LiveStatus.LIVE, vm.uiState.value.live)
        assertEquals(listOf("post-3", "post-2", "post-1"), vm.keys())
        assertEquals(1, posts.getPostsCalls)
        assertEquals(1, realtime.activeSubscriptions)
    }

    @Test
    fun `lista vacia valida no es error`() = runTest(dispatcher) {
        val vm = ready()
        assertTrue(vm.uiState.value.isEmpty)
    }

    @Test
    fun `error de red y reintento`() = runTest(dispatcher) {
        posts.snapshot = Result.failure(RuntimeException("sin red"))
        val vm = viewModel()
        runCurrent()
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Subscribed)
        runCurrent()
        assertTrue(vm.uiState.value.status is WallStatus.Error)
        assertTrue(!vm.uiState.value.isEmpty)

        posts.snapshot = Result.success(listOf(post(1)))
        vm.retry()
        runCurrent()
        assertEquals(WallStatus.Ready, vm.uiState.value.status)
        assertEquals(listOf("post-1"), vm.keys())
    }

    @Test
    fun `insert en vivo consulta solo el detalle de ese id y queda primero`() = runTest(dispatcher) {
        val vm = ready(post(1), post(2))
        posts.details[9] = post(9, "2026-12-09T12:00:00.000000Z")
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Inserted(record(9)))
        runCurrent()
        assertEquals("post-9", vm.keys().first())
        assertEquals(listOf(9L), posts.detailCalls)
        assertEquals("No se vuelve a pedir GET_POSTS", 1, posts.getPostsCalls)
    }

    @Test
    fun `evento repetido no duplica ni repite consultas`() = runTest(dispatcher) {
        val vm = ready(post(1))
        posts.details[9] = post(9, "2026-12-09T12:00:00.000000Z")
        repeat(3) { realtime.send(PROFESSOR.id, PostRealtimeEvent.Inserted(record(9))) }
        runCurrent()
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Inserted(record(9)))
        runCurrent()
        assertEquals(listOf("post-9", "post-1"), vm.keys())
        assertEquals(listOf(9L), posts.detailCalls)
    }

    @Test
    fun `eventos durante el snapshot se aplican despues sin perdidas ni duplicados`() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        posts.gate = gate
        posts.snapshot = Result.success(listOf(post(1), post(2)))
        posts.details[3] = post(3, "2026-12-09T12:00:00.000000Z")
        val vm = viewModel()
        runCurrent()
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Subscribed)
        runCurrent()
        // Llegan mientras GET_POSTS está en curso: uno ya incluido en el snapshot y uno nuevo.
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Inserted(record(2)))
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Inserted(record(3)))
        runCurrent()
        assertTrue(posts.detailCalls.isEmpty())

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("post-3", "post-2", "post-1"), vm.keys())
        assertEquals(listOf(3L), posts.detailCalls)
    }

    @Test
    fun `update actualiza contador sin descargar comentarios ni reordenar`() = runTest(dispatcher) {
        val vm = ready(post(1, "2026-12-08T10:00:00.000000Z"), post(2))
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Updated(record(1, count = 4)))
        runCurrent()
        val first = vm.uiState.value.items.last() as WallItem.Confirmed
        assertEquals(1L, first.post.id)
        assertEquals(4, first.post.countComments)
        assertEquals(listOf("post-2", "post-1"), vm.keys())
        assertEquals(1, posts.getPostsCalls)
        assertTrue(posts.detailCalls.isEmpty())
    }

    @Test
    fun `insert no autorizado se ignora`() = runTest(dispatcher) {
        val vm = ready(post(1))
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Inserted(record(50)))
        runCurrent()
        assertEquals(listOf("post-1"), vm.keys())
    }

    @Test
    fun `pendiente local se convierte en un unico anuncio confirmado`() = runTest(dispatcher) {
        val vm = ready(post(1))
        pending.pending.value = listOf(
            LocalPendingPost("R-1", PROFESSOR.id, "C1", "IDNP", "Nuevo", "x", false, null,
                "2026-12-09T13:00:00Z", PendingState.DRAFT_SENDING)
        )
        runCurrent()
        assertEquals(listOf("pending-R-1", "post-1"), vm.keys())

        posts.details[5] = post(5, "2026-12-09T13:00:01.000000Z", requestId = "R-1")
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Inserted(record(5, requestId = "R-1")))
        runCurrent()
        assertEquals(listOf("post-5", "post-1"), vm.keys())
    }

    @Test
    fun `pendientes de otra cuenta no se muestran`() = runTest(dispatcher) {
        val vm = ready()
        pending.pending.value = listOf(
            LocalPendingPost("R-2", STUDENT.id, "C1", "IDNP", "Ajeno", "x", false, null,
                "2026-12-09T13:00:00Z", PendingState.FAILED)
        )
        runCurrent()
        assertTrue(vm.keys().isEmpty())
    }

    @Test
    fun `cambio de cuenta limpia el muro y reemplaza la suscripcion`() = runTest(dispatcher) {
        val vm = ready(post(1))
        assertEquals(listOf("post-1"), vm.keys())

        posts.snapshot = Result.success(listOf(post(20)))
        user.state.value = STUDENT
        runCurrent()
        assertTrue("No se conservan anuncios del usuario anterior", vm.keys().isEmpty())
        assertEquals(STUDENT.id, vm.uiState.value.userId)
        assertEquals(1, realtime.activeSubscriptions)

        // Un evento del canal anterior ya no llega.
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Inserted(record(77)))
        realtime.send(STUDENT.id, PostRealtimeEvent.Subscribed)
        runCurrent()
        assertEquals(listOf("post-20"), vm.keys())
        assertEquals(listOf(PROFESSOR.id, STUDENT.id), realtime.subscribedUsers)
    }

    @Test
    fun `cerrar sesion cancela la suscripcion y vacia el estado`() = runTest(dispatcher) {
        val vm = ready(post(1))
        user.state.value = null
        runCurrent()
        assertEquals(0, realtime.activeSubscriptions)
        assertTrue(vm.keys().isEmpty())
        assertEquals(null, vm.uiState.value.userId)
    }

    @Test
    fun `reconexion del canal resincroniza una vez`() = runTest(dispatcher) {
        val vm = ready(post(1))
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Interrupted)
        runCurrent()
        assertEquals(LiveStatus.OFFLINE, vm.uiState.value.live)
        posts.snapshot = Result.success(listOf(post(1), post(2)))
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Subscribed)
        runCurrent()
        assertEquals(2, posts.getPostsCalls)
        assertEquals(listOf("post-2", "post-1"), vm.keys())
    }

    @Test
    fun `destinatario de privado visible para docente y estudiante`() = runTest(dispatcher) {
        students.students["C1"] = listOf(StudentEntity("C1", OTHER_STUDENT, "2020", "Ana", "Pérez", "a@unsa.edu.pe"))
        val vm = ready(post(1, isPrivate = true, receiver = OTHER_STUDENT))
        val item = vm.uiState.value.items.single() as WallItem.Confirmed
        assertEquals("Privado · para Ana Pérez", visibilityLabel(item.post, PROFESSOR.id, vm.uiState.value.recipientNames))
        assertEquals("Privado · dirigido a ti", visibilityLabel(item.post, OTHER_STUDENT, emptyMap()))
        assertEquals("Público · todo el curso", visibilityLabel(post(2), PROFESSOR.id, emptyMap()))
    }

    @Test
    fun `filtros reducen la lista visible sin consultar al servidor`() = runTest(dispatcher) {
        val vm = ready(post(1, course = "C1"), post(2, course = "C2", isPrivate = true, receiver = OTHER_STUDENT), post(3, course = "C2"))
        vm.onVisibilityChange(VisibilityFilter.PRIVATE)
        runCurrent()
        assertEquals(listOf("post-2"), vm.screen.value.visibleItems.map { it.key })
        vm.onVisibilityChange(VisibilityFilter.ALL)
        vm.onCourseSelected("C2")
        vm.onQueryChange("anuncio 3")
        runCurrent()
        assertEquals(listOf("post-3"), vm.screen.value.visibleItems.map { it.key })
        assertEquals(listOf("C1", "C2"), vm.screen.value.courseOptions.map { it.courseCatalogId })
        assertEquals(1, posts.getPostsCalls)

        vm.onQueryChange("no existe")
        runCurrent()
        assertTrue(vm.screen.value.noResults)
        vm.clearFilters()
        runCurrent()
        assertEquals(3, vm.screen.value.visibleItems.size)
    }

    @Test
    fun `un anuncio nuevo respeta los filtros activos`() = runTest(dispatcher) {
        val vm = ready(post(1))
        vm.onVisibilityChange(VisibilityFilter.PRIVATE)
        posts.details[9] = post(9, "2026-12-09T12:00:00.000000Z")
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Inserted(record(9)))
        runCurrent()
        assertEquals(listOf("post-9", "post-1"), vm.keys())
        assertTrue(vm.screen.value.visibleItems.isEmpty())
    }

    @Test
    fun `filtros se restauran tras recrear el proceso`() = runTest(dispatcher) {
        val saved = SavedStateHandle()
        val first = viewModel(saved)
        first.onQueryChange("examen")
        first.onVisibilityChange(VisibilityFilter.PUBLIC)
        val restored = viewModel(saved)
        assertEquals("examen", restored.filters.value.query)
        assertEquals(VisibilityFilter.PUBLIC, restored.filters.value.visibility)
    }

    @Test
    fun `cambio de cuenta limpia los filtros`() = runTest(dispatcher) {
        val vm = ready(post(1))
        vm.onQueryChange("algo")
        user.state.value = STUDENT
        runCurrent()
        assertEquals("", vm.filters.value.query)
    }

    @Test
    fun comentarioDuranteCargaDeDetalleNoSePierde() = runTest(dispatcher) {
        val vm = ready()
        posts.details[9] = post(9)
        val gate = CompletableDeferred<Unit>()
        posts.detailGate = gate
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Inserted(record(9)))
        runCurrent()
        realtime.send(PROFESSOR.id, PostRealtimeEvent.Updated(record(9, count = 1)))
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertEquals(1, (vm.uiState.value.items.single() as WallItem.Confirmed).post.countComments)
        assertEquals(1, posts.getPostsCalls)
        assertEquals(listOf(9L), posts.detailCalls)
    }
}
