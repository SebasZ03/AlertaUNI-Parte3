package com.erns.alertauni.screen.contact

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.erns.alertauni.screen.common.*
import com.erns.alertauni.screen.course.CourseViewModel
import com.erns.alertauni.screen.wall.WallColors
import com.erns.alertauni.ui.theme.MySurfaceColor

@Composable
fun StudentContactScreen(viewModel: CourseViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsState()
    val contacts = remember(state.courses) { state.courses.groupBy { it.email } }
    Column(Modifier.fillMaxSize().background(WallColors.Background)) {
        AppTopBar("Contactos", "Docentes de mis cursos")
        when (val status = state.status) {
            CourseViewModel.CoursesStatus.Loading -> LoadingState("Cargando contactos…")
            is CourseViewModel.CoursesStatus.Error -> MessageState(
                "Contactos no disponibles", status.message, actionLabel = "Reintentar", onAction = viewModel::retry
            )
            CourseViewModel.CoursesStatus.Ready -> if (contacts.isEmpty()) {
                MessageState("Sin contactos", "Aquí aparecerán los docentes cuando tengas cursos registrados.")
            } else LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(contacts.keys.toList(), key = { it }) { email ->
                    val courses = contacts.getValue(email)
                    val teacher = courses.first()
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MySurfaceColor)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(teacher.firstname + " " + teacher.surname, fontWeight = FontWeight.Bold)
                            androidx.compose.foundation.text.selection.SelectionContainer {
                                Text(email, color = WallColors.Muted, style = MaterialTheme.typography.bodyMedium)
                            }
                            HorizontalDivider()
                            courses.forEach { Text(it.courseName, style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
        }
    }
}
