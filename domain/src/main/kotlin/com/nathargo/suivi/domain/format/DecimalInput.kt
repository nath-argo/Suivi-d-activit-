package com.nathargo.suivi.domain.format

/**
 * Règle de saisie numérique de l'app (CDC §0.4) : uniquement des chiffres et
 * une virgule décimale, sans espace ni point — « 24,5 ». Toute autre forme
 * (point décimal, espace, séparateur de milliers, lettre) est refusée : le
 * champ s'affiche en rouge et l'enregistrement est bloqué.
 */
object DecimalInput {

    /** « 24 », « 24,5 », « 0,75 » — la virgule peut être en cours de frappe (« 24, »). */
    private val pattern = Regex("""^\d+(,\d*)?$""")

    /** Vrai si la saisie est vide (neutre) ou au format attendu. */
    fun isValid(raw: String): Boolean = raw.isEmpty() || pattern.matches(raw)

    /** Vrai si la saisie contient au moins un caractère interdit (point, espace…). */
    fun hasForbiddenCharacters(raw: String): Boolean =
        raw.isNotEmpty() && !pattern.matches(raw)

    /** Valeur de la saisie en Double, ou null si le format est refusé. */
    fun parse(raw: String): Double? {
        if (!pattern.matches(raw)) return null
        return raw.replace(',', '.').toDoubleOrNull()
    }
}
