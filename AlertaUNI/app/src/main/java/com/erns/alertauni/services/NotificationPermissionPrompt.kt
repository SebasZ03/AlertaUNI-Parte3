package com.erns.alertauni.services

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

@Composable
fun NotificationPermissionPrompt() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

    val context = LocalContext.current
    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var dismissed by rememberSaveable { mutableStateOf(false) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        denied = !granted
    }

    if (permissionGranted || dismissed) return

    AlertDialog(
        onDismissRequest = { dismissed = true },
        title = { Text(if (denied) "Notificaciones desactivadas" else "Permitir notificaciones") },
        text = {
            Text(
                if (denied) {
                    "No recibirás avisos de anuncios mientras las notificaciones estén desactivadas."
                } else {
                    "AlertaUNI puede avisarte cuando se publique un anuncio que te corresponda."
                }
            )
        },
        confirmButton = {
            TextButton(onClick = {
                if (denied) {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(
                            Settings.EXTRA_APP_PACKAGE,
                            context.packageName
                        )
                    )
                } else {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }) {
                Text(if (denied) "Abrir configuración" else "Permitir")
            }
        },
        dismissButton = {
            TextButton(onClick = { dismissed = true }) {
                Text(if (denied) "Cerrar" else "Ahora no")
            }
        }
    )
}
