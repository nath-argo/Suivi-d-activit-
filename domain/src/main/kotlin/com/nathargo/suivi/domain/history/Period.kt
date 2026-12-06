package com.nathargo.suivi.domain.history

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/*
 * Note API : ce module ne doit utiliser que des API java.time de Java 8.
 * LocalDate.datesUntil (Java 9) n'existe pas sur Android < 34 et fermerait
 * l'application à l'ouverture des écrans de détail (crash NoSuchMethodError).
 */

/**
 * Périodes de navigation (CDC D9) : sémantique calendrier civil, comme Google Fit.
 * - DAY : le jour de l'ancre ;
 * - WEEK : lundi → dimanche de la semaine de l'ancre ;
 * - MONTH : mois civil de l'ancre (vue calendrier) ;
 * - YEAR : année civile de l'ancre (12 barres mensuelles) ;
 * - THREE_MONTHS / SIX_MONTHS : fenêtres glissantes terminées à l'ancre.
 *
 * L'ancre (anchor) est la date de référence du détail : elle se déplace avec les
 * flèches précédent/suivant et le sélecteur de date, et reçoit le drill-down
 * depuis les barres de graphique.
 */
enum class Period(val label: String) {
    DAY("Jour"),
    WEEK("Semaine"),
    MONTH("Mois"),
    THREE_MONTHS("3 mois"),
    SIX_MONTHS("6 mois"),
    YEAR("Année");

    /** Fenêtre [début ; fin] fermée, ancre incluse. */
    fun range(anchor: LocalDate): ClosedRange<LocalDate> = when (this) {
        DAY -> anchor..anchor
        WEEK -> anchor.with(DayOfWeek.MONDAY)..anchor.with(DayOfWeek.MONDAY).plusDays(6)
        MONTH -> YearMonth.from(anchor).atDay(1)..YearMonth.from(anchor).atEndOfMonth()
        THREE_MONTHS -> anchor.minusMonths(3).plusDays(1)..anchor
        SIX_MONTHS -> anchor.minusMonths(6).plusDays(1)..anchor
        YEAR -> anchor.withDayOfYear(1)..anchor.withDayOfYear(1).plusYears(1).minusDays(1)
    }

    fun dayCount(anchor: LocalDate): Int =
        (range(anchor).endInclusive.toEpochDay() - range(anchor).start.toEpochDay() + 1).toInt()

    /** Déplace l'ancre d'un cran dans la période (direction +1 = suivant, -1 = précédent). */
    fun shift(anchor: LocalDate, direction: Int): LocalDate {
        val step = if (direction >= 0) 1 else -1
        return when (this) {
            DAY -> anchor.plusDays(step.toLong())
            WEEK -> anchor.plusWeeks(step.toLong())
            MONTH -> anchor.plusMonths(step.toLong())
            THREE_MONTHS -> anchor.plusMonths(3 * step.toLong())
            SIX_MONTHS -> anchor.plusMonths(6 * step.toLong())
            YEAR -> anchor.plusYears(step.toLong())
        }
    }
}
