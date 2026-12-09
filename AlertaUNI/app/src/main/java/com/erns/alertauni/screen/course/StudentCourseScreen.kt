package com.erns.alertauni.screen.course

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.screen.common.LoadingState
import com.erns.alertauni.screen.common.MessageState
import com.erns.alertauni.screen.common.SearchBoxComponent
import com.erns.alertauni.ui.theme.MyMutedColor
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MySecondaryColor
import com.erns.alertauni.ui.theme.MySurfaceColor

/**
 * Cursos registrados del estudiante (o asignados al docente).
 *
 * La matrícula es administrativa (`service-course-enroll` responde ENROLLMENT_ADMIN_ONLY):
 * el antiguo diálogo de búsqueda/inscripción por código de clase ([AddCourseDialog]) queda
 * desactivado y no se muestra. No corresponde al módulo de muros y cursos.
 */
@Composable
fun StudentCourseScreen(viewModel: CourseViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    val title = if (state.isProfessor) "Cursos asignados" else "Mis cursos"

    Column(Modifier.fillMaxSize().background(MySecondaryColor)) {
        SearchBoxComponent(state.userName, title)
        when (val status = state.status) {
            CourseViewModel.CoursesStatus.Loading -> LoadingState()
            is CourseViewModel.CoursesStatus.Error -> MessageState(
                title = "Error de carga",
                message = status.message,
                actionLabel = "Reintentar",
                onAction = viewModel::retry
            )
            CourseViewModel.CoursesStatus.Ready -> if (state.isEmpty) {
                MessageState(
                    title = "Sin cursos",
                    message = if (state.isProfessor) "No tienes cursos asignados este semestre."
                    else "Aún no estás matriculado en ningún curso. La matrícula la registra la administración."
                )
            } else {
                LazyColumn {
                    items(state.courses, key = { it.course_catalog_id }) { course ->
                        CourseCard(course, showProfessor = !state.isProfessor)
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseCard(course: StudentEnrollment, showProfessor: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MySurfaceColor)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = course.courseCode,
                    color = MyMutedForegroundColor,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .background(MyMutedColor, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Text(
                    text = "Semestre ${course.semester}",
                    color = MyMutedForegroundColor,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
            Text(course.courseName, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(
                "Tipo ${course.courseType} · Grupo ${course.groupType}",
                color = MyMutedForegroundColor, fontSize = 15.sp
            )
            if (showProfessor) {
                Text(
                    "Docente: ${course.firstname} ${course.surname}",
                    color = MyMutedForegroundColor, fontSize = 15.sp
                )
                Text(course.email, color = MyMutedForegroundColor, fontSize = 14.sp)
            }
        }
    }
}
