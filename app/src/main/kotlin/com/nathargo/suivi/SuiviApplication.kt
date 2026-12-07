package com.nathargo.suivi

import android.app.Application
import com.nathargo.suivi.data.stats.DailyStatsRepository
import com.nathargo.suivi.data.steps.DailyStepsRepository
import com.nathargo.suivi.data.sync.SyncManager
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

    @Inject lateinit var syncManager: SyncManager

    @Inject @ApplicationScope lateinit var applicationScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        SuiviLog.debugEnabled = BuildConfig.DEBUG
        SuiviLog.i("App", "démarrage V0.2.6 (import filtré prioritaire, calcul sport MET, activités cliquables)")

        applicationScope.launch {
            dailyStepsRepository.observe().collect { }
        }
        applicationScope.launch {
            dailyStatsRepository.todayPhoneUpdates().collect { }
        }
        // Synchro automatique au démarrage puis toutes les 15 min tant que
        // l'appli tourne (idempotente : relançable sans doublon, CDC §0).
        applicationScope.launch {
            while (true) {
                runCatching { syncManager.syncNow() }
                    .onFailure { SuiviLog.e("App", "synchro automatique impossible", it) }
                kotlinx.coroutines.delay(15 * 60 * 1000L)
            }
        }
    }
}
