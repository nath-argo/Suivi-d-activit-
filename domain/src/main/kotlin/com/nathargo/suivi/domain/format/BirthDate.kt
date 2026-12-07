package com.nathargo.suivi.domain.format

/**
 * Analyse d'une date de naissance provenant du profil du téléphone
 * (ContactsContract renvoie plusieurs formats selon la saisie).
 * Année seule extraite quand elle est présente ; « --03-15 » (sans année) = null.
 */
object BirthDate {

    /** « 2001-03-15 » ou « 20010315 ». */
    private val isoYear = Regex("""^\s*(\d{4})""")

    /** « 15/03/2001 », « 15.03.2001 », « 15-03-2001 ». */
    private val trailingYear = Regex("""[/.-](\d{4})\s*$""")

    fun year(raw: String?): Int? {
        val value = raw?.trim().takeUnless { it.isNullOrEmpty() } ?: return null
        isoYear.find(value)?.let { return it.groupValues[1].toInt() }
        trailingYear.find(value)?.let { return it.groupValues[1].toInt() }
        return null
    }
}
