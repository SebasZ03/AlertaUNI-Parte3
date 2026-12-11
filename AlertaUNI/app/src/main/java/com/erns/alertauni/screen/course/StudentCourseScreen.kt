package com.erns.alertauni.screen.course

import com.erns.alertauni.screen.wall.courseLabel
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.screen.common.AppTopBar
import com.erns.alertauni.screen.common.LoadingState
import com.erns.alertauni.screen.common.MessageState
import com.erns.alertauni.screen.wall.CourseChip
import com.erns.alertauni.screen.wall.WallColors
import com.erns.alertauni.ui.theme.MyBorderColor
import com.erns.alertauni.ui.theme.MySurfaceColor

@Composable
fun StudentCourseScreen(onWall: (String) -> Unit, viewModel: CourseViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    val panel by viewModel.enrollment.collectAsState()
    panel?.let { EnrollmentDialog(it, viewModel, onWall) }
    val count = state.courses.size

    Column(Modifier.fillMaxSize().background(WallColors.Background)) {
        AppTopBar(
            title = if (state.isProfessor) "Cursos asignados" else "Mis cursos",
            subtitle = if (state.status == CourseViewModel.CoursesStatus.Ready && count > 0)
                "$count curso${if (count == 1) "" else "s"} · ${state.courses.first().semester}" else null
        )
        if (!state.isProfessor && state.status == CourseViewModel.CoursesStatus.Ready) {
            androidx.compose.material3.Button(
                onClick = { viewModel.openEnrollment() },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            ) { Text("Matricularme en un curso") }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (val status = state.status) {
                CourseViewModel.CoursesStatus.Loading -> LoadingState("Cargando cursos…")
                is CourseViewModel.CoursesStatus.Error -> MessageState(
                    title = "No se pudieron cargar los cursos",
                    message = status.message,
                    actionLabel = "Reintentar",
                    onAction = viewModel::retry
                )
                CourseViewModel.CoursesStatus.Ready -> if (state.isEmpty) {
                    MessageState(
                        title = "Sin cursos",
                        message = if (state.isProfessor) "No tienes cursos asignados este semestre."
                        else "Aún no estás matriculado en ningún curso. Usa el código o QR del docente."
                    )
                } else {
                    // Una columna en teléfonos; dos o más en horizontal o tabletas.
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Adaptive(minSize = 300.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalItemSpacing = 10.dp,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.courses, key = { it.course_catalog_id }, contentType = { "course" }) { course ->
                            CourseCard(course, showProfessor = !state.isProfessor) { viewModel.openEnrollment(course) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseCard(course: StudentEnrollment, showProfessor: Boolean, manage: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MySurfaceColor, contentColor = WallColors.Text)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CourseChip(courseLabel(course.courseName, course.courseCode))
                Spacer(Modifier.width(8.dp))
                Text(
                    "${course.courseCode} · Grupo ${course.groupType} · ${course.courseType}",
                    style = MaterialTheme.typography.labelMedium,
                    color = WallColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                course.courseName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (showProfessor) {
                HorizontalDivider(color = MyBorderColor)
                Text(
                    "Docente: ${course.firstname} ${course.surname}",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    course.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = WallColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                androidx.compose.material3.OutlinedButton(onClick = manage) { Text("Inscripciones y QR") }
                Text("Semestre ${course.semester}", style = MaterialTheme.typography.bodySmall, color = WallColors.Muted)
            }
        }
    }
}
