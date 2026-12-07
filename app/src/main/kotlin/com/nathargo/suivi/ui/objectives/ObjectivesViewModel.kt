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
    /** Vrai dès que l'enregistrement est confirmé (accusé + OK / Annuler). */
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

    /** Objectifs en attente de confirmation (OK persiste, Annuler abandonne). */
    private val pending = MutableStateFlow<ObjectiveEntity?>(null)

    val uiState: StateFlow<ObjectivesUiState> = combine(draft, objectivesRepository.objectives) {
        current,
        savedObjectives,
        ->
        if (!loaded.value) {
            val initial = fromEntity(savedObjectives)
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

    /**
     * Enregistre : l'écriture en base est différée à la confirmation (OK).
     * Bloquée si une saisie est au format interdit.
     */
    fun save() {
        val current = draft.value
        if (!current.inputsValid) return
        pending.value = current.toEntity()
        draft.update { it.copy(saved = true, error = null) }
    }

    /** Confirme l'enregistrement : écrit en base (l'écran retourne à l'accueil). */
    fun confirm() {
        val entity = pending.value ?: return
        pending.value = null
        viewModelScope.launch {
            runCatching { objectivesRepository.save(entity) }
                .onFailure { failure ->
                    draft.update { it.copy(error = "Sauvegarde impossible : ${failure.message}") }
                }
        }
    }

    /** Annule : retour aux valeurs enregistrées précédemment, restées en base. */
    fun revert() {
        pending.value = null
        viewModelScope.launch {
            val savedEntity = runCatching { objectivesRepository.current() }
                .getOrDefault(ObjectiveEntity())
            draft.value = fromEntity(savedEntity)
        }
    }

    private fun fromEntity(entity: ObjectiveEntity): ObjectivesUiState = ObjectivesUiState(
        dailySteps = entity.dailySteps.takeIf { it > 0 }?.toString() ?: "",
        dailyDistanceKm = entity.dailyDistanceKm.takeIf { it > 0.0 }?.formatFrench() ?: "",
        dailyKcal = entity.dailyKcal.takeIf { it > 0.0 }?.formatFrench() ?: "",
        weeklySportDays = entity.weeklySportDays.takeIf { it > 0 }?.toString() ?: "",
        targetWeightKg = entity.targetWeightKg.takeIf { it > 0.0 }?.formatFrench() ?: "",
        targetBodyFatPercent = entity.targetBodyFatPercent.takeIf { it > 0.0 }?.formatFrench() ?: "",
    )

    private fun update(transform: (ObjectivesUiState) -> ObjectivesUiState) {
        draft.update(transform)
    }

    private fun Double.formatFrench(): String {
        val rounded = (this * 100).toInt() / 100.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString().replace('.', ',')
    }

}
