package com.nathargo.suivi.domain.steps

import java.time.LocalDate

/**
 * Pas du jour à partir du compteur cumulatif du téléphone (TYPE_STEP_COUNTER :
 * pas depuis le dernier redémarrage). Référence remise à zéro au changement de jour.
 * Idempotent : même entrée ⇒ même sortie, aucun recalcul qui doublerait les pas.
 */
object DailySteps {

    /**
     * @param cumulativeSinceBoot valeur brute du capteur (pas depuis redémarrage)
     * @param baseline valeur du capteur retenue comme référence du jour courant
     * @param baselineDate jour auquel la référence a été posée (null = aucune référence)
     * @return pas du jour, nouvelle référence
     */
    fun today(
        cumulativeSinceBoot: Int,
        baseline: Int,
        baselineDate: LocalDate?,
        today: LocalDate,
    ): Pair<Int, Int> {
        require(cumulativeSinceBoot >= 0) { "compteur cumulatif doit être >= 0" }
        return if (baselineDate != null && baselineDate == today && baseline <= cumulativeSinceBoot) {
            cumulativeSinceBoot - baseline to baseline
        } else {
            0 to cumulativeSinceBoot
        }
    }
}
