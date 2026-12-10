package com.erns.alertauni

import android.app.Application
import com.erns.alertauni.services.FcmDeviceRegistration
import dagger.hilt.android.HiltAndroidApp
import com.erns.alertauni.services.NotificationContract
import javax.inject.Inject

@HiltAndroidApp
class AlertUniApp : Application() {
    @Inject
    lateinit var fcmDeviceRegistration: FcmDeviceRegistration

    override fun onCreate() {
        super.onCreate()
        NotificationContract.ensureChannel(this)
        fcmDeviceRegistration.start()
    }
}
