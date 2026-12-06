package com.nathargo.suivi.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.profile.ProfileRepository
import com.nathargo.suivi.domain.model.Profile
import com.nathargo.suivi.domain.model.Sex
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileFormState(
    val weightKg: String = "",
    val heightCm: String = "",
    val ageYears: String = "",
    val sex: Sex = Sex.MALE,
    val bodyFatPercent: String = "",
    val musclePercent: String = "",
    val boneMassKg: String = "",
    val waterPercent: String = "",
    val saved: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
) : ViewModel() {

    private val form = MutableStateFlow(ProfileFormState())

    val uiState: StateFlow<ProfileFormState> = combine(
        form,
        profileRepository.profile,
    ) { current, saved ->
        if (current.saved) {
            current
        } else if (saved != null && current.weightKg.isBlank()) {
            current.copy(
                weightKg = format(saved.weightKg),
                heightCm = format(saved.heightCm),
                ageYears = saved.ageYears.toString(),
                sex = saved.sex,
                bodyFatPercent = saved.bodyFatPercent?.let { format(it) } ?: "",
                musclePercent = saved.musclePercent?.let { format(it) } ?: "",
                boneMassKg = saved.boneMassKg?.let { format(it) } ?: "",
                waterPercent = saved.waterPercent?.let { format(it) } ?: "",
            )
        } else {
            current
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileFormState(),
    )

    fun onWeightChange(value: String) = form.update { it.copy(weightKg = value.filterNumeric(), saved = false, error = null) }

    fun onHeightChange(value: String) = form.update { it.copy(heightCm = value.filterNumeric(), saved = false, error = null) }

    fun onAgeChange(value: String) = form.update { it.copy(ageYears = value.filter { c -> c.isDigit() }, saved = false, error = null) }

    fun onSexChange(sex: Sex) = form.update { it.copy(sex = sex, saved = false) }

    fun onBodyFatChange(value: String) = form.update { it.copy(bodyFatPercent = value.filterNumeric(), saved = false, error = null) }

    fun onMuscleChange(value: String) = form.update { it.copy(musclePercent = value.filterNumeric(), saved = false, error = null) }

    fun onBoneMassChange(value: String) = form.update { it.copy(boneMassKg = value.filterNumeric(), saved = false, error = null) }

    fun onWaterChange(value: String) = form.update { it.copy(waterPercent = value.filterNumeric(), saved = false, error = null) }

    fun save() {
        val current = form.value
        val profile = runCatching {
            Profile(
                weightKg = current.weightKg.replace(',', '.').toDouble(),
                heightCm = current.heightCm.replace(',', '.').toDouble(),
                ageYears = current.ageYears.toInt(),
                sex = current.sex,
                bodyFatPercent = current.bodyFatPercent.takeIf { it.isNotBlank() }
                    ?.replace(',', '.')?.toDouble(),
                musclePercent = current.musclePercent.takeIf { it.isNotBlank() }
                    ?.replace(',', '.')?.toDouble(),
                boneMassKg = current.boneMassKg.takeIf { it.isNotBlank() }
                    ?.replace(',', '.')?.toDouble(),
                waterPercent = current.waterPercent.takeIf { it.isNotBlank() }
                    ?.replace(',', '.')?.toDouble(),
            )
        }.getOrElse { error ->
            SuiviLog.w(TAG, "profil invalide : ${error.message}")
            form.update { it.copy(error = error.message ?: "valeurs invalides") }
            return
        }
        viewModelScope.launch {
            try {
                profileRepository.save(profile)
                form.update { it.copy(saved = true, error = null) }
            } catch (e: Exception) {
                SuiviLog.e(TAG, "échec d'enregistrement du profil", e)
                form.update { it.copy(error = "échec d'enregistrement : ${e.message}") }
            }
        }
    }

    private fun MutableStateFlow<ProfileFormState>.update(
        transform: (ProfileFormState) -> ProfileFormState,
    ) {
        value = transform(value)
    }

    private fun String.filterNumeric(): String =
        filter { it.isDigit() || it == '.' || it == ',' }

    private fun format(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

    private companion object {
        const val TAG = "ProfileVM"
    }
}
