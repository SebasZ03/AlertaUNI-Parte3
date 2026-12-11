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
        setContent {
            AlertaUNITheme {
                MainAppNavigation(onPostDestinationConsumed = ::clearPostDestinationIntent)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        offerPostDestination(intent)
    }

    private fun offerPostDestination(intent: Intent?) {
        PendingPostDestination.offerRaw(intent?.extras?.get(NotificationContract.EXTRA_POST_ID))
    }

    private fun clearPostDestinationIntent() {
        intent.removeExtra(NotificationContract.EXTRA_POST_ID)
        intent.removeExtra(NotificationContract.EXTRA_EVENT_ID)
    }
}
