package com.erns.alertauni.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

/** Shared presentation identifiers; member 4 implements delivery and opening. */
object NotificationContract {
    const val CHANNEL_ID = "alertauni_anuncios"
    const val CHANNEL_NAME = "Anuncios de AlertaUNI"
    const val EXTRA_POST_ID = "post_id"
    const val EXTRA_EVENT_ID = "event_id"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH
        ))
    }
}
