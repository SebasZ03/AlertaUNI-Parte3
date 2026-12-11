package com.erns.alertauni.screen.post

import com.erns.alertauni.screen.wall.courseLabel
import com.erns.alertauni.screen.contact.ContactViewModel
import com.erns.alertauni.data.model.CourseCatalogRequest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.erns.alertauni.R
import com.erns.alertauni.screen.common.AppTopBar
import com.erns.alertauni.screen.common.LoadingState
import com.erns.alertauni.screen.common.MessageState
import com.erns.alertauni.screen.wall.ConfirmedPostCard
import com.erns.alertauni.screen.wall.CourseOption
import com.erns.alertauni.screen.wall.LiveStatus
import com.erns.alertauni.screen.wall.PendingPostCard
import com.erns.alertauni.screen.wall.VisibilityFilter
import com.erns.alertauni.screen.wall.WallColors
import com.erns.alertauni.screen.wall.WallFilters
import com.erns.alertauni.screen.wall.WallItem
import com.erns.alertauni.screen.wall.WallScreenState
import com.erns.alertauni.screen.wall.WallStatus
import com.erns.alertauni.screen.wall.WallViewModel
import com.erns.alertauni.screen.wall.visibilityLabel
import com.erns.alertauni.ui.theme.MyBorderColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor
import com.erns.alertauni.ui.theme.MySecondaryColor
import com.erns.alertauni.ui.theme.MySurfaceColor
import kotlinx.coroutines.launch

/**
 * Muro de anuncios de docente y estudiante.
 *
 * El estado del muro viene de [WallViewModel]; [PostViewModel] conserva la creación de
 * anuncios (módulo del integrante 1).
 */
@Composable
fun PostScreen(
    joinedCourse: String? = null,
    onJoinedHandled: () -> Unit = {},
    onOpenDetail: (Long) -> Unit,
    onOpenComments: (Long) -> Unit,
    snackbarHostState: SnackbarHostState,
    onFabActionReady: (() -> Unit) -> Unit
) {
    val wallViewModel: WallViewModel = hiltViewModel()
    val postViewModel: PostViewModel = hiltViewModel()
    LaunchedEffect(joinedCourse) {
        if (joinedCourse != null) {
            wallViewModel.clearFilters()
            wallViewModel.onCourseSelected(joinedCourse)
            wallViewModel.retry()
            onJoinedHandled()
        }
    }
    val screen by wallViewModel.screen.collectAsState()
    val catalogCourses by postViewModel.catalogCourses.collectAsState()
    LaunchedEffect(catalogCourses) {
        wallViewModel.setCourseLabels(catalogCourses.associate { it.id to courseLabel(it.courseName, it.courseCode) })
    }
    val scope = rememberCoroutineScope()
    val showAddDialog = remember { mutableStateOf(false) }

    val catalogStatus by postViewModel.catalogStatus.collectAsState()
    val onClickFloatingActionButton: () -> Unit = {
        if (catalogStatus == PostViewModel.CatalogStatus.ERROR) postViewModel.retryCatalog()
        showAddDialog.value = true
    }

    LaunchedEffect(showAddDialog.value, catalogStatus) {
        if (!showAddDialog.value || catalogCourses.isNotEmpty()) return@LaunchedEffect
        val message = when (catalogStatus) {
            PostViewModel.CatalogStatus.LOADING -> "Consultando cursos…"
            PostViewModel.CatalogStatus.ERROR -> "No se pudieron cargar los cursos. Pulsa Crear anuncio para reintentar."
            PostViewModel.CatalogStatus.READY -> "No tienes cursos asignados para publicar."
        }
        if (catalogStatus != PostViewModel.CatalogStatus.LOADING) {
            showAddDialog.value = false
            scope.launch { snackbarHostState.showSnackbar(message) }
        } else snackbarHostState.showSnackbar(message)
    }

    // SideEffect: tras cada composición exitosa, publica la acción vigente del FAB en el
    // Scaffold externo (receptor estable fuera de este composable). No hace red ni
    // escrituras: solo sincroniza una referencia, y no se ejecuta si la composición se descarta.
    SideEffect { onFabActionReady(onClickFloatingActionButton) }

    val state by postViewModel.postState.collectAsState()
    LaunchedEffect(state) {
        when (val result = state) {
            PostViewModel.PostState.Queued -> {
                showAddDialog.value = false
                postViewModel.consumeResult()
                snackbarHostState.showSnackbar("Anuncio guardado para envío")
            }
            is PostViewModel.PostState.UnSaved -> {
                postViewModel.consumeResult()
                snackbarHostState.showSnackbar(result.message)
            }
            else -> Unit
        }
    }
    if (showAddDialog.value && catalogCourses.isNotEmpty()) {
        val contacts: ContactViewModel = hiltViewModel()
        val students by contacts.students.collectAsState()
        val draft by postViewModel.draft.collectAsState()
        AddPostDialog(
            submitting = state == PostViewModel.PostState.Loading,
            onDismiss = {
                postViewModel.flushDraft()
                showAddDialog.value = false
            },
            onClickNewPost = { course, title, body, privatePost, receiver, comments ->
                if (state != PostViewModel.PostState.Loading) {
                    postViewModel.onDraftChanged(course, title, body, privatePost, receiver, comments)
                    postViewModel.createPendingPost()
                }
            },
            catalogCourses = catalogCourses,
            students = students,
            onCourseSelected = { contacts.getStudentByCourse(CourseCatalogRequest(courseCatalogId = it)) },
            draft = draft,
            onDraftChanged = postViewModel::onDraftChanged
        )
    }

    // remember: mismas referencias entre recomposiciones; la lista no se recompone por callbacks.
    val actions = remember(wallViewModel, onOpenDetail, onOpenComments) {
        WallActions(
            onQueryChange = wallViewModel::onQueryChange,
            onVisibilityChange = wallViewModel::onVisibilityChange,
            onCourseSelected = wallViewModel::onCourseSelected,
            onClearFilters = wallViewModel::clearFilters,
            onRetry = wallViewModel::retry,
            onToggleArchive = wallViewModel::toggleArchive,
            onOpenDetail = onOpenDetail,
            onOpenComments = onOpenComments
        )
    }
    WallContent(screen = screen, actions = actions)
}

/** Callbacks del muro agrupados: una sola referencia estable para la composición. */
@androidx.compose.runtime.Stable
class WallActions(
    val onQueryChange: (String) -> Unit,
    val onVisibilityChange: (VisibilityFilter) -> Unit,
    val onCourseSelected: (String?) -> Unit,
    val onClearFilters: () -> Unit,
    val onRetry: () -> Unit,
    val onOpenDetail: (Long) -> Unit,
    val onOpenComments: (Long) -> Unit,
    val onToggleArchive: () -> Unit = {}
)

@Composable
fun WallContent(screen: WallScreenState, actions: WallActions) {
    val wall = screen.wall
    Column(Modifier.fillMaxSize().background(WallColors.Background)) {
        AppTopBar(
            title = if (screen.archived) "Archivados" else if (wall.isProfessor) "Anuncios de mis cursos" else "Anuncios",
            subtitle = (if (wall.isProfessor) "Docente" else "Estudiante") + " · " + when (wall.status) {
                is WallStatus.Error -> "Sin sincronizar"
                WallStatus.Loading -> "Cargando…"
                else -> liveLabel(wall.live)
            },
            subtitleColor = if (wall.live == LiveStatus.LIVE) MyPrimaryForegroundColor
            else MyPrimaryForegroundColor.copy(alpha = 0.75f)
        )
        if (wall.isProfessor) TextButton(onClick = actions.onToggleArchive) {
            Text(if (screen.archived) "Volver al muro activo" else "Ver archivados")
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val status = wall.status
            when {
                wall.items.isEmpty() && status is WallStatus.Loading -> LoadingState("Cargando anuncios…")
                wall.items.isEmpty() && status is WallStatus.Error -> MessageState(
                    title = "Muro no disponible",
                    message = status.message,
                    actionLabel = "Reintentar",
                    onAction = actions.onRetry
                )
                wall.isEmpty -> MessageState(
                    title = if (screen.archived) "Sin archivados" else "Sin anuncios",
                    message = if (screen.archived) "Aquí aparecerán los anuncios que archives." else if (wall.isProfessor) "Aún no hay anuncios en tus cursos. Usa «Crear anuncio» para publicar el primero."
                    else "Aún no hay anuncios en tus cursos. Aparecerán aquí automáticamente."
                )
                else -> WallGrid(screen, actions)
            }
        }
    }
}

private fun liveLabel(live: LiveStatus) = when (live) {
    LiveStatus.CONNECTING -> "Conectando…"
    LiveStatus.LIVE -> "● En vivo"
    LiveStatus.OFFLINE -> "Sin conexión en vivo"
}

/**
 * Lista del muro. `LazyVerticalStaggeredGrid` adaptable: una columna en teléfonos
 * (< 640 dp de ancho) y dos o más en horizontal o tabletas, con tarjetas de alto variable.
 * Componer solo lo visible, con `key` estable por anuncio y `contentType`, evita recomponer
 * o re-medir toda la lista cuando llega un evento.
 */
@Composable
private fun WallGrid(screen: WallScreenState, actions: WallActions) {
    val wall = screen.wall
    val gridState = rememberLazyStaggeredGridState()
    val scope = rememberCoroutineScope()
    val firstKey = screen.visibleItems.firstOrNull()?.key
    // El índice 0 es la cabecera de filtros: "arriba" = cabecera o primer anuncio visibles.
    val atTop by remember { derivedStateOf { gridState.firstVisibleItemIndex <= 1 } }
    var seenTopKey by rememberSaveable { mutableStateOf(firstKey) }

    // LaunchedEffect con clave = primer anuncio: solo se relanza cuando llega uno más
    // reciente. Si el usuario estaba arriba se desplaza; si no, se avisa con un botón.
    LaunchedEffect(firstKey) {
        if (firstKey != null && atTop) {
            gridState.animateScrollToItem(0)
            seenTopKey = firstKey
        }
    }
    LaunchedEffect(atTop) { if (atTop) seenTopKey = firstKey }

    Box(Modifier.fillMaxSize()) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(minSize = 320.dp),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp, end = 12.dp, top = 4.dp,
                // Espacio para que el FAB «Crear anuncio» no tape la última tarjeta.
                bottom = if (wall.isProfessor) 96.dp else 16.dp
            ),
            verticalItemSpacing = 10.dp,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "filters", contentType = "filters", span = StaggeredGridItemSpan.FullLine) {
                WallFiltersHeader(
                    filters = screen.filters,
                    courseOptions = screen.courseOptions,
                    resultCount = screen.visibleItems.size,
                    actions = actions
                )
            }
            val status = wall.status
            if (status is WallStatus.Error) {
                item(key = "sync-error", contentType = "banner", span = StaggeredGridItemSpan.FullLine) {
                    TextButton(onClick = actions.onRetry, modifier = Modifier.fillMaxWidth()) {
                        Text("${status.message} Toca para reintentar.", color = WallColors.Error)
                    }
                }
            }
            if (screen.noResults) {
                item(key = "no-results", contentType = "banner", span = StaggeredGridItemSpan.FullLine) {
                    NoResults(actions.onClearFilters)
                }
            }
            items(
                items = screen.visibleItems,
                key = { it.key },
                contentType = { if (it is WallItem.Confirmed) "post" else "pending" }
            ) { item ->
                val itemModifier = Modifier.animateItem()
                when (item) {
                    is WallItem.Confirmed -> ConfirmedPostCard(
                        item = item,
                        visibility = visibilityLabel(item.post, wall.userId, wall.recipientNames),
                        isMine = item.post.authorId == wall.userId,
                        onOpenDetail = actions.onOpenDetail,
                        onOpenComments = actions.onOpenComments,
                        modifier = itemModifier
                    )
                    is WallItem.Pending -> PendingPostCard(item, itemModifier)
                }
            }
        }

        if (firstKey != null && firstKey != seenTopKey && !atTop) {
            NewPostsPill(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                onClick = { scope.launch { gridState.animateScrollToItem(0) } }
            )
        }
    }
}

@Composable
private fun NewPostsPill(modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MyPrimaryColor,
        contentColor = MyPrimaryForegroundColor,
        shadowElevation = 4.dp
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.outline_arrow_circle_up_24), contentDescription = null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Nuevos anuncios", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun NoResults(onClear: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Sin resultados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = WallColors.Text)
        Text("Ningún anuncio coincide con la búsqueda y los filtros.", color = WallColors.Muted)
        TextButton(onClick = onClear) { Text("Limpiar búsqueda y filtros") }
    }
}

/**
 * Búsqueda y filtros locales (texto, tipo y curso). Vive dentro de la lista para
 * desplazarse con ella y no restar alto en pantallas pequeñas o en horizontal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WallFiltersHeader(
    filters: WallFilters,
    courseOptions: List<CourseOption>,
    resultCount: Int,
    actions: WallActions
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = filters.query,
            onValueChange = actions.onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Buscar anuncios o cursos") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (filters.query.isNotEmpty()) {
                    IconButton(onClick = { actions.onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Limpiar búsqueda")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MySurfaceColor,
                unfocusedContainerColor = MySurfaceColor,
                focusedTextColor = WallColors.Text,
                unfocusedTextColor = WallColors.Text,
                focusedBorderColor = MyPrimaryColor,
                unfocusedBorderColor = MyBorderColor,
                focusedLeadingIconColor = MyPrimaryColor,
                unfocusedLeadingIconColor = WallColors.Muted,
                focusedPlaceholderColor = WallColors.Muted,
                unfocusedPlaceholderColor = WallColors.Muted,
                cursorColor = MyPrimaryColor
            )
        )

        val options = VisibilityFilter.entries
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = filters.visibility == option,
                    onClick = { actions.onVisibilityChange(option) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MySecondaryColor,
                        activeContentColor = MyPrimaryColor,
                        activeBorderColor = MyPrimaryColor,
                        inactiveContainerColor = MySurfaceColor,
                        inactiveContentColor = WallColors.Text,
                        inactiveBorderColor = MyBorderColor
                    ),
                    label = {
                        Text(
                            when (option) {
                                VisibilityFilter.ALL -> "Todos"
                                VisibilityFilter.PUBLIC -> "Públicos"
                                VisibilityFilter.PRIVATE -> "Privados"
                            },
                            maxLines = 1
                        )
                    }
                )
            }
        }

        // Chips de curso solo si hay más de uno; LazyRow para muchos cursos.
        if (courseOptions.size > 1) {
            val chipColors = FilterChipDefaults.filterChipColors(
                containerColor = MySurfaceColor,
                labelColor = WallColors.Text,
                selectedContainerColor = MySecondaryColor,
                selectedLabelColor = MyPrimaryColor
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "all-courses") {
                    FilterChip(
                        selected = filters.courseCatalogId == null,
                        onClick = { actions.onCourseSelected(null) },
                        label = { Text("Todos los cursos") },
                        colors = chipColors
                    )
                }
                items(courseOptions, key = { it.courseCatalogId }) { course ->
                    FilterChip(
                        selected = filters.courseCatalogId == course.courseCatalogId,
                        onClick = {
                            actions.onCourseSelected(
                                course.courseCatalogId.takeIf { it != filters.courseCatalogId }
                            )
                        },
                        label = { Text(course.label) },
                        colors = chipColors
                    )
                }
            }
        }

        if (filters.isActive) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$resultCount resultado${if (resultCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelLarge,
                    color = WallColors.Muted,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = actions.onClearFilters) { Text("Limpiar filtros") }
            }
        }
    }
}
