package com.nathargo.suivi.domain.activity

import java.time.LocalDate

/**
 * Jours de sport pratiqués dans la semaine (lundi → dimanche) : on compte les
 * jours ayant au moins une session d'un type sportif, la marche quotidienne
 * seule étant exclue (la randonnée compte comme sport — demande utilisateur).
 */
object SportDays {

    data class SessionDay(val date: LocalDate, val type: ActivityType)

    fun count(sessions: List<SessionDay>): Int =
        sessions.filter { it.type.isSport }.map { it.date }.toSet().size
}
