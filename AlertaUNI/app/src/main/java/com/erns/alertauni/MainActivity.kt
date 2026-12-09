package com.erns.alertauni
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.erns.alertauni.navigation.MainAppNavigation
import com.erns.alertauni.navigation.PendingPostDestination
import com.erns.alertauni.services.NotificationContract
import com.erns.alertauni.ui.theme.AlertaUNITheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) offerPostDestination(intent)
        enableEdgeToEdge()
        setContent { AlertaUNITheme { MainAppNavigation() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        offerPostDestination(intent)
    }

    /** Apertura por `post_id` desde una notificación (el integrante 4 arma el Intent). */
    private fun offerPostDestination(intent: Intent?) {
        PendingPostDestination.offerRaw(intent?.extras?.get(NotificationContract.EXTRA_POST_ID))
    }
}
