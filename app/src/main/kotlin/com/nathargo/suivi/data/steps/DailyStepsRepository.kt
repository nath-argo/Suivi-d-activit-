package com.nathargo.suivi.data.steps

import com.nathargo.suivi.domain.steps.DailySteps
import com.nathargo.suivi.log.SuiviLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Pas du jour + état de la source (provenance : téléphone). */
data class DailyStepsState(
    val steps: Int = 0,
    val sensorState: StepSensorState = StepSensorState.Unavailable,
    val date: LocalDate = LocalDate.now(),
)

/**
 * Alimente les pas du jour depuis le compteur cumulatif, via la fonction pure
 * [DailySteps.today] (référence du jour, remise à zéro au changement de date).
 * L'état est recalculé depuis la même entrée à chaque fois : idempotent.
 */
@Singleton
class DailyStepsRepository @Inject constructor(
    private val stepCounterDataSource: StepCounterDataSource,
) {
    fun observe(): Flow<DailyStepsState> =
        stepCounterDataSource.steps().map { state ->
            when (state) {
                is StepSensorState.Reading -> {
                    val today = LocalDate.now()
                    val (steps, newBaseline) = DailySteps.today(
                        cumulativeSinceBoot = state.cumulativeSteps,
                        baseline = baseline,
                        baselineDate = baselineDate,
                        today = today,
                    )
                    baseline = newBaseline
                    baselineDate = today
                    SuiviLog.d(TAG, "pas du jour=$steps (cumul=${state.cumulativeSteps}, référence=$newBaseline)")
                    DailyStepsState(steps = steps, sensorState = state, date = today)
                }
                is StepSensorState.PermissionDenied -> DailyStepsState(sensorState = state)
                is StepSensorState.Unavailable -> DailyStepsState(sensorState = state)
            }
        }

    private var baseline: Int = 0
    private var baselineDate: LocalDate? = null

    private companion object {
        const val TAG = "DailySteps"
    }
}
