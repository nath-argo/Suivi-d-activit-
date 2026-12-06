package com.nathargo.suivi.domain.results

/**
 * Hiérarchie de fiabilité des sources (CDC D10, version simplifiée V0.2.5).
 *
 * Principe : pour un même type de donnée et une même plage horaire, une seule
 * source est retenue comme référence — jamais de somme de deux sources, jamais
 * de double comptage (constat écran Sources : Google Fit et Santé Connect
 * publient les mêmes pas / distance / calories de marche).
 *
 * Ordre de référence pour les données de marche (pas, distance, calories),
 * précisé par l'utilisateur, à affiner à l'écran Sources (test de fusion D8) :
 * 1. montre (paquets « wear ») ;
 * 2. bracelet ;
 * 3. application du téléphone (Google Fit, puis hub Santé Connect) ;
 * 4. coach / app tierce (Decathlon Coach) — réservée aux sessions sportives.
 *
 * Hiérarchie consultable et modifiable : cette liste est la seule référence de
 * la couche résultat (règle pure, testée).
 */
object SourceHierarchy {

    /** Candidats de référence pour les données de marche, par ordre de priorité. */
    val WALKING_REFERENCE_ORIGINS: List<String> = listOf(
        "com.google.android.apps.fitness", // Google Fit (compteur du téléphone)
        "com.google.android.apps.healthdata", // hub Santé Connect / Google Health
        "com.google.android.gms", // services Google Play (écritures Google Fit)
    )

    /** Retourne la première origine disponible selon la hiérarchie, sinon null. */
    fun referenceOrigin(availableOrigins: Collection<String>): String? =
        WALKING_REFERENCE_ORIGINS.firstOrNull { it in availableOrigins }

    /**
     * Retourne l'unique origine à retenir parmi des enregistrements groupés par
     * paquet : la plus haute dans la hiérarchie, sans fusion ni somme.
     * Les origines inconnues passent après les candidats déclarés (ordre alpha).
     */
    fun pickOrigin(originsWithData: Set<String>): String? {
        if (originsWithData.isEmpty()) return null
        val watch = originsWithData.firstOrNull { it.contains("wear") }
        if (watch != null) return watch
        return referenceOrigin(originsWithData) ?: originsWithData.min()
    }
}
