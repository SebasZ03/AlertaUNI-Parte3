package com.erns.alertauni.screen.post

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.erns.alertauni.screen.common.LoadingState
import com.erns.alertauni.screen.common.MessageState
import com.erns.alertauni.screen.common.SearchBoxComponent
import com.erns.alertauni.screen.wall.ConfirmedPostCard
import com.erns.alertauni.screen.wall.LiveStatus
import com.erns.alertauni.screen.wall.PendingPostCard
import com.erns.alertauni.screen.wall.WallItem
import com.erns.alertauni.screen.wall.WallStatus
import com.erns.alertauni.screen.wall.WallUiState
import com.erns.alertauni.screen.wall.WallViewModel
import com.erns.alertauni.screen.wall.visibilityLabel
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MySecondaryColor
import kotlinx.coroutines.launch

/**
 * Muro de anuncios de docente y estudiante.
 *
 * El estado del muro viene de [WallViewModel]; [PostViewModel] conserva la creación de
 * anuncios (módulo del integrante 1).
 */
@Composable
fun PostScreen(
    onOpenDetail: (Long) -> Unit,
    onOpenComments: (Long) -> Unit,
    snackbarHostState: SnackbarHostState,
    onFabActionReady: (() -> Unit) -> Unit
) {
    val wallViewModel: WallViewModel = hiltViewModel()
    val postViewModel: PostViewModel = hiltViewModel()
    val wall by wallViewModel.uiState.collectAsState()
    val catalogCourses by postViewModel.catalogCourses.collectAsState()
    val scope = rememberCoroutineScope()
    val showAddDialog = remember { mutableStateOf(false) }

    val onClickFloatingActionButton: () -> Unit = {
        if (catalogCourses.isNotEmpty()) {
            showAddDialog.value = true
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Debes tener al menos un curso asignado para crear un anuncio.")
            }
        }
    }

    // SideEffect: tras cada composición exitosa, publica la acción vigente del FAB en el
    // Scaffold externo (receptor estable fuera de este composable). No hace red ni
    // escrituras: solo sincroniza una referencia, y no se ejecuta si la composición se descarta.
    SideEffect { onFabActionReady(onClickFloatingActionButton) }

    if (showAddDialog.value && catalogCourses.isNotEmpty()) {
        AddPostDialog(
            onDismiss = { showAddDialog.value = false },
            onClickNewPost = { courseCatalogId, _, _, titlePost, contentPost ->
                showAddDialog.value = false
                postViewModel.sendPost(courseCatalogId, titlePost, contentPost)
            },
            catalogCourses = catalogCourses
        )
    }

    WallContent(
        state = wall,
        onRetry = wallViewModel::retry,
        onOpenDetail = onOpenDetail,
        onOpenComments = onOpenComments
    )
}

@Composable
fun WallContent(
    state: WallUiState,
    onRetry: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenComments: (Long) -> Unit
) {
    Column(Modifier.fillMaxSize().background(MySecondaryColor)) {
        SearchBoxComponent(state.userName, if (state.isProfessor) "Anuncios de mis cursos" else "Anuncios")
        LiveBanner(state.live)
        val status = state.status
        when {
            state.items.isEmpty() && status is WallStatus.Loading -> LoadingState()
            state.items.isEmpty() && status is WallStatus.Error -> MessageState(
                title = "Error de carga",
                message = status.message,
                actionLabel = "Reintentar",
                onAction = onRetry
            )
            state.isEmpty -> MessageState(
                title = "Sin anuncios",
                message = if (state.isProfessor) "Aún no hay anuncios en tus cursos. Usa + para publicar."
                else "Aún no hay anuncios en tus cursos. Aparecerán aquí automáticamente."
            )
            else -> {
                if (status is WallStatus.Error) {
                    TextButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
                        Text("${status.message} Toca para reintentar.", color = Color(0xFFB91C1C))
                    }
                }
                WallList(state, onOpenDetail, onOpenComments)
            }
        }
    }
}

@Composable
private fun WallList(
    state: WallUiState,
    onOpenDetail: (Long) -> Unit,
    onOpenComments: (Long) -> Unit
) {
    val listState = rememberLazyListState()
    val firstKey = state.items.firstOrNull()?.key
    // LaunchedEffect con clave = primer elemento: solo se relanza cuando llega un anuncio
    // más reciente arriba (no en cada recomposición) y, si el usuario ya estaba al inicio,
    // lo desplaza para que lo vea. No consulta red.
    LaunchedEffect(firstKey) {
        if (firstKey != null && listState.firstVisibleItemIndex <= 1) listState.animateScrollToItem(0)
    }
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        items(state.items, key = { it.key }) { item ->
            when (item) {
                is WallItem.Confirmed -> ConfirmedPostCard(
                    item = item,
                    visibility = visibilityLabel(item.post, state.userId, state.recipientNames),
                    onOpenDetail = onOpenDetail,
                    onOpenComments = onOpenComments
                )
                is WallItem.Pending -> PendingPostCard(item)
            }
        }
    }
}

@Composable
private fun LiveBanner(live: LiveStatus) {
    val text = when (live) {
        LiveStatus.CONNECTING -> "Conectando actualización automática…"
        LiveStatus.LIVE -> "● Actualización automática activa"
        LiveStatus.OFFLINE -> "Sin conexión en vivo: se sincronizará al reconectar"
    }
    Text(
        text = text,
        fontSize = 12.sp,
        color = if (live == LiveStatus.LIVE) Color(0xFF15803D) else MyMutedForegroundColor,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
    )
}
