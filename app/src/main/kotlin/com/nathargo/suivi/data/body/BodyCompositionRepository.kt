package com.nathargo.suivi.data.body

import com.nathargo.suivi.data.db.BodyMeasurementEntity
import com.nathargo.suivi.data.db.SuiviDatabase
import com.nathargo.suivi.log.SuiviLog
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Historique des mesures de composition corporelle saisies dans l'app
 * (bouton + de l'écran Données corporelles). Stockage local Room ; l'écriture
 * dans Santé Connect est faite à part (HealthConnectRepository.writeBodyEntry)
 * pour rester un seul type officiel par donnée, avec provenance conservée.
 */
@Singleton
class BodyCompositionRepository @Inject constructor(
    database: SuiviDatabase,
) {
    private val dao = database.bodyMeasurementDao()

    /** Mesures ordonnées de la plus récente à la plus ancienne. */
    fun observeAll(): Flow<List<BodyMeasurementEntity>> = dao.observeAll()

    suspend fun save(entity: BodyMeasurementEntity): Long {
        val id = dao.upsert(entity)
        SuiviLog.i(TAG, "mesure enregistrée (id=$id, poids=${entity.weightKg ?: "—"} kg, MG=${entity.bodyFatPercent ?: "—"} %)")
        return id
    }

    suspend fun byId(id: Long): BodyMeasurementEntity? = dao.byId(id)

    /** Suppression locale : la copie déjà écrite dans Santé Connect n'est pas effacée. */
    suspend fun delete(id: Long) {
        dao.delete(id)
        SuiviLog.i(TAG, "mesure supprimée localement (id=$id)")
    }

    private companion object {
        const val TAG = "BodyComposition"
    }
}
