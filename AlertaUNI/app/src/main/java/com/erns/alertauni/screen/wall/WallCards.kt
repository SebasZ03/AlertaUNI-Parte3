package com.erns.alertauni.screen.wall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.erns.alertauni.R
import com.erns.alertauni.data.local.PendingState
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.ui.theme.MyBorderColor
import com.erns.alertauni.ui.theme.MyForegroundColor
import com.erns.alertauni.ui.theme.MyMutedColor
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MySecondaryColor
import com.erns.alertauni.ui.theme.MySurfaceColor

/**
 * Colores del módulo. Se fija también el color del contenido: el tema usa color dinámico y
 * modo oscuro, y sin esto el texto saldría claro sobre las tarjetas blancas de la app.
 */
object WallColors {
    val Background = Color(0xFFF1F5F9)
    val Private = Color(0xFFB45309)
    val PrivateContainer = Color(0xFFFEF3C7)
    val Error = Color(0xFFB91C1C)
    val Live = Color(0xFF15803D)
    val Text = MyForegroundColor
    val Muted = MyMutedForegroundColor
}

/** Texto de visibilidad sin ambigüedad sobre quién recibe un privado. */
fun visibilityLabel(
    post: PostEntity,
    currentUserId: String?,
    recipientNames: Map<String, String>
): String {
    if (!post.isPrivate) return "Público · todo el curso"
    val receiver = post.receiverPrivate
    return when {
        receiver.isNullOrBlank() -> "Privado"
        receiver == currentUserId -> "Privado · dirigido a ti"
        else -> "Privado · para ${recipientNames[receiver] ?: "un estudiante del curso"}"
    }
}

@Composable
fun CourseChip(code: String, modifier: Modifier = Modifier) {
    Surface(color = MySecondaryColor, contentColor = MyPrimaryColor, shape = RoundedCornerShape(6.dp), modifier = modifier) {
        Text(
            text = code,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun VisibilityIcon(isPrivate: Boolean, modifier: Modifier = Modifier) {
    if (isPrivate) {
        Icon(Icons.Outlined.Lock, contentDescription = null, tint = WallColors.Private, modifier = modifier.size(16.dp))
    } else {
        Icon(painterResource(R.drawable.ic_wall_groups_24), contentDescription = null, tint = MyPrimaryColor, modifier = modifier.size(16.dp))
    }
}

/**
 * Tarjeta de anuncio confirmado. Altura según contenido (sin alto fijo), cabecera en una
 * sola fila que se recorta con elipsis en pantallas angostas y toda la tarjeta tocable.
 */
@Composable
fun ConfirmedPostCard(
    item: WallItem.Confirmed,
    visibility: String,
    isMine: Boolean,
    onOpenDetail: (Long) -> Unit,
    onOpenComments: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val post = item.post
    // La fecha formateada se recuerda por instante: no se reformatea en cada recomposición.
    val date = remember(item.publishedAt) { WallFormat.date(item.publishedAt) }
    Card(
        onClick = { onOpenDetail(post.id) },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MySurfaceColor, contentColor = WallColors.Text)
    ) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CourseChip(courseLabel(post.courseName, post.courseCode))
                Spacer(Modifier.width(8.dp))
                VisibilityIcon(post.isPrivate)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = visibility,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (post.isPrivate) WallColors.Private else WallColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(date, style = MaterialTheme.typography.labelMedium, color = WallColors.Muted, maxLines = 1)
            }
            Text(
                post.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                post.content,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        isMine -> "Publicado por ti"
                        else -> post.authorName?.takeIf { it.isNotBlank() } ?: "Docente del curso"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = WallColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                CommentsPill(post, onOpenComments)
            }
        }
    }
}

/** Acceso a la conversación (integrante 3). Área táctil de 48 dp mínimo. */
@Composable
fun CommentsPill(post: PostEntity, onOpenComments: (Long) -> Unit) {
    val count = post.countComments
    val label = if (count == 1) "1 comentario" else "$count comentarios"
    if (!post.allowComments && count == 0) {
        Text(
            "Sin comentarios",
            style = MaterialTheme.typography.labelMedium,
            color = WallColors.Muted,
            modifier = Modifier.heightIn(min = 48.dp).padding(vertical = 14.dp)
        )
        return
    }
    Surface(
        onClick = { onOpenComments(post.id) },
        color = Color.Transparent,
        contentColor = MyPrimaryColor,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics { contentDescription = "Ver $label" }
    ) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = MySecondaryColor, contentColor = MyPrimaryColor, shape = RoundedCornerShape(50)) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(painterResource(R.drawable.outline_chat_bubble_outline_24), null, Modifier.size(16.dp))
                    Text(count.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Pendiente local: nunca se presenta como publicado ni ofrece comentarios. */
@Composable
fun PendingPostCard(item: WallItem.Pending, modifier: Modifier = Modifier) {
    val pending = item.pending
    val (label, color) = when (item.state) {
        PendingState.DRAFT_SENDING -> "Enviando…" to MyPrimaryColor
        PendingState.WAITING_NETWORK -> "Esperando conexión" to WallColors.Private
        PendingState.FAILED -> "No se pudo enviar" to WallColors.Error
    }
    val date = remember(item.localCreatedAt) { WallFormat.date(item.localCreatedAt) }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MyBorderColor),
        colors = CardDefaults.cardColors(containerColor = MyMutedColor, contentColor = WallColors.Text)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CourseChip(pending.courseCode)
                Spacer(Modifier.weight(1f))
                Text(label, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
            }
            Text(pending.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(pending.content, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(
                "Creado en este dispositivo · $date · aún no publicado",
                style = MaterialTheme.typography.bodySmall,
                color = WallColors.Muted
            )
        }
    }
}
