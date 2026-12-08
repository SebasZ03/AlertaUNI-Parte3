package com.erns.alertauni.screen.login
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ProfileScreen(onCompleteProfile: (String) -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Text("La cuenta requiere habilitación del administrador.")
        Text("El rol y las matrículas se asignan en el servidor.")
    }
}
