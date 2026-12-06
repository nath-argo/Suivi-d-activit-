package com.nathargo.suivi.data.steps

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

/** État du podomètre du téléphone : jamais d'hypothèse, chaque cas est explicite. */
sealed interface StepSensorState {
    data class Reading(val cumulativeSteps: Int) : StepSensorState
    data object Unavailable : StepSensorState
    data object PermissionDenied : StepSensorState
}

/**
 * Source de pas du téléphone : capteur TYPE_STEP_COUNTER (cumul depuis redémarrage).
 * ACTIVITY_RECOGNITION est exigée à l'exécution à partir d'Android 10 (API 29).
 */
@Singleton
class StepCounterDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
            PackageManager.PERMISSION_GRANTED

    fun steps(): Flow<StepSensorState> = callbackFlow {
        if (!hasPermission()) {
            SuiviLog.w(TAG, "ACTIVITY_RECOGNITION refusée : pas disponibles")
            trySend(StepSensorState.PermissionDenied)
            awaitClose { }
            return@callbackFlow
        }

        val sensorManager = context.getSystemService(SensorManager::class.java)
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (sensor == null) {
            SuiviLog.w(TAG, "capteur TYPE_STEP_COUNTER absent de l'appareil")
            trySend(StepSensorState.Unavailable)
            awaitClose { }
            return@callbackFlow
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val value = event.values.firstOrNull()
                if (value == null) {
                    SuiviLog.w(TAG, "événement capteur sans valeur, ignoré")
                    return
                }
                trySend(StepSensorState.Reading(value.toInt()))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val registered = sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        if (!registered) {
            SuiviLog.e(TAG, "échec d'enregistrement du listener podomètre")
            trySend(StepSensorState.Unavailable)
            awaitClose { }
            return@callbackFlow
        }

        SuiviLog.d(TAG, "listener podomètre enregistré")
        awaitClose {
            sensorManager.unregisterListener(listener)
            SuiviLog.d(TAG, "listener podomètre retiré")
        }
    }

    private companion object {
        const val TAG = "StepSensor"
    }
}
