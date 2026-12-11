package com.erns.alertauni.screen.wall

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.erns.alertauni.data.local.LocalPendingPost
import com.erns.alertauni.data.local.PendingState
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.screen.post.WallActions
import com.erns.alertauni.screen.post.WallContent
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Previsualizaciones para revisar disposición en distintos tamaños en Android Studio
 * (teléfono pequeño, horizontal, tableta y fuente grande). Solo datos de ejemplo.
 */
private const val ME = "11111111-1111-1111-1111-111111111111"
private const val STUDENT = "22222222-2222-2222-2222-222222222222"

private fun samplePost(id: Long, hoursAgo: Long, title: String, content: String, course: String, private: Boolean = false, comments: Int = 0) =
    PostEntity(
        id = id, authorName = "María Quispe", authorType = 1, courseCode = course, courseName = "Curso $course",
        title = title, content = content, allowComments = true, countComments = comments, isPrivate = private,
        date = Instant.now().minus(hoursAgo, ChronoUnit.HOURS).toString(),
        receiverPrivate = if (private) STUDENT else null, requestId = "r$id", courseCatalogId = course, authorId = ME
    )

private fun sampleScreen(isProfessor: Boolean = true): WallScreenState {
    val items = WallMerger.buildItems(
        listOf(
            samplePost(1, 1, "Cambio de aula para el examen parcial", "El examen será en el aula 304 del pabellón B. Lleguen 10 minutos antes con su DNI.", "IDNP", comments = 3),
            samplePost(2, 26, "Entrega del laboratorio 4", "Suban el informe en PDF antes del viernes a las 23:59.", "IDNP"),
            samplePost(3, 30, "Revisión de tu nota", "Pasa por la oficina el lunes para revisar tu evaluación.", "BD2", private = true),
            samplePost(4, 200, "Bienvenida al curso", "Lean el sílabo y revisen el cronograma.", "BD2", comments = 12)
        ),
        listOf(
            LocalPendingPost("p1", ME, "IDNP", "IDNP", "Recordatorio de exposición", "Grupos 1 a 4 exponen mañana.", false, null,
                Instant.now().toString(), PendingState.WAITING_NETWORK)
        )
    )
    val wall = WallUiState(
        userId = ME, userName = "María Quispe", isProfessor = isProfessor, status = WallStatus.Ready,
        items = items, live = LiveStatus.LIVE, recipientNames = mapOf(STUDENT to "Ana Pérez")
    )
    return WallScreenState(wall, WallFilters(), items, WallFilter.courseOptions(items))
}

private val noActions = WallActions({}, {}, {}, {}, {}, {}, {})

@Preview(name = "Teléfono pequeño", widthDp = 320, heightDp = 640, showBackground = true)
@Preview(name = "Teléfono", device = "id:pixel_7", showBackground = true)
@Preview(name = "Horizontal", device = "spec:width=891dp,height=411dp,orientation=landscape", showBackground = true)
@Preview(name = "Tableta", device = "id:pixel_tablet", showBackground = true)
@Preview(name = "Fuente grande", device = "id:pixel_7", fontScale = 1.5f, showBackground = true)
@Composable
private fun WallPreview() = WallContent(sampleScreen(), noActions)

@Preview(name = "Estudiante · sin resultados", device = "id:pixel_7", showBackground = true)
@Composable
private fun WallNoResultsPreview() {
    val base = sampleScreen(isProfessor = false)
    WallContent(base.copy(filters = WallFilters(query = "xyz"), visibleItems = emptyList()), noActions)
}
