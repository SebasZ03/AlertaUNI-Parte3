package com.erns.alertauni.screen.detail

import com.erns.alertauni.screen.wall.courseLabel
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.erns.alertauni.R
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.screen.common.AppTopBar
import com.erns.alertauni.screen.common.LoadingState
import com.erns.alertauni.screen.common.MessageState
import com.erns.alertauni.screen.wall.CourseChip
import com.erns.alertauni.screen.wall.VisibilityIcon
import com.erns.alertauni.screen.wall.WallColors
import com.erns.alertauni.screen.wall.WallFormat
import com.erns.alertauni.screen.wall.WallMerger
import com.erns.alertauni.ui.theme.MyBorderColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor
import com.erns.alertauni.ui.theme.MySurfaceColor

/** Detalle autorizado de un anuncio. La conversación se delega a la ruta del integrante 3. */
@Composable
fun PostDetailScreen(
    onBack: () -> Unit,
    onOpenComments: (Long) -> Unit,
    viewModel: PostDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    Column(Modifier.fillMaxSize().background(WallColors.Background)) {
        AppTopBar(
            title = "Anuncio",
            subtitle = (state as? PostDetailViewModel.DetailState.Found)?.post?.let { courseLabel(it.courseName, it.courseCode) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
            }
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val s = state) {
                PostDetailViewModel.DetailState.Loading -> LoadingState("Cargando anuncio…")
                PostDetailViewModel.DetailState.InvalidId -> MessageState(
                    "Enlace no válido", "El identificador del anuncio no es válido.",
                    actionLabel = "Volver", onAction = onBack
                )
                PostDetailViewModel.DetailState.NotAvailable -> MessageState(
                    "Anuncio no disponible",
                    "No existe o no tienes acceso a él (por ejemplo, un anuncio privado dirigido a otra persona).",
                    actionLabel = "Volver",
                    onAction = onBack
                )
                is PostDetailViewModel.DetailState.Error -> MessageState(
                    "No se pudo cargar el anuncio", s.message, actionLabel = "Reintentar", onAction = viewModel::load
                )
                is PostDetailViewModel.DetailState.Found -> PostDetailContent(s, onOpenComments, viewModel::manage)
            }
        }
    }
}

/**
 * Contenido completo desplazable. En tabletas u horizontal se limita a 720 dp y se centra
 * para conservar una longitud de línea legible.
 */
@Composable
private fun PostDetailContent(state: PostDetailViewModel.DetailState.Found, onOpenComments: (Long) -> Unit, manage: (String) -> Unit) {
    val post = state.post
    val visibility = when {
        !post.isPrivate -> "Público · todo el curso"
        state.isForMe -> "Privado · dirigido a ti"
        state.isMine -> "Privado · para " + (post.recipientName ?: "un estudiante")
        else -> "Privado"
    }
    val date = remember(post.date) { WallFormat.fullDate(WallMerger.publishedInstant(post)) }
    Box(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Card(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MySurfaceColor, contentColor = WallColors.Text)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CourseChip(courseLabel(post.courseName, post.courseCode))
                    if (!post.courseName.isNullOrBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(post.courseName, style = MaterialTheme.typography.labelLarge, color = WallColors.Muted)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VisibilityIcon(post.isPrivate)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        visibility,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (post.isPrivate) WallColors.Private else WallColors.Muted
                    )
                }
                Text("Código de curso · " + post.courseCode, style = MaterialTheme.typography.bodySmall, color = WallColors.Muted)
                Text(post.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = (if (state.isMine) "Publicado por ti" else "Publicado por ${post.authorName?.takeIf { it.isNotBlank() } ?: "el docente"}") +
                        "\n" + date.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodySmall,
                    color = WallColors.Muted
                )
                HorizontalDivider(color = MyBorderColor)
                // El texto del anuncio se puede seleccionar y copiar (fechas, enlaces, aulas).
                SelectionContainer {
                    Text(post.content, style = MaterialTheme.typography.bodyLarge)
                }
                Spacer(Modifier.height(4.dp))
                CommentsAction(post, onOpenComments)
                if (state.isMine) {
                    val confirm = remember { androidx.compose.runtime.mutableStateOf(false) }
                    HorizontalDivider()
                    androidx.compose.material3.TextButton({
                        manage(if (post.allowComments) "close" else "open")
                    }) { Text(if (post.allowComments) "Desactivar comentarios" else "Activar comentarios") }
                    androidx.compose.material3.OutlinedButton({
                        if (post.archived) manage("restore") else confirm.value = true
                    }) { Text(if (post.archived) "Restaurar al muro" else "Archivar anuncio") }
                    if (confirm.value) androidx.compose.material3.AlertDialog(
                        onDismissRequest = { confirm.value = false },
                        title = { Text("¿Archivar anuncio?") },
                        text = { Text("Se moverá a tus archivados. Los estudiantes conservarán el acceso y los comentarios.") },
                        confirmButton = { Button({ confirm.value = false; manage("archive") }) { Text("Archivar") } },
                        dismissButton = { androidx.compose.material3.TextButton({ confirm.value = false }) { Text("Cancelar") } }
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentsAction(post: PostEntity, onOpenComments: (Long) -> Unit) {
    if (!post.allowComments && post.countComments == 0) {
        Text("Los comentarios están desactivados para este anuncio.", color = WallColors.Muted)
        return
    }
    Button(
        onClick = { onOpenComments(post.id) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MyPrimaryColor, contentColor = MyPrimaryForegroundColor)
    ) {
        Icon(painterResource(R.drawable.outline_chat_bubble_outline_24), contentDescription = null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            when (post.countComments) {
                0 -> "Ver comentarios"
                1 -> "Ver 1 comentario"
                else -> "Ver ${post.countComments} comentarios"
            },
            fontWeight = FontWeight.Bold
        )
    }
}
