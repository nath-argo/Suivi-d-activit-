package com.nathargo.suivi.data.steps

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nathargo.suivi.di.ApplicationScope
import com.nathargo.suivi.domain.steps.DailySteps
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

private val Context.stepsDataStore by preferencesDataStore(name = "pas")

/** Pas du jour + état de la source (provenance : téléphone). */
data class DailyStepsState(
    val steps: Int = 0,
    val sensorState: StepSensorState = StepSensorState.Unavailable,
    val date: LocalDate = LocalDate.now(),
)

/**
 * Pas du jour depuis le compteur cumulatif du téléphone, via la fonction pure
 * [DailySteps.today]. La référence du jour est persistée (DataStore) : les pas
 * survivent au redémarrage de l'app tant que le téléphone n'a pas redémarré
 * (le capteur TYPE_STEP_COUNTER repart de zéro au redémarrage, cas géré sans pas
 * négatifs). Idempotent : même entrée ⇒ même sortie, aucune écriture si rien ne change.
 */
@Singleton
class DailyStepsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val stepCounterDataSource: StepCounterDataSource,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private object Keys {
        val baseline = intPreferencesKey("reference_pas")
        val baselineDate = stringPreferencesKey("reference_date")
    }

    private data class PersistedBaseline(val baseline: Int, val date: LocalDate?)

    private val persistedBaseline: Flow<PersistedBaseline> = context.stepsDataStore.data
        .catch { throwable ->
            if (throwable is IOException) {
                SuiviLog.e(TAG, "lecture DataStore pas impossible, référence vide", throwable)
                emit(emptyPreferences())
            } else {
                throw throwable
            }
        }
        .map { prefs ->
            PersistedBaseline(
                baseline = prefs[Keys.baseline] ?: 0,
                date = prefs[Keys.baselineDate]?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            )
        }

    fun observe(): Flow<DailyStepsState> =
        combine(stepCounterDataSource.steps(), persistedBaseline) { sensorState, persisted ->
            when (sensorState) {
                is StepSensorState.Reading -> {
                    val today = LocalDate.now()
                    val (steps, newBaseline) = DailySteps.today(
                        cumulativeSinceBoot = sensorState.cumulativeSteps,
                        baseline = persisted.baseline,
                        baselineDate = persisted.date,
                        today = today,
                    )
                    if (newBaseline != persisted.baseline || persisted.date != today) {
                        persist(newBaseline, today)
                    }
                    SuiviLog.d(TAG, "pas du jour=$steps (cumul=${sensorState.cumulativeSteps}, référence=$newBaseline)")
                    DailyStepsState(steps = steps, sensorState = sensorState, date = today)
                }
                is StepSensorState.PermissionDenied -> DailyStepsState(sensorState = sensorState)
                is StepSensorState.Unavailable -> DailyStepsState(sensorState = sensorState)
            }
        }

    private fun persist(baseline: Int, date: LocalDate) {
        SuiviLog.d(TAG, "persiste référence pas=$baseline ($date)")
        scope.launch {
            try {
                context.stepsDataStore.edit { prefs ->
                    prefs[Keys.baseline] = baseline
                    prefs[Keys.baselineDate] = date.toString()
                }
            } catch (e: IOException) {
                SuiviLog.e(TAG, "échec de persistance de la référence des pas", e)
            }
        }
    }

    private companion object {
        const val TAG = "DailySteps"
    }
}
