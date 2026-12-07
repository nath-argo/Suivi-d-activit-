package com.nathargo.suivi.domain.model

enum class Sex { MALE, FEMALE }

data class Profile(
    val weightKg: Double,
    val heightCm: Double,
    val ageYears: Int,
    val sex: Sex,
    val bodyFatPercent: Double? = null,
    val musclePercent: Double? = null,
    val boneMassKg: Double? = null,
    val waterPercent: Double? = null,
) {
    init {
        require(weightKg > 0.0) { "poids doit être > 0 kg" }
        require(heightCm > 0.0) { "taille doit être > 0 cm" }
        require(ageYears >= 0) { "âge doit être >= 0" }
        bodyFatPercent?.let {
            require(it in 2.0..60.0) { "% de masse grasse hors plage plausible [2 ; 60] : $it" }
        }
        musclePercent?.let {
            require(it in 10.0..70.0) { "% de masse musculaire hors plage plausible [10 ; 70] : $it" }
        }
        boneMassKg?.let {
            require(it in 1.0..6.0) { "masse osseuse hors plage plausible [1 ; 6] kg : $it" }
        }
        waterPercent?.let {
            require(it in 30.0..75.0) { "% d'eau hors plage plausible [30 ; 75] : $it" }
        }
    }

    val leanBodyMassKg: Double?
        get() = bodyFatPercent?.let { weightKg * (1.0 - it / 100.0) }
}
