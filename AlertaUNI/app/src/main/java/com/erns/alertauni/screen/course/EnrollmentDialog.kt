package com.erns.alertauni.screen.course

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

internal fun courseQr(code: String) =
    BarcodeEncoder().encodeBitmap(code, BarcodeFormat.QR_CODE, 640, 640)

@Composable
internal fun EnrollmentDialog(
    state: CourseViewModel.Enrollment,
    vm: CourseViewModel,
    onWall: (String) -> Unit
) {
    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.let {
            vm.editCode(it)
            if (it.trim().matches(Regex("[A-Za-z0-9]{6}"))) vm.find()
        }
    }
    fun leave() {
        if (state.complete) state.found?.let { onWall(it.course_catalog_id) }
        vm.dismissEnrollment()
    }
    Dialog(onDismissRequest = { if (!state.busy) leave() },
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val course = state.teaching ?: state.found
                Text(when {
                    state.teaching != null -> "Inscripciones"
                    state.complete -> if (course?.enrolled == true) "Ya perteneces a este curso" else "Matrícula exitosa"
                    course != null -> "Confirma el curso"
                    else -> "Ingresa a un curso"
                }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (course != null) {
                    Text(course.courseName, style = MaterialTheme.typography.titleMedium)
                    Text(course.courseCode + " · " + course.semester + " · Grupo " + course.groupType)
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                when {
                    state.busy -> {
                        CircularProgressIndicator()
                        Text("Procesando…")
                    }
                    state.teaching != null -> {
                        val invite = state.invite
                        when {
                            state.roster != null -> {
                                Text("Estudiantes matriculados (" + state.roster.size + ")")
                                state.roster.forEach { Text(it.codigo + " · " + it.firstname + " " + it.surname) }
                                OutlinedButton({ vm.manage("read") }) { Text("Volver al código") }
                            }
                            invite == null -> Button({ vm.manage("read") }) { Text("Reintentar") }
                            else -> {
                                val open = invite.enabled && invite.code != null
                                if (open) {
                                    val qr = remember(invite.code) { courseQr(requireNotNull(invite.code)).asImageBitmap() }
                                    Image(qr, "QR de matrícula", Modifier.widthIn(max = 400.dp).fillMaxWidth().aspectRatio(1f))
                                    Text(requireNotNull(invite.code), fontSize = 40.sp, letterSpacing = 4.sp,
                                        fontWeight = FontWeight.Bold)
                                    TextButton({ vm.manage("rotate") }) { Text("Regenerar e invalidar código anterior") }
                                } else Text("Inscripciones cerradas")
                                Button({ vm.manage(if (open) "close" else "open") }) {
                                    Text(if (open) "Cerrar inscripciones" else "Abrir inscripciones")
                                }
                                OutlinedButton({ vm.manage("roster") }) { Text("Ver estudiantes") }
                            }
                        }
                    }
                    course == null -> {
                        Text("Escribe el código de seis caracteres o escanea el QR que muestra tu docente.")
                        OutlinedTextField(state.code, vm::editCode, singleLine = true,
                            label = { Text("Código de clase") },
                            trailingIcon = { if (state.code.isNotEmpty()) TextButton({ vm.editCode("") }) { Text("Borrar") } })
                        Button(vm::find, enabled = state.code.length == 6) {
                            Text(if (state.error == null) "Buscar curso" else "Reintentar")
                        }
                        OutlinedButton({
                            scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                .setBeepEnabled(false).setOrientationLocked(false)
                                .setPrompt("Encuadra el QR · Atrás para ingresar el código manualmente"))
                        }) { Text("Escanear QR") }
                    }
                    else -> {
                        Text("Docente · " + course.firstname + " " + course.surname)
                        if (state.complete) Button({ leave() }) { Text("Ir al muro del curso") }
                        else Button(vm::enroll) { Text(if (state.error == null) "Confirmar matrícula" else "Reintentar") }
                    }
                }
                if (!state.busy && !state.complete) TextButton({ leave() }) {
                    Text(if (state.teaching == null) "Cancelar" else "Volver a cursos")
                }
            }
        }
    }
}
