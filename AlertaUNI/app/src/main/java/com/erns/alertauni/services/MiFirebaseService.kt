package com.erns.alertauni.services

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.erns.alertauni.MainActivity
import com.erns.alertauni.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MiFirebaseService : FirebaseMessagingService() {
    @Inject
    lateinit var fcmDeviceRegistration: FcmDeviceRegistration

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        fcmDeviceRegistration.onTokenRefreshed(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val data = remoteMessage.data
        val eventId = data[NotificationContract.EXTRA_EVENT_ID]?.takeIf(String::isNotBlank)
        val postId = data[NotificationContract.EXTRA_POST_ID]?.toLongOrNull()?.takeIf { it > 0 }
        if (eventId == null || postId == null) {
            Log.w(TAG, "Discarded FCM data message with invalid identifiers")
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.i(TAG, "Notification permission is not granted")
            return
        }

        val manager = NotificationManagerCompat.from(this)
        if (!manager.areNotificationsEnabled()) {
            Log.i(TAG, "Notifications are disabled for the app")
            return
        }

        val openPostIntent = Intent(this, MainActivity::class.java).apply {
            putExtra(NotificationContract.EXTRA_POST_ID, postId)
            putExtra(NotificationContract.EXTRA_EVENT_ID, eventId)
            this.data = Uri.parse("alertauni://notification/$eventId")
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            openPostIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = data["title"]?.takeIf(String::isNotBlank) ?: "Nuevo anuncio"
        val summary = data["summary"].orEmpty()
        val notification = NotificationCompat.Builder(this, NotificationContract.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_announcement)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()

        manager.notify(eventId, 0, notification)
    }

    private companion object {
        const val TAG = "MiFirebaseService"
    }
}
