package com.erns.alertauni.screen.post

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.erns.alertauni.data.local.PostDraftEntity
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.StudentEntity
import com.erns.alertauni.ui.theme.MyBorderColor
import com.erns.alertauni.ui.theme.MyMutedForegroundColor
import com.erns.alertauni.ui.theme.MyPrimaryColor
import com.erns.alertauni.ui.theme.MyPrimaryForegroundColor
import com.erns.alertauni.ui.theme.MySecondaryColor
import com.erns.alertauni.ui.theme.MySelectedColor
import com.erns.alertauni.ui.theme.MySurfaceColor


@Composable
fun AddPostDialog(
    onDismiss: () -> Unit,
    // courseCatalogId, title, content, isPrivate, receiverPrivate, allowComments
    onClickNewPost: (String, String, String, Boolean, String?, Boolean) -> Unit,
    catalogCourses: List<CatalogCourseEntity>,
    students: List<StudentEntity>,
    onCourseSelected: (String) -> Unit,
    draft: PostDraftEntity?,
    onDraftChanged: (
        String, String, String, Boolean, String?, Boolean
    ) -> Unit
    ) {
    val courseCatalogSelected = remember { mutableStateOf<CatalogCourseEntity?>(null) }
    val titlePost = remember { mutableStateOf("") }
    val contentPost = remember { mutableStateOf("") }
    val maxTitle = 200
    val maxContent = 20000
    val allowComments = remember { mutableStateOf(true) }
    val isPrivate = remember { mutableStateOf(false) }
    val restoredDraftOwner = remember { mutableStateOf<String?>(null) }

    val studentSelected = remember {
        mutableStateOf<StudentEntity?>(null)
    }

    val expandedStudents = remember {
        mutableStateOf(false)
    }

    fun notifyDraftChanged() {
        onDraftChanged(
            courseCatalogSelected.value?.id ?: "",
            titlePost.value,
            contentPost.value,
            isPrivate.value,
            if (isPrivate.value) {
                studentSelected.value?.student_id
            } else {
                null
            },
            allowComments.value
        )
    }

    val onClickSelectCourse: (CatalogCourseEntity) -> Unit = { catalog ->

        courseCatalogSelected.value = catalog

        // Limpiar el destinatario anterior.
        studentSelected.value = null

        // Consultar estudiantes del nuevo curso.
        onCourseSelected(catalog.id)

        notifyDraftChanged()
    }

    LaunchedEffect(draft, catalogCourses) {

        if (
            draft != null &&
            restoredDraftOwner.value != draft.ownerUserId &&
            (catalogCourses.isNotEmpty() || draft.courseCatalogId.isBlank())
        ) {
            titlePost.value = draft.title
            contentPost.value = draft.content
            isPrivate.value = draft.isPrivate
            allowComments.value = draft.allowComments

            courseCatalogSelected.value =
                catalogCourses.firstOrNull {
                    it.id == draft.courseCatalogId
                }

            courseCatalogSelected.value?.let {
                onCourseSelected(it.id)
            }

            restoredDraftOwner.value = draft.ownerUserId
        }
    }

    LaunchedEffect(draft?.receiverPrivate, students) {

        val receiverId = draft?.receiverPrivate

        if (!receiverId.isNullOrBlank()) {
            studentSelected.value =
                students.firstOrNull {
                    it.student_id == receiverId
                }
        }
    }

    // Validación de Publicación
    val selectedCourse = courseCatalogSelected.value
    val selectedStudent = studentSelected.value

    val canPublish =
        selectedCourse != null &&
                titlePost.value.isNotBlank() &&
                contentPost.value.isNotBlank() &&
                titlePost.value.length <= 200 &&
                contentPost.value.length <= 20000 &&
                (!isPrivate.value || selectedStudent != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MySurfaceColor,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Nuevo Anuncio",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = MyPrimaryColor
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar",
                        tint = MyMutedForegroundColor
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Publico o Privado
                Text(
                    text = "Tipo de publicación",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = MyMutedForegroundColor
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isPrivate.value,
                        onClick = {
                            isPrivate.value = false
                            studentSelected.value = null
                            notifyDraftChanged()
                        },
                        label = { Text("Público") }
                    )

                    FilterChip(
                        selected = isPrivate.value,
                        onClick = {
                            isPrivate.value = true
                            notifyDraftChanged()
                        },
                        label = { Text("Privado") }
                    )
                }
                // Título del anuncio
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Curso",//"Curso: " + if (courseCatalogSelected.value != null) courseCatalogSelected.value!!.courseName else "",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MyMutedForegroundColor,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    SelectorListaCurso(
                        catalogCourses,
                        courseCatalogSelected.value?.courseName ?: "",
                        onClickSelectCourse
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (isPrivate.value) {

                        Text(
                            text = "Destinatario",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = MyMutedForegroundColor
                        )

                        val selectedCourseId = courseCatalogSelected.value?.id

                        val studentsOfSelectedCourse = students.filter {
                            it.course_catalog_id == selectedCourseId
                        }

                        Box(modifier = Modifier.fillMaxWidth()) {

                            OutlinedTextField(
                                value = studentSelected.value?.let {
                                    "${it.firstname} ${it.surname}"
                                } ?: "",
                                onValueChange = {},
                                readOnly = true,
                                enabled = selectedCourseId != null,
                                placeholder = {
                                    Text("Selecciona un estudiante")
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = {
                                            expandedStudents.value = !expandedStudents.value
                                        },
                                        enabled = selectedCourseId != null
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = "Seleccionar estudiante"
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            DropdownMenu(
                                expanded = expandedStudents.value,
                                onDismissRequest = {
                                    expandedStudents.value = false
                                },
                                modifier = Modifier.fillMaxWidth(0.9f)
                            ) {
                                studentsOfSelectedCourse.forEach { student ->

                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "${student.firstname} ${student.surname}"
                                            )
                                        },
                                        onClick = {
                                            studentSelected.value = student
                                            expandedStudents.value = false
                                            notifyDraftChanged()
                                        }
                                    )
                                }

                                if (studentsOfSelectedCourse.isEmpty()) {
                                    DropdownMenuItem(
                                        text = {
                                            Text("No hay estudiantes disponibles")
                                        },
                                        onClick = {
                                            expandedStudents.value = false
                                        },
                                        enabled = false
                                    )
                                }
                            }
                        }
                    }
                    /*
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                    ) {
                        items(catalogCourses.size) { index ->
                            val courseCatalog = catalogCourses[index]
                            Text(
                                text = courseCatalog.courseName,
                                fontSize = 16.sp,
                                color = MyPrimaryColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 1.dp)
                                    .background(if (courseCatalogSelected.value?.courseName == courseCatalog.courseName) MySelectedColor else MySecondaryColor)
                                    .padding(12.dp)
                                    .clickable {
                                        onClickSelectCourse(
                                            courseCatalog
                                        )
                                    }
                            )
                        }
                    }
                    */
                    Text(
                        text = "Título",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MyMutedForegroundColor,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    TextField(
                        value = titlePost.value,
                        onValueChange = { newValue ->
                            if (newValue.length <= maxTitle) {
                                titlePost.value = newValue
                                notifyDraftChanged()
                            }
                        },
                        placeholder = { Text("Ej: Nueva tarea disponible") },
                        modifier = Modifier.fillMaxWidth(),
                        // Aplicamos el shape directamente en el TextField, no en el background
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            // Parámetros correctos para Material 3
                            focusedContainerColor = MySecondaryColor,
                            unfocusedContainerColor = MySecondaryColor,
                            disabledContainerColor = MySecondaryColor,

                            // En Material 3, los bordes en un TextField se llaman "Indicator"
                            focusedIndicatorColor = MyPrimaryColor,
                            unfocusedIndicatorColor = MyBorderColor,

                            // Si usas OutlinedTextField serían otros nombres,
                            // pero para TextField (relleno) estos son los correctos.
                        ),
                        textStyle = LocalTextStyle.current.copy(fontSize = 16.sp)
                    )
                    Text(
                        text = "${titlePost.value.length}/$maxTitle",
                        fontSize = 12.sp,
                        color = MyMutedForegroundColor
                    )
                }

                // Contenido del anuncio
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Contenido",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MyMutedForegroundColor,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )

                    TextField(
                        value = contentPost.value,
//                        onValueChange = { contentPost.value = it },
                        onValueChange = { newValue ->
                            if (newValue.length <= maxContent) {
                                contentPost.value = newValue
                                notifyDraftChanged()
                            }
                        },
                        placeholder = { Text("Escribe el contenido del anuncio...") },
                        modifier = Modifier.fillMaxWidth(),
                        // Aplicamos el shape directamente en el TextField, no en el background
                        shape = RoundedCornerShape(8.dp),
                        singleLine = false,
                        maxLines = 5,
                        minLines = 5,
                        colors = TextFieldDefaults.colors(
                            // Parámetros correctos para Material 3
                            focusedContainerColor = MySecondaryColor,
                            unfocusedContainerColor = MySecondaryColor,
                            disabledContainerColor = MySecondaryColor,

                            // En Material 3, los bordes en un TextField se llaman "Indicator"
                            focusedIndicatorColor = MyPrimaryColor,
                            unfocusedIndicatorColor = MyBorderColor,

                            // Si usas OutlinedTextField serían otros nombres,
                            // pero para TextField (relleno) estos son los correctos.
                        ),
                        textStyle = LocalTextStyle.current.copy(fontSize = 16.sp)
                    )
                    Text(
                        text = "Caracteres ${contentPost.value.length}/$maxContent",
                        fontSize = 12.sp,
                        color = MyMutedForegroundColor
                    )
                }
                // Permitir Comentarios
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = allowComments.value,
                        onCheckedChange = {
                            allowComments.value = it
                            notifyDraftChanged()
                        }
                    )

                    Text(
                        text = "Permitir comentarios",
                        color = MyMutedForegroundColor,
                        fontSize = 14.sp
                    )
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MyPrimaryColor
                    )
                ) {
                    Text("Cancelar", fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = {
                        val course = courseCatalogSelected.value
                            ?: return@Button

                        onClickNewPost(
                            course.id,
                            titlePost.value.trim(),
                            contentPost.value.trim(),
                            isPrivate.value,
                            if (isPrivate.value) {
                                studentSelected.value?.student_id
                            } else {
                                null
                            },
                            allowComments.value
                        )
                    },
                    enabled = canPublish,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MyPrimaryColor
                    ),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "Publicar",
                        fontWeight = FontWeight.SemiBold,
                        color = MyPrimaryForegroundColor
                    )
                }
            }
        },
        dismissButton = {}
    )
}

@Composable
fun SelectorListaCurso(
//    opciones: List<String>,
    catalogCourses: List<CatalogCourseEntity>,
    opcionSeleccionada: String,
    onOpcionSeleccionada: (CatalogCourseEntity) -> Unit
) {
    var expandido = remember { mutableStateOf(false) }
    var tamañoTextField = remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }
    val densidad = LocalDensity.current
    val anchoExactoDp = with(densidad) { tamañoTextField.value.width.toDp() }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = opcionSeleccionada,
            onValueChange = {},
            readOnly = true, // Evita que el usuario escriba
            label = { Text("Selecciona una opción") },
            trailingIcon = {
                IconButton(onClick = { expandido.value = !expandido.value }) {
                    Icon(
                        imageVector = if (expandido.value) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = "Desplegar menú"
                    )
                }
            },
            modifier = Modifier.fillMaxWidth().onGloballyPositioned { coordenadas ->
                tamañoTextField.value = coordenadas.size.toSize()
            }
        )

        // Superficie transparente invisible sobre el TextField para detectar el clic
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { expandido.value = true }
        )

        DropdownMenu(
            expanded = expandido.value,
            onDismissRequest = { expandido.value = false },
            modifier = Modifier.width(anchoExactoDp)
        ) {
            catalogCourses.forEach { opcion ->
                DropdownMenuItem(
                    text = { Text(text = opcion.courseName) },
                    onClick = {
                        onOpcionSeleccionada(opcion)
                        expandido.value = false
                    },
                    modifier = Modifier.width(anchoExactoDp)
                )
            }
        }
    }
}
