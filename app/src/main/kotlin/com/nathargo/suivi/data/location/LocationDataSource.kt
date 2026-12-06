package com.nathargo.suivi.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

data class LocationPoint(val latitude: Double, val longitude: Double, val accuracyMeters: Float)

/**
 * Position du téléphone pendant une sortie (V0, CDC §3.1). Le GPS n'est activé
 * que pendant une session explicite, jamais en arrière-plan (CDC §6.3 repris pour V0).
 * Chaque échec (permission, provider absent, activation) est journalisé et remonté.
 */
@Singleton
class LocationDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun updates(): Flow<Result<LocationPoint>> = callbackFlow {
        if (!hasPermission()) {
            SuiviLog.w(TAG, "position refusée : sortie sans distance GPS")
            trySend(Result.failure(SecurityException("permission position refusée")))
            awaitClose { }
            return@callbackFlow
        }

        val locationManager = context.getSystemService(LocationManager::class.java)
        val provider = locationManager?.let { chooseProvider(it) }
        if (provider == null) {
            SuiviLog.w(TAG, "aucun fournisseur de position disponible")
            trySend(Result.failure(IllegalStateException("aucun provider de position")))
            awaitClose { }
            return@callbackFlow
        }

        val listener = LocationListener { location: Location ->
            trySend(
                Result.success(
                    LocationPoint(location.latitude, location.longitude, location.accuracy),
                ),
            )
        }

        try {
            locationManager.requestLocationUpdates(
                provider,
                MIN_INTERVAL_MS,
                MIN_DISTANCE_M,
                listener,
                Looper.getMainLooper(),
            )
            SuiviLog.d(TAG, "suivi position démarré via $provider")
        } catch (e: Exception) {
            SuiviLog.e(TAG, "échec de demande de mises à jour de position", e)
            trySend(Result.failure(e))
            awaitClose { }
            return@callbackFlow
        }

        awaitClose {
            locationManager.removeUpdates(listener)
            SuiviLog.d(TAG, "suivi position arrêté")
        }
    }

    private fun chooseProvider(locationManager: LocationManager): String? {
        val gps = LocationManager.GPS_PROVIDER
        val network = LocationManager.NETWORK_PROVIDER
        return when {
            locationManager.isProviderEnabled(gps) &&
                checkProviderPermission(gps) -> gps
            locationManager.isProviderEnabled(network) &&
                checkProviderPermission(network) -> network
            else -> null
        }
    }

    private fun checkProviderPermission(provider: String): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            if (provider == LocationManager.GPS_PROVIDER) {
                Manifest.permission.ACCESS_FINE_LOCATION
            } else {
                Manifest.permission.ACCESS_COARSE_LOCATION
            },
        ) == PackageManager.PERMISSION_GRANTED

    private companion object {
        const val TAG = "Location"
        const val MIN_INTERVAL_MS = 2_000L
        const val MIN_DISTANCE_M = 2f
    }
}
