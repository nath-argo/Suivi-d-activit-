package com.nathargo.suivi.ui.objectives

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.db.ObjectiveEntity
import com.nathargo.suivi.data.objectives.ObjectivesRepository
import com.nathargo.suivi.domain.format.DecimalInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Objectifs éditables : les champs sont des saisies texte (format imposé
 * « 24,5 » — virgule décimale, sans point ni espace, sinon rouge et refus).
 */
data class ObjectivesUiState(
    val dailySteps: String = "",
    val dailyDistanceKm: String = "",
    val dailyKcal: String = "",
    val weeklySportDays: String = "",
    val targetWeightKg: String = "",
    val targetBodyFatPercent: String = "",
    /** Vrai dès que la sauvegarde a réussi (accusé affiché sous le bouton). */
    val saved: Boolean = false,
    /** Message d'erreur de sauvegarde (échec exceptionnel de la base). */
    val error: String? = null,
) {

    /** Vrai si toutes les saisies sont au format attendu. */
    val inputsValid: Boolean
        get() = listOf(
            dailySteps,
            dailyDistanceKm,
            dailyKcal,
            weeklySportDays,
            targetWeightKg,
            targetBodyFatPercent,
        ).all { DecimalInput.isValid(it) }

    /** Vrai si au moins un objectif est défini (rappel dans les tuiles). */
    val hasAnyObjective: Boolean
        get() = toEntity().let {
            it.dailySteps > 0 || it.dailyDistanceKm > 0.0 || it.dailyKcal > 0.0 ||
                it.weeklySportDays > 0 || it.targetWeightKg > 0.0 ||
                it.targetBodyFatPercent > 0.0
        }

    /** Entité à sauvegarder : les saisies invalides ou vides valent 0. */
    fun toEntity(previous: ObjectiveEntity = ObjectiveEntity()): ObjectiveEntity = ObjectiveEntity(
        id = 1,
        dailySteps = parse(dailySteps).toInt().coerceIn(0, 200_000),
        dailyDistanceKm = parse(dailyDistanceKm).coerceIn(0.0, 500.0),
        dailyKcal = parse(dailyKcal).coerceIn(0.0, 20_000.0),
        weeklySportDays = parse(weeklySportDays).toInt().coerceIn(0, 7),
        targetWeightKg = parse(targetWeightKg).coerceIn(0.0, 400.0),
        targetBodyFatPercent = parse(targetBodyFatPercent).coerceIn(0.0, 100.0),
        updatedAtMillis = previous.updatedAtMillis,
    )

    private fun parse(raw: String): Double = DecimalInput.parse(raw) ?: 0.0
}

@HiltViewModel
class ObjectivesViewModel @Inject constructor(
    private val objectivesRepository: ObjectivesRepository,
) : ViewModel() {

    /** Brouillon éditable, indépendant du flux (l'utilisateur corrige librement). */
    private val draft = MutableStateFlow(ObjectivesUiState())

    private val loaded = MutableStateFlow(false)

    val uiState: StateFlow<ObjectivesUiState> = combine(draft, objectivesRepository.objectives) {
        current,
        savedObjectives,
        ->
        if (!loaded.value) {
            val initial = current.copy(
                dailySteps = savedObjectives.dailySteps.takeIf { it > 0 }?.toString() ?: "",
                dailyDistanceKm = savedObjectives.dailyDistanceKm.takeIf { it > 0.0 }
                    ?.formatFrench() ?: "",
                dailyKcal = savedObjectives.dailyKcal.takeIf { it > 0.0 }?.formatFrench() ?: "",
                weeklySportDays = savedObjectives.weeklySportDays.takeIf { it > 0 }?.toString() ?: "",
                targetWeightKg = savedObjectives.targetWeightKg.takeIf { it > 0.0 }
                    ?.formatFrench() ?: "",
                targetBodyFatPercent = savedObjectives.targetBodyFatPercent.takeIf { it > 0.0 }
                    ?.formatFrench() ?: "",
            )
            loaded.value = true
            draft.value = initial
            initial
        } else {
            current
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ObjectivesUiState(),
    )

    fun onDailyStepsChange(value: String) = update { it.copy(dailySteps = value, saved = false) }

    fun onDailyDistanceChange(value: String) =
        update { it.copy(dailyDistanceKm = value, saved = false) }

    fun onDailyKcalChange(value: String) = update { it.copy(dailyKcal = value, saved = false) }

    fun onWeeklySportDaysChange(value: String) =
        update { it.copy(weeklySportDays = value, saved = false) }

    fun onTargetWeightChange(value: String) =
        update { it.copy(targetWeightKg = value, saved = false) }

    fun onTargetBodyFatChange(value: String) =
        update { it.copy(targetBodyFatPercent = value, saved = false) }

    /** Sauvegarde : bloquée si une saisie est au format interdit. */
    fun save() {
        val current = draft.value
        if (!current.inputsValid) return
        viewModelScope.launch {
            runCatching {
                objectivesRepository.save(current.toEntity(objectivesRepository.current()))
            }.onSuccess {
                draft.update { it.copy(saved = true, error = null) }
            }.onFailure { failure ->
                draft.update { it.copy(error = "Sauvegarde impossible : ${failure.message}") }
            }
        }
    }

    private fun update(transform: (ObjectivesUiState) -> ObjectivesUiState) {
        draft.update(transform)
    }

    private fun Double.formatFrench(): String {
        val rounded = (this * 100).toInt() / 100.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString().replace('.', ',')
    }
}
