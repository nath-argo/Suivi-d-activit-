package com.nathargo.suivi.domain.history

import java.time.LocalDate
import java.time.YearMonth

/**
 * Grille calendrier d'un mois (vue mensuelle, style Google Fit) :
 * semaines lundi → dimanche, cases vides (null) en début et fin de mois.
 */
object CalendarGrid {

    /** Lignes de semaines du mois de l'ancre ; chaque ligne compte 7 cases (lundi → dimanche). */
    fun monthGrid(anchor: LocalDate): List<List<LocalDate?>> {
        val month = YearMonth.from(anchor)
        val firstDay = month.atDay(1)
        val leadingBlanks = firstDay.dayOfWeek.value - 1
        val cells = mutableListOf<LocalDate?>()
        repeat(leadingBlanks) { cells.add(null) }
        var date = firstDay
        while (!date.isAfter(month.atEndOfMonth())) {
            cells.add(date)
            date = date.plusDays(1)
        }
        while (cells.size % 7 != 0) { cells.add(null) }
        return cells.chunked(7)
    }

    /** Étiquettes d'en-tête de colonnes (lundi → dimanche). */
    fun weekDayHeaders(): List<String> = listOf("L", "M", "M", "J", "V", "S", "D")
}
