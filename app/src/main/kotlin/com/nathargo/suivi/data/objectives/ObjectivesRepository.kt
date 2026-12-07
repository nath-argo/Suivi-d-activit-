package com.nathargo.suivi.data.objectives

import com.nathargo.suivi.data.db.ObjectiveDao
import com.nathargo.suivi.data.db.ObjectiveEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Objectifs de l'utilisateur, stockés localement (table objectives, ligne
 * unique). Les rappels d'objectif s'affichent dans les tuiles de l'accueil ;
 * 0 = objectif non défini (aucun rappel affiché).
 */
@Singleton
class ObjectivesRepository @Inject constructor(
    private val dao: ObjectiveDao,
) {

    /** Flux des objectifs (valeurs par défaut à 0 tant qu'aucun n'est défini). */
    val objectives: Flow<ObjectiveEntity> = dao.observe().map { it ?: ObjectiveEntity() }

    suspend fun current(): ObjectiveEntity = dao.get() ?: ObjectiveEntity()

    suspend fun save(objective: ObjectiveEntity) {
        dao.upsert(objective.copy(updatedAtMillis = System.currentTimeMillis()))
    }
}
