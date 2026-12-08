package com.erns.alertauni
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.erns.alertauni.navigation.MainAppNavigation
import com.erns.alertauni.ui.theme.AlertaUNITheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AlertaUNITheme { MainAppNavigation() } }
    }
}
