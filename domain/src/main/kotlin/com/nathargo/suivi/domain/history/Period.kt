package com.nathargo.suivi.domain.history

import java.time.LocalDate

/**
 * Périodes de navigation (CDC D9, avancée en V0.2) : fenêtres glissantes
 * terminées à la date de référence, comme Google Fit.
 */
enum class Period(val label: String) {
    DAY("Jour"),
    WEEK("Semaine"),
    MONTH("Mois"),
    THREE_MONTHS("3 mois"),
    SIX_MONTHS("6 mois"),
    YEAR("Année");

    /** Fenêtre [début ; fin] fermée, fin = date de référence. */
    fun range(reference: LocalDate): ClosedRange<LocalDate> = when (this) {
        DAY -> reference..reference
        WEEK -> reference.minusDays(6)..reference
        MONTH -> reference.minusDays(29)..reference
        THREE_MONTHS -> reference.minusMonths(3).plusDays(1)..reference
        SIX_MONTHS -> reference.minusMonths(6).plusDays(1)..reference
        YEAR -> reference.minusYears(1).plusDays(1)..reference
    }

    fun dayCount(reference: LocalDate): Int =
        (range(reference).endInclusive.toEpochDay() - range(reference).start.toEpochDay() + 1).toInt()
}
