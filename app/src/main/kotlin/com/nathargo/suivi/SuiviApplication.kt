package com.nathargo.suivi

import android.app.Application
import com.nathargo.suivi.data.stats.DailyStatsRepository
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

    @Inject lateinit var dailyStatsRepository: DailyStatsRepository

    @Inject @ApplicationScope lateinit var applicationScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        SuiviLog.debugEnabled = BuildConfig.DEBUG
        SuiviLog.i("App", "démarrage V0.2 (comptage continu + historique Health Connect)")

        applicationScope.launch {
            dailyStepsRepository.observe().collect { }
        }
        applicationScope.launch {
            dailyStatsRepository.todayPhoneUpdates().collect { }
        }
    }
}
