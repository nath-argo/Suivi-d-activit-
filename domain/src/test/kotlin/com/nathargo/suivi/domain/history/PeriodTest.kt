package com.nathargo.suivi.domain.history

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PeriodTest {

    private val reference = LocalDate.of(2026, 12, 6)

    @Test
    fun `jour = le jour de l'ancre`() {
        assertEquals(reference..reference, Period.DAY.range(reference))
    }

    @Test
    fun `semaine = lundi à dimanche de la semaine de l'ancre`() {
        assertEquals(
            LocalDate.of(2026, 11, 30)..LocalDate.of(2026, 12, 6),
            Period.WEEK.range(reference),
        )
        val monday = LocalDate.of(2026, 12, 7)
        assertEquals(
            LocalDate.of(2026, 12, 7)..LocalDate.of(2026, 12, 13),
            Period.WEEK.range(monday),
        )
    }

    @Test
    fun `mois = mois civil de l'ancre`() {
        assertEquals(
            LocalDate.of(2026, 12, 1)..LocalDate.of(2026, 12, 31),
            Period.MONTH.range(reference),
        )
        assertEquals(
            LocalDate.of(2026, 2, 1)..LocalDate.of(2026, 2, 28),
            Period.MONTH.range(LocalDate.of(2026, 2, 15)),
        )
    }

    @Test
    fun `annee = année civile de l'ancre`() {
        assertEquals(
            LocalDate.of(2026, 1, 1)..LocalDate.of(2026, 12, 31),
            Period.YEAR.range(reference),
        )
        assertEquals(
            LocalDate.of(2024, 1, 1)..LocalDate.of(2024, 12, 31),
            Period.YEAR.range(LocalDate.of(2024, 7, 4)),
        )
    }

    @Test
    fun `fenêtres glissantes 3 et 6 mois`() {
        assertEquals(reference.minusMonths(3).plusDays(1)..reference, Period.THREE_MONTHS.range(reference))
        assertEquals(reference.minusMonths(6).plusDays(1)..reference, Period.SIX_MONTHS.range(reference))
    }

    @Test
    fun `nombre de jours`() {
        assertEquals(1, Period.DAY.dayCount(reference))
        assertEquals(7, Period.WEEK.dayCount(reference))
        assertEquals(31, Period.MONTH.dayCount(reference))
        assertEquals(366, Period.YEAR.dayCount(LocalDate.of(2024, 12, 6)))
    }

    @Test
    fun `déplacement d'ancre par période`() {
        assertEquals(LocalDate.of(2026, 12, 7), Period.DAY.shift(reference, 1))
        assertEquals(LocalDate.of(2026, 12, 5), Period.DAY.shift(reference, -1))
        assertEquals(LocalDate.of(2026, 12, 13), Period.WEEK.shift(reference, 1))
        assertEquals(LocalDate.of(2027, 1, 6), Period.MONTH.shift(reference, 1))
        assertEquals(LocalDate.of(2027, 12, 6), Period.YEAR.shift(reference, 1))
        assertEquals(LocalDate.of(2026, 9, 6), Period.THREE_MONTHS.shift(reference, -1))
        assertEquals(LocalDate.of(2026, 6, 6), Period.SIX_MONTHS.shift(reference, -1))
    }
}
