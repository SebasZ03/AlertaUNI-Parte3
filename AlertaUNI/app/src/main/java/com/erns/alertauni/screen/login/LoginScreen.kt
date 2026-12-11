package com.erns.alertauni.screen.login

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.erns.alertauni.security.SharedSessionState

@Composable
fun LoginScreen(
    onIncompleteProfile: () -> Unit = {},
    onLoginSuccess: (String) -> Unit = {},
    viewModel: LoginViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()
    val session by viewModel.sessionState.collectAsState()
    var email by rememberSaveable { mutableStateOf("") }
    // Never save a password in saved state, DataStore or logs.
    var password by remember { mutableStateOf("") }
    LaunchedEffect(session) {
        (session as? SharedSessionState.Authorized)?.let { onLoginSuccess(it.user.role) }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("AlertaUNI", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(20.dp))
        if (!viewModel.configured) {
            Text("La conexión del proyecto todavía no está configurada.")
        }
        (session as? SharedSessionState.Unavailable)?.let {
            Text(it.message)
            TextButton(onClick = viewModel::retry, enabled = !loading) { Text("Reintentar verificación") }
            TextButton(onClick = viewModel::signOut, enabled = !loading) { Text("Volver a iniciar sesión") }
        }
        OutlinedTextField(email, { email = it }, label = { Text("Correo") }, singleLine = true,
            enabled = !loading, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(password, { password = it }, label = { Text("Contraseña") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), enabled = !loading,
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Button(onClick = { viewModel.signIn(email, password); password = "" },
            enabled = viewModel.configured && !loading && email.isNotBlank() && password.isNotBlank()) {
            Text("Ingresar")
        }
        if (viewModel.googleConfigured) {
            OutlinedButton(onClick = { viewModel.startSessionWithGoogle(context) }, enabled = !loading && viewModel.configured) {
                Text("Ingresar con Google")
            }
        }
        if (loading) CircularProgressIndicator()
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("Usa una cuenta habilitada por el administrador.")
    }
}
