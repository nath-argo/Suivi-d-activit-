package com.nathargo.suivi.domain.results

/**
 * Règle d'arbitrage de la ligne du jour (D10) : une seule source de référence
 * à la fois, jamais de somme. Santé Connect est prioritaire tant que sa ligne
 * est fraîche (le rafraîchissement périodique la réécrit dès qu'il y a des
 * données) ; si la ligne n'est plus mise à jour pendant la fenêtre de
 * fraîcheur, Santé Connect n'a rien de plus récent et le podomètre du
 * téléphone reprend le comptage — sinon les indicateurs du jour restent
 * figés toute la journée. Quand Santé Connect republie, il reprend la main.
 */
object DayLinePolicy {

    /**
     * Vrai si la ligne du jour d'origine Santé Connect doit encore bloquer le
     * recalcul téléphone : ligne rafraîchie depuis moins de [freshWindowMillis].
     * Une ligne jamais datée (0) est traitée comme obsolète.
     */
    fun healthConnectLineIsFresh(
        updatedAtMillis: Long,
        nowMillis: Long,
        freshWindowMillis: Long,
    ): Boolean {
        if (freshWindowMillis <= 0) return false
        if (updatedAtMillis <= 0L) return false
        val age = nowMillis - updatedAtMillis
        if (age < 0) return true
        return age < freshWindowMillis
    }
}
