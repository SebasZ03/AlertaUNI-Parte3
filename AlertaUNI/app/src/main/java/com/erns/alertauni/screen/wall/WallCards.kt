package com.erns.alertauni.screen.wall

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erns.alertauni.R
import com.erns.alertauni.data.local.PendingState
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.ui.theme.MyBorderColor
import com.erns.alertauni.ui.theme.MyMutedColor
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MySurfaceColor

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
fun CourseChip(code: String, name: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = code,
            color = MyMutedForegroundColor,
            fontSize = 13.sp,
            modifier = Modifier
                .background(MyMutedColor, RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )
        if (!name.isNullOrBlank()) {
            Text(
                text = name,
                color = MyMutedForegroundColor,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }
}

@Composable
fun VisibilityRow(isPrivate: Boolean, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            imageVector = if (isPrivate) Icons.Outlined.Lock else Icons.Outlined.Notifications,
            contentDescription = null,
            tint = if (isPrivate) Color(0xFFB45309) else MyMutedForegroundColor
        )
        Text(label, fontSize = 13.sp, color = if (isPrivate) Color(0xFFB45309) else MyMutedForegroundColor)
    }
}

@Composable
fun ConfirmedPostCard(
    item: WallItem.Confirmed,
    visibility: String,
    onOpenDetail: (Long) -> Unit,
    onOpenComments: (Long) -> Unit
) {
    val post = item.post
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .clickable { onOpenDetail(post.id) },
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        colors = CardDefaults.cardColors(containerColor = MySurfaceColor)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { CourseChip(post.courseCode, post.courseName) }
                Text(WallFormat.date(item.publishedAt), fontSize = 13.sp, color = MyMutedForegroundColor)
            }
            VisibilityRow(post.isPrivate, visibility)
            Text(post.title, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(post.content, fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.fillMaxWidth().height(1.dp).background(MyBorderColor))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = post.authorName?.takeIf { it.isNotBlank() } ?: "Docente del curso",
                    color = MyMutedForegroundColor,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                CommentsButton(post, onOpenComments)
            }
        }
    }
}

@Composable
fun CommentsButton(post: PostEntity, onOpenComments: (Long) -> Unit) {
    if (!post.allowComments && post.countComments == 0) {
        Text("Comentarios desactivados", fontSize = 13.sp, color = MyMutedForegroundColor)
        return
    }
    TextButton(onClick = { onOpenComments(post.id) }) {
        Icon(
            painter = painterResource(id = R.drawable.outline_chat_bubble_outline_24),
            contentDescription = null,
            tint = MyPrimaryColor
        )
        Text(
            text = " ${post.countComments} " + if (post.countComments == 1) "comentario" else "comentarios",
            color = MyPrimaryColor,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Pendiente local: nunca se presenta como publicado ni ofrece comentarios. */
@Composable
fun PendingPostCard(item: WallItem.Pending) {
    val pending = item.pending
    val (label, color) = when (item.state) {
        PendingState.DRAFT_SENDING -> "Enviando…" to MyPrimaryColor
        PendingState.WAITING_NETWORK -> "Pendiente: se enviará al recuperar conexión" to Color(0xFFB45309)
        PendingState.FAILED -> "No se pudo enviar" to Color(0xFFB91C1C)
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MyMutedColor)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { CourseChip(pending.courseCode, null) }
                Text(label, fontSize = 13.sp, color = color, fontWeight = FontWeight.Bold)
            }
            Text(pending.title, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text(pending.content, fontSize = 15.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(
                "Creado en este dispositivo: ${WallFormat.date(item.localCreatedAt)} (aún no publicado)",
                fontSize = 12.sp,
                color = MyMutedForegroundColor
            )
        }
    }
}
