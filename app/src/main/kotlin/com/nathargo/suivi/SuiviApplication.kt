package com.nathargo.suivi

import android.app.Application
import com.nathargo.suivi.data.steps.DailyStepsRepository
import com.nathargo.suivi.di.ApplicationScope
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class SuiviApplication : Application() {

    @Inject lateinit var dailyStepsRepository: DailyStepsRepository

    @Inject @ApplicationScope lateinit var applicationScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        SuiviLog.debugEnabled = BuildConfig.DEBUG
        SuiviLog.i("App", "démarrage V0 (POC socle téléphone)")

        applicationScope.launch {
            dailyStepsRepository.observe().collect { }
        }
    }
}
