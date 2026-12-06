package com.nathargo.suivi.domain.activity

import java.time.LocalDate

/**
 * Jours de sport pratiqués dans la semaine (lundi → dimanche) : on compte les
 * jours ayant au moins une session d'un type sportif, la marche et la
 * randonnée étant exclues (demande utilisateur, hors D4 marche quotidienne).
 */
object SportDays {

    data class SessionDay(val date: LocalDate, val type: ActivityType)

    fun count(sessions: List<SessionDay>): Int =
        sessions.filter { it.type.isSport }.map { it.date }.toSet().size
}
