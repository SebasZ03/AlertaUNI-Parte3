package com.erns.alertauni

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import com.erns.alertauni.services.NotificationContract

@HiltAndroidApp
class AlertUniApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationContract.ensureChannel(this)
    }
}
