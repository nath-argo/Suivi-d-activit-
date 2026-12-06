package com.nathargo.suivi.data.profile

import android.content.Context
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nathargo.suivi.domain.model.Profile
import com.nathargo.suivi.domain.model.Sex
import com.nathargo.suivi.log.SuiviLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.profileDataStore by preferencesDataStore(name = "profil")

/**
 * Profil utilisateur persisté (V0, CDC §3.3). Le % de masse grasse est optionnel :
 * absent ⇒ composition ignorée silencieusement dans les formules (CDC §3.2).
 */
@Singleton
class ProfileRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val weight = doublePreferencesKey("poids_kg")
        val height = doublePreferencesKey("taille_cm")
        val age = intPreferencesKey("age_ans")
        val sex = stringPreferencesKey("sexe")
        val bodyFat = doublePreferencesKey("masse_grasse_pct")
        val muscle = doublePreferencesKey("masse_musculaire_pct")
        val boneMass = doublePreferencesKey("masse_osseuse_kg")
        val water = doublePreferencesKey("eau_pct")
    }

    val profile: Flow<Profile?> = context.profileDataStore.data
        .catch { throwable ->
            if (throwable is IOException) {
                SuiviLog.e(TAG, "lecture DataStore profil impossible, valeur vide retournée", throwable)
                emit(emptyPreferences())
            } else {
                throw throwable
            }
        }
        .map { prefs ->
            val weight = prefs[Keys.weight]
            val height = prefs[Keys.height]
            val age = prefs[Keys.age]
            val sex = prefs[Keys.sex]
            if (weight == null || height == null || age == null || sex == null) {
                null
            } else {
                runCatching {
                    Profile(
                        weightKg = weight,
                        heightCm = height,
                        ageYears = age,
                        sex = Sex.valueOf(sex),
                        bodyFatPercent = prefs[Keys.bodyFat],
                        musclePercent = prefs[Keys.muscle],
                        boneMassKg = prefs[Keys.boneMass],
                        waterPercent = prefs[Keys.water],
                    )
                }.onFailure {
                    SuiviLog.e(TAG, "profil persisté invalide, ignoré", it)
                }.getOrNull()
            }
        }

    suspend fun save(profile: Profile) {
        try {
            context.profileDataStore.edit { prefs ->
                prefs[Keys.weight] = profile.weightKg
                prefs[Keys.height] = profile.heightCm
                prefs[Keys.age] = profile.ageYears
                prefs[Keys.sex] = profile.sex.name
                profile.bodyFatPercent?.let { prefs[Keys.bodyFat] = it } ?: prefs.remove(Keys.bodyFat)
                profile.musclePercent?.let { prefs[Keys.muscle] = it } ?: prefs.remove(Keys.muscle)
                profile.boneMassKg?.let { prefs[Keys.boneMass] = it } ?: prefs.remove(Keys.boneMass)
                profile.waterPercent?.let { prefs[Keys.water] = it } ?: prefs.remove(Keys.water)
            }
            SuiviLog.i(TAG, "profil enregistré (poids=${profile.weightKg} kg, MG=${profile.bodyFatPercent ?: "non renseigné"})")
        } catch (io: IOException) {
            SuiviLog.e(TAG, "échec d'enregistrement du profil", io)
            throw io
        }
    }

    /**
     * Pré-remplissage depuis Health Connect : ne modifie que les champs encore
     * vides (poids, taille, masse grasse). Ne surcharge jamais une saisie manuelle.
     */
    suspend fun prefillFromHealthConnect(weightKg: Double?, heightCm: Double?, bodyFatPercent: Double?) {
        if (weightKg == null && heightCm == null && bodyFatPercent == null) return
        try {
            var filled = false
            context.profileDataStore.edit { prefs ->
                if (weightKg != null && prefs[Keys.weight] == null) {
                    prefs[Keys.weight] = weightKg
                    filled = true
                }
                if (heightCm != null && prefs[Keys.height] == null) {
                    prefs[Keys.height] = heightCm
                    filled = true
                }
                if (bodyFatPercent != null && prefs[Keys.bodyFat] == null) {
                    prefs[Keys.bodyFat] = bodyFatPercent
                    filled = true
                }
            }
            if (filled) {
                SuiviLog.i(TAG, "profil pré-rempli depuis Health Connect (poids=$weightKg, taille=$heightCm, MG=$bodyFatPercent)")
            }
        } catch (io: IOException) {
            SuiviLog.e(TAG, "échec de pré-remplissage du profil", io)
        }
    }

    private companion object {
        const val TAG = "ProfileRepo"
    }
}
