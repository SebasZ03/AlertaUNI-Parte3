package com.erns.alertauni.screen.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.erns.alertauni.screen.common.LoadingState
import com.erns.alertauni.screen.common.MessageState
import com.erns.alertauni.screen.wall.CommentsButton
import com.erns.alertauni.screen.wall.CourseChip
import com.erns.alertauni.screen.wall.VisibilityRow
import com.erns.alertauni.screen.wall.WallFormat
import com.erns.alertauni.screen.wall.WallMerger
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor
import com.erns.alertauni.ui.theme.MySecondaryColor
import com.erns.alertauni.ui.theme.MySurfaceColor

/** Detalle autorizado de un anuncio. La conversación se delega a la ruta del integrante 3. */
@Composable
fun PostDetailScreen(
    onBack: () -> Unit,
    onOpenComments: (Long) -> Unit,
    viewModel: PostDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    Column(Modifier.fillMaxSize().background(MySecondaryColor)) {
        Row(
            Modifier.fillMaxWidth().background(MyPrimaryColor).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver", tint = MyPrimaryForegroundColor)
            }
            Text("Anuncio", color = MyPrimaryForegroundColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        when (val s = state) {
            PostDetailViewModel.DetailState.Loading -> LoadingState()
            PostDetailViewModel.DetailState.InvalidId -> MessageState(
                "Enlace no válido", "El identificador del anuncio no es válido.", actionLabel = "Volver", onAction = onBack
            )
            PostDetailViewModel.DetailState.NotAvailable -> MessageState(
                "Anuncio no disponible",
                "No existe o no tienes acceso a él (por ejemplo, un anuncio privado dirigido a otra persona).",
                actionLabel = "Volver",
                onAction = onBack
            )
            is PostDetailViewModel.DetailState.Error -> MessageState(
                "Error de carga", s.message, actionLabel = "Reintentar", onAction = viewModel::load
            )
            is PostDetailViewModel.DetailState.Found -> {
                val post = s.post
                val visibility = when {
                    !post.isPrivate -> "Público · todo el curso"
                    s.isForMe -> "Privado · dirigido a ti"
                    s.isMine -> "Privado · enviado a un estudiante"
                    else -> "Privado"
                }
                Card(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MySurfaceColor)
                ) {
                    Column(
                        Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CourseChip(post.courseCode, post.courseName)
                        VisibilityRow(post.isPrivate, visibility)
                        Text(post.title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Publicado por ${post.authorName?.takeIf { it.isNotBlank() } ?: "el docente"} · " +
                                WallFormat.date(WallMerger.publishedInstant(post)),
                            fontSize = 13.sp,
                            color = MyMutedForegroundColor
                        )
                        Text(post.content, fontSize = 16.sp)
                        CommentsButton(post, onOpenComments)
                    }
                }
            }
        }
    }
}
