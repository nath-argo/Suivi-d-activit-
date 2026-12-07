package com.nathargo.suivi.data.edits

import com.nathargo.suivi.data.db.ActivityOverrideDao
import com.nathargo.suivi.data.db.ActivityOverrideEntity
import com.nathargo.suivi.log.SuiviLog
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Corrections manuelles des lignes d'activité (V1.20) : horaire début/fin et
 * distance corrigés par l'utilisateur, calories recalculées par les fonctions
 * pures du domaine. Idempotent (clé uid), réversible (suppression = retour aux
 * données importées), jamais fatale.
 */
@Singleton
class ManualOverrideRepository @Inject constructor(
    private val dao: ActivityOverrideDao,
) {

    /** Corrections du jour, indexées par uid de ligne. */
    fun observeDay(day: LocalDate): Flow<Map<String, ActivityOverrideEntity>> =
        dao.observeByDay(day.toString()).map { list -> list.associateBy { it.uid } }

    suspend fun save(
        uid: String,
        day: LocalDate,
        startMillis: Long,
        endMillis: Long,
        distanceKm: Double,
    ) {
        require(startMillis < endMillis) { "correction d'activité : fin avant début" }
        require(distanceKm >= 0.0) { "correction d'activité : distance négative" }
        dao.upsert(
            ActivityOverrideEntity(
                uid = uid,
                day = day.toString(),
                startMillis = startMillis,
                endMillis = endMillis,
                distanceKm = distanceKm,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
        SuiviLog.i(TAG, "correction enregistrée : $uid")
    }

    /** Supprime la correction : la ligne revient aux données importées. */
    suspend fun delete(uid: String) {
        dao.deleteByUid(uid)
        SuiviLog.i(TAG, "correction supprimée : $uid")
    }

    private companion object {
        const val TAG = "ManualOverride"
    }
}
