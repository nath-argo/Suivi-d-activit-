package com.nathargo.suivi.domain.results

/**
 * Déduplication des séances importées (retour utilisateur V1.20) : une même
 * activité peut être écrite dans Santé Connect par plusieurs applications
 * (téléphone, Google Fit, Google Health…) — trois lignes commençant à 15:29
 * pour un seul entraînement, par exemple.
 *
 * Règle (fonction pure, testée) :
 * - deux séances qui se chevauchent sur au moins 50 % de la plus courte sont
 *   considérées comme le même événement (constat réel : mêmes horaires, même
 *   activité, provenances différentes) ;
 * - dans un groupe de doublons, on conserve la séance la plus longue, puis la
 *   plus fiable selon la hiérarchie des sources (SourceHierarchy), puis l'id
 *   le plus petit (déterminisme) ;
 * - jamais de fusion de valeurs : la séance retenue est affichée telle quelle
 *   (provenance conservée, CDC §0), les autres disparaissent des listes.
 */
object SessionDeduplication {

    /** Part de chevauchement (de la séance la plus courte) plafonnant un doublon. */
    const val DUPLICATE_OVERLAP_RATIO: Double = 0.5

    /** Fenêtre horaire minimale nécessaire au rapprochement de deux séances. */
    data class SessionWindow(
        val id: String,
        val dataOrigin: String,
        val startMillis: Long,
        val endMillis: Long,
    ) {
        val durationMillis: Long get() = (endMillis - startMillis).coerceAtLeast(0L)
    }

    /** Vrai si les deux fenêtres se recouvrent de [DUPLICATE_OVERLAP_RATIO] au moins. */
    fun duplicate(first: SessionWindow, second: SessionWindow): Boolean {
        val overlap = minOf(first.endMillis, second.endMillis) -
            maxOf(first.startMillis, second.startMillis)
        if (overlap <= 0L) return false
        val shorter = minOf(first.durationMillis, second.durationMillis)
        return shorter > 0L && overlap >= DUPLICATE_OVERLAP_RATIO * shorter
    }

    /** Séance à conserver dans un groupe de doublons (comparateur déterministe). */
    fun preferred(first: SessionWindow, second: SessionWindow): SessionWindow {
        if (first.durationMillis != second.durationMillis) {
            return if (first.durationMillis > second.durationMillis) first else second
        }
        val reference = SourceHierarchy.pickOrigin(setOf(first.dataOrigin, second.dataOrigin))
        if (reference != null) {
            return if (reference == first.dataOrigin) first else second
        }
        return if (first.id <= second.id) first else second
    }

    /** Identifiants des séances à conserver (une seule par groupe de doublons). */
    fun keepIds(windows: List<SessionWindow>): Set<String> {
        if (windows.size <= 1) return windows.map { it.id }.toSet()
        val sorted = windows.sortedWith(compareBy({ it.startMillis }, { it.endMillis }, { it.id }))
        val clusters = mutableListOf<MutableList<SessionWindow>>()
        for (window in sorted) {
            val cluster = clusters.firstOrNull { group -> group.any { duplicate(it, window) } }
            if (cluster != null) cluster += window else clusters.add(mutableListOf(window))
        }
        return clusters.map { group -> group.reduce(::preferred).id }.toSet()
    }

    /**
     * Liste filtrée : seule la séance retenue de chaque groupe de doublons est
     * conservée. [window] extrait la fenêtre horaire (portant l'id) de chaque
     * élément ; l'ordre d'entrée est préservé.
     */
    fun <T> keep(sessions: List<T>, window: (T) -> SessionWindow): List<T> {
        if (sessions.size <= 1) return sessions
        val windows = sessions.map(window)
        val keep = keepIds(windows)
        return sessions.filter { window(it).id in keep }
    }
}
