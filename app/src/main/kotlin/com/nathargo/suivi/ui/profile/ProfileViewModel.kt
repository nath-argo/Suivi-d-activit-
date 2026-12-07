package com.nathargo.suivi.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nathargo.suivi.data.body.BodyCompositionRepository
import com.nathargo.suivi.data.db.BodyMeasurementEntity
import com.nathargo.suivi.data.healthconnect.HealthConnectRepository
import com.nathargo.suivi.data.profile.PhoneProfileDataSource
import com.nathargo.suivi.data.profile.ProfileRepository
import com.nathargo.suivi.domain.format.DecimalInput
import com.nathargo.suivi.domain.model.Profile
import com.nathargo.suivi.domain.model.Sex
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileFormState(
    val ageYears: String = "",
    val sex: Sex = Sex.MALE,
    val saved: Boolean = false,
    val error: String? = null,
    /** Message du dernier pré-remplissage Santé Connect. */
    val syncNote: String? = null,
)

/**
 * Brouillon d'édition d'une mesure de composition corporelle (bouton +).
 * Les valeurs sont des chaînes : l'édition reste littérale, le parsing
 * (virgule ou point) n'a lieu qu'à l'enregistrement.
 */
data class EntryDraft(
    /** null = nouvelle entrée. */
    val id: Long? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
    val weightKg: String = "",
    val heightCm: String = "",
    val bodyFatPercent: String = "",
    val musclePercent: String = "",
    val boneMassKg: String = "",
    val waterPercent: String = "",
)

/**
 * Écran Données corporelles : la dernière mesure fait office d'en-tête,
 * l'historique alimente les évolutions (type Basic-Fit). Chaque entrée
 * enregistrée est stockée localement et écrite dans Santé Connect (types
 * officiels : poids, taille, masse grasse, masse osseuse ; muscle % et eau %
 * restent locaux, aucune conversion inventée).
 */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val bodyCompositionRepository: BodyCompositionRepository,
    private val healthConnectRepository: HealthConnectRepository,
    private val phoneProfileDataSource: PhoneProfileDataSource,
) : ViewModel() {

    private val form = MutableStateFlow(ProfileFormState())

    val uiState: StateFlow<ProfileFormState> = form.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileFormState(),
    )

    /** Historique complet, de la plus récente à la plus ancienne mesure. */
    val entries: StateFlow<List<BodyMeasurementEntity>> = bodyCompositionRepository.observeAll()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    /** Brouillon en cours d'édition (null = aucun dialog ouvert). */
    val draft = MutableStateFlow<EntryDraft?>(null)

    /** Note du dernier enregistrement/suppression de mesure. */
    val entryNote = MutableStateFlow<String?>(null)

    /** Permissions d'écriture Santé Connect (demandées au besoin, à l'enregistrement). */
    val bodyWritePermissions: Set<String> = healthConnectRepository.bodyWritePermissions

    /**
     * Vrai quand des types de la dernière mesure n'ont pas pu être écrits faute
     * de permission : l'écran déclenche alors le popup Santé Connect, et une
     * fois accordées, la mesure est complétée (écriture idempotente via
     * clientRecordId — jamais de doublon).
     */
    val writePermissionNeeded = MutableStateFlow(false)

    private var lastSavedEntryId: Long? = null

    /** Après le popup : complète dans Santé Connect les types devenus permis. */
    fun onWritePermissionResult() {
        writePermissionNeeded.value = false
        val id = lastSavedEntryId ?: return
        viewModelScope.launch {
            try {
                val entity = bodyCompositionRepository.byId(id) ?: return@launch
                val result = runCatching {
                    healthConnectRepository.writeBodyEntry(
                        HealthConnectRepository.BodyEntry(
                            timestampMillis = entity.timestampMillis,
                            weightKg = entity.weightKg,
                            heightCm = entity.heightCm,
                            bodyFatPercent = entity.bodyFatPercent,
                            boneMassKg = entity.boneMassKg,
                        ),
                        idBase = "suivi-body-${entity.id}",
                    )
                }.onFailure {
                    SuiviLog.w(TAG, "complétion Santé Connect impossible : ${it.message}")
                }.getOrNull() ?: run {
                    entryNote.value = "Santé Connect indisponible : complétion impossible pour le moment."
                    return@launch
                }
                if (result.written.isNotEmpty()) {
                    bodyCompositionRepository.save(entity.copy(writtenToHealthConnect = true))
                }
                entryNote.value = buildString {
                    append("Mesure complétée dans Santé Connect.")
                    if (result.written.isNotEmpty()) {
                        append(" Écrits : ${result.written.joinToString()}.")
                    }
                    if (result.skipped.isNotEmpty()) {
                        append(" Toujours ignorés : ${result.skipped.joinToString()}.")
                    }
                }
            } catch (e: Exception) {
                SuiviLog.e(TAG, "échec de complétion Santé Connect après permissions", e)
            }
        }
    }

    init {
        seedFromSavedProfile()
    }

    /** Amorçage unique du formulaire (âge/sexe) depuis le profil enregistré. */
    private fun seedFromSavedProfile() {
        viewModelScope.launch {
            val saved = profileRepository.profile.firstOrNull() ?: return@launch
            form.update { current ->
                if (current.ageYears.isNotBlank()) {
                    current
                } else {
                    current.copy(
                        ageYears = saved.ageYears.toString(),
                        sex = saved.sex,
                    )
                }
            }
        }
    }

    /**
     * Synchronisation depuis Santé Connect : ouvre un brouillon de nouvelle
     * mesure pré-rempli avec les valeurs les plus récentes (poids, taille,
     * masse grasse) à l'horodatage du présent. L'utilisateur valide ensuite
     * dans le dialog ; aucun écrasement silencieux.
     */
    fun syncFromHealthConnect() {
        viewModelScope.launch {
            try {
                val measurements = healthConnectRepository.readLatestBodyMeasurements()
                if (measurements == null) {
                    form.update { it.copy(syncNote = "Aucune donnée corporelle disponible dans Santé Connect.") }
                    return@launch
                }
                draft.value = EntryDraft(
                    timestampMillis = System.currentTimeMillis(),
                    weightKg = format(measurements.weightKg),
                    heightCm = format(measurements.heightCm),
                    bodyFatPercent = format(measurements.bodyFatPercent),
                )
                form.update {
                    it.copy(
                        syncNote = "Santé Connect : valeurs proposées dans une nouvelle mesure à valider.",
                        error = null,
                    )
                }
            } catch (e: Exception) {
                SuiviLog.w(TAG, "synchro données corporelles impossible : ${e.message}")
                form.update { it.copy(syncNote = "Synchro Santé Connect impossible : ${e.message}") }
            }
        }
    }

    fun onAgeChange(value: String) = form.update {
        it.copy(ageYears = value.filter { c -> c.isDigit() }, saved = false, error = null)
    }

    fun onSexChange(sex: Sex) = form.update { it.copy(sex = sex, saved = false) }

    /**
     * Âge depuis le profil du téléphone (ContactsContract.Profile) — Santé
     * Connect n'expose aucune date de naissance. Calcul approximé sur l'année.
     */
    fun importAgeFromPhone() {
        val birthYear = phoneProfileDataSource.birthYear()
        if (birthYear == null) {
            form.update {
                it.copy(
                    error = "Date de naissance absente du profil du téléphone : saisissez votre âge.",
                    saved = false,
                )
            }
            return
        }
        val age = java.time.LocalDate.now().year - birthYear
        form.update {
            it.copy(ageYears = age.coerceAtLeast(0).toString(), saved = false, error = null)
        }
    }

    fun onPhoneProfilePermissionDenied() = form.update {
        it.copy(
            error = "Permission Contacts refusée : l'âge ne peut pas être importé du téléphone.",
            saved = false,
        )
    }

    fun save() {
        val current = form.value
        viewModelScope.launch {
            try {
                val existing = profileRepository.profile.firstOrNull()
                if (existing == null) {
                    form.update {
                        it.copy(
                            error = "Ajoutez d'abord une mesure (bouton +) : poids et taille viennent de la dernière entrée.",
                        )
                    }
                    return@launch
                }
                val age = current.ageYears.toIntOrNull()
                if (age == null || age <= 0) {
                    form.update { it.copy(error = "Âge invalide.") }
                    return@launch
                }
                profileRepository.save(existing.copy(ageYears = age, sex = current.sex))
                form.update { it.copy(saved = true, error = null) }
            } catch (e: Exception) {
                SuiviLog.e(TAG, "échec d'enregistrement du profil", e)
                form.update { it.copy(error = "échec d'enregistrement : ${e.message}") }
            }
        }
    }

    fun openDraft(id: Long?) {
        viewModelScope.launch {
            entryNote.value = null
            val entity = id?.let { runCatching { bodyCompositionRepository.byId(it) }.getOrNull() }
            draft.value = if (entity != null) {
                EntryDraft(
                    id = entity.id,
                    timestampMillis = entity.timestampMillis,
                    weightKg = format(entity.weightKg),
                    heightCm = format(entity.heightCm),
                    bodyFatPercent = format(entity.bodyFatPercent),
                    musclePercent = format(entity.musclePercent),
                    boneMassKg = format(entity.boneMassKg),
                    waterPercent = format(entity.waterPercent),
                )
            } else {
                EntryDraft(timestampMillis = System.currentTimeMillis())
            }
        }
    }

    fun onDraftChange(transform: (EntryDraft) -> EntryDraft) {
        draft.value = draft.value?.let(transform)
    }

    fun dismissDraft() {
        draft.value = null
    }

    /**
     * Enregistrement d'une mesure : stockage local, écriture Santé Connect des
     * types officiels, puis mise à jour du profil (le BMR utilise le poids et
     * la masse grasse de la dernière mesure).
     */
    fun saveEntry(draft: EntryDraft) {
        val timestamp = draft.timestampMillis
        val fields = listOf(
            draft.weightKg,
            draft.heightCm,
            draft.bodyFatPercent,
            draft.musclePercent,
            draft.boneMassKg,
            draft.waterPercent,
        )
        if (fields.any { DecimalInput.hasForbiddenCharacters(it) }) {
            entryNote.value =
                "Format refusé : chiffres et virgule décimale uniquement (ex. 24,5) — sans point ni espace."
            return
        }
        val weight = parse(draft.weightKg)
        val height = parse(draft.heightCm)
        val bodyFat = parse(draft.bodyFatPercent)
        val muscle = parse(draft.musclePercent)
        val bone = parse(draft.boneMassKg)
        val water = parse(draft.waterPercent)
        if (weight == null && height == null && bodyFat == null && muscle == null && bone == null && water == null) {
            entryNote.value = "Aucune valeur saisie."
            return
        }
        if (bodyFat != null && (bodyFat < 2.0 || bodyFat > 60.0)) {
            entryNote.value = "Masse grasse : pourcentage entre 2 et 60."
            return
        }
        if (muscle != null && (muscle < 10.0 || muscle > 70.0)) {
            entryNote.value = "Masse musculaire : pourcentage entre 10 et 70."
            return
        }
        if (bone != null && (bone < 1.0 || bone > 6.0)) {
            entryNote.value = "Masse osseuse : entre 1 et 6 kg."
            return
        }
        if (water != null && (water < 30.0 || water > 75.0)) {
            entryNote.value = "Eau : pourcentage entre 30 et 75."
            return
        }
        if ((weight != null && weight <= 0.0) || (height != null && height <= 0.0)) {
            entryNote.value = "Poids et taille doivent être positifs."
            return
        }
        viewModelScope.launch {
            try {
                val entity = BodyMeasurementEntity(
                    id = draft.id ?: 0,
                    timestampMillis = timestamp,
                    weightKg = weight,
                    heightCm = height,
                    bodyFatPercent = bodyFat,
                    musclePercent = muscle,
                    boneMassKg = bone,
                    waterPercent = water,
                )
                val savedId = bodyCompositionRepository.save(entity)

                // Écriture Santé Connect tolérante : une indisponibilité HC ne
                // remet pas en cause l'enregistrement local (déjà effectué) ni
                // la mise à jour du profil ; le message dit exactement ce qui
                // a été écrit et ce qui ne l'a pas été.
                val writeResult = runCatching {
                    healthConnectRepository.writeBodyEntry(
                        HealthConnectRepository.BodyEntry(
                            timestampMillis = timestamp,
                            weightKg = weight,
                            heightCm = height,
                            bodyFatPercent = bodyFat,
                            boneMassKg = bone,
                        ),
                        // clientRecordId stable = id local : modifier la mesure
                        // (même en changeant sa date) met à jour les mêmes
                        // enregistrements HC au lieu d'en créer de nouveaux.
                        idBase = "suivi-body-$savedId",
                    )
                }.onFailure {
                    SuiviLog.w(TAG, "écriture Santé Connect impossible (mesure locale conservée) : ${it.message}")
                }.getOrNull()

                var finalId = savedId
                if (writeResult?.written?.isNotEmpty() == true) {
                    finalId = bodyCompositionRepository.save(
                        entity.copy(id = savedId, writtenToHealthConnect = true),
                    )
                }
                if (writeResult?.skipped?.isNotEmpty() == true) {
                    writePermissionNeeded.value = true
                    lastSavedEntryId = finalId
                }

                updateProfileFromEntry(entity)

                entryNote.value = buildString {
                    append(if (draft.id == null) "Mesure ajoutée." else "Mesure modifiée.")
                    when {
                        writeResult == null ->
                            append(" Santé Connect indisponible : écriture différée à la prochaine mesure.")
                        writeResult.written.isNotEmpty() ->
                            append(" Écrite dans Santé Connect : ${writeResult.written.joinToString()}.")
                    }
                    if (writeResult?.skipped?.isNotEmpty() == true) {
                        append(" Ignorés (permission manquante) : ${writeResult.skipped.joinToString()}.")
                    }
                }
                this@ProfileViewModel.draft.value = null
                SuiviLog.i(
                    TAG,
                    "mesure id=$finalId enregistrée (types écrits=${writeResult?.written?.size ?: 0}, ignorés=${writeResult?.skipped?.size ?: 0})",
                )
            } catch (e: Exception) {
                SuiviLog.e(TAG, "échec d'enregistrement de la mesure", e)
                entryNote.value = "échec d'enregistrement : ${e.message}"
            }
        }
    }

    /** Le profil (poids, taille, MG) suit la dernière mesure : BMR cohérent. */
    private suspend fun updateProfileFromEntry(entity: BodyMeasurementEntity) {
        try {
            val existing = profileRepository.profile.firstOrNull()
            val age = form.value.ageYears.toIntOrNull()
            if (existing == null) {
                if (entity.weightKg != null && entity.heightCm != null && age != null && age > 0) {
                    profileRepository.save(
                        Profile(
                            weightKg = entity.weightKg ?: return,
                            heightCm = entity.heightCm ?: return,
                            ageYears = age,
                            sex = form.value.sex,
                            bodyFatPercent = entity.bodyFatPercent,
                            musclePercent = entity.musclePercent,
                            boneMassKg = entity.boneMassKg,
                            waterPercent = entity.waterPercent,
                        ),
                    )
                }
                return
            }
            profileRepository.save(
                existing.copy(
                    weightKg = entity.weightKg ?: existing.weightKg,
                    heightCm = entity.heightCm ?: existing.heightCm,
                    bodyFatPercent = entity.bodyFatPercent ?: existing.bodyFatPercent,
                    musclePercent = entity.musclePercent ?: existing.musclePercent,
                    boneMassKg = entity.boneMassKg ?: existing.boneMassKg,
                    waterPercent = entity.waterPercent ?: existing.waterPercent,
                ),
            )
        } catch (e: Exception) {
            SuiviLog.w(TAG, "profil non mis à jour depuis la mesure : ${e.message}")
        }
    }

    /** Suppression locale : la copie déjà écrite dans Santé Connect reste. */
    fun deleteEntry(id: Long) {
        viewModelScope.launch {
            try {
                bodyCompositionRepository.delete(id)
                entryNote.value = "Mesure supprimée localement (copie Santé Connect conservée)."
            } catch (e: Exception) {
                SuiviLog.e(TAG, "échec de suppression de la mesure", e)
                entryNote.value = "échec de suppression : ${e.message}"
            }
        }
    }

    private fun MutableStateFlow<ProfileFormState>.update(
        transform: (ProfileFormState) -> ProfileFormState,
    ) {
        value = transform(value)
    }

    private fun parse(value: String): Double? = DecimalInput.parse(value)

    /** Affichage au format app : virgule décimale (cf. DecimalInput). */
    private fun format(value: Double?): String = when {
        value == null -> ""
        value == value.toLong().toDouble() -> value.toLong().toString()
        else -> value.toString().replace('.', ',')
    }

    private companion object {
        const val TAG = "ProfileVM"
    }
}
