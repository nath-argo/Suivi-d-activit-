package com.nathargo.suivi.domain.model

enum class Sex { MALE, FEMALE }

data class Profile(
    val weightKg: Double,
    val heightCm: Double,
    val ageYears: Int,
    val sex: Sex,
    val bodyFatPercent: Double? = null,
) {
    init {
        require(weightKg > 0.0) { "poids doit être > 0 kg" }
        require(heightCm > 0.0) { "taille doit être > 0 cm" }
        require(ageYears >= 0) { "âge doit être >= 0" }
        bodyFatPercent?.let {
            require(it in 2.0..60.0) { "% de masse grasse hors plage plausible [2 ; 60] : $it" }
        }
    }

    val leanBodyMassKg: Double?
        get() = bodyFatPercent?.let { weightKg * (1.0 - it / 100.0) }
}
