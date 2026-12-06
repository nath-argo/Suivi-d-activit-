package com.nathargo.suivi

import android.app.Application
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SuiviApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SuiviLog.debugEnabled = BuildConfig.DEBUG
        SuiviLog.i("App", "démarrage V0 (POC socle téléphone)")
    }
}
