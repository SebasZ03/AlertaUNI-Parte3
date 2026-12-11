package com.erns.alertauni

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import com.erns.alertauni.services.NotificationContract
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID
import java.util.concurrent.TimeUnit

class PushNotificationTest {
    // Requiere Google Play Services, red y permiso de notificaciones.
    @Test
    fun firebaseTokenIsAvailable() {
        val token = Tasks.await(FirebaseMessaging.getInstance().token, 30, TimeUnit.SECONDS)
        assertTrue(token.isNotBlank())
    }

    @Test
    fun repeatedLocalPayloadKeepsFirstNotification() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = context.getSystemService(NotificationManager::class.java)
        assertTrue(manager.areNotificationsEnabled())
        val eventId = UUID.randomUUID().toString()
        fun send(title: String) {
            context.sendBroadcast(Intent("com.google.android.c2dm.intent.RECEIVE").apply {
                setClassName(context, "com.google.firebase.iid.FirebaseInstanceIdReceiver")
                putExtra("google.message_id", UUID.randomUUID().toString())
                putExtra("from", "local-test")
                putExtra("event_id", eventId)
                putExtra("post_id", "1")
                putExtra("title", title)
                putExtra("summary", "Prueba local")
            })
        }
        fun current() = manager.activeNotifications.firstOrNull { it.tag == eventId }?.notification
        try {
            send("Prueba de aviso")
            val deadline = SystemClock.elapsedRealtime() + 5000
            while (current() == null && SystemClock.elapsedRealtime() < deadline) SystemClock.sleep(100)
            val first = requireNotNull(current())
            assertEquals(NotificationContract.CHANNEL_ID, first.channelId)
            assertNotNull(first.contentIntent)
            send("Duplicado")
            SystemClock.sleep(1000)
            assertEquals("Prueba de aviso", current()?.extras?.getString(Notification.EXTRA_TITLE))
        } finally {
            manager.cancel(eventId, 0)
        }
    }
}
