package com.erns.alertauni

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.erns.alertauni.navigation.MainAppNavigation
import com.erns.alertauni.services.NotificationContract
import com.erns.alertauni.ui.theme.AlertaUNITheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val pendingPostId = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingPostId.value = intent.notificationPostId()
        enableEdgeToEdge()
        setContent {
            AlertaUNITheme {
                MainAppNavigation(
                    pendingPostId = pendingPostId.value,
                    onPostDestinationConsumed = ::consumePendingPostDestination
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingPostId.value = intent.notificationPostId()
    }

    private fun Intent.notificationPostId(): Long? {
        return getLongExtra(NotificationContract.EXTRA_POST_ID, -1L).takeIf { it > 0 }
    }

    private fun consumePendingPostDestination() {
        pendingPostId.value = null
        intent.removeExtra(NotificationContract.EXTRA_POST_ID)
        intent.removeExtra(NotificationContract.EXTRA_EVENT_ID)
    }
}
