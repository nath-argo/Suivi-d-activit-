package com.nathargo.suivi.domain.history

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PeriodTest {

    private val reference = LocalDate.of(2026, 12, 6)

    @Test
    fun `fenetres glissantes`() {
        assertEquals(reference..reference, Period.DAY.range(reference))
        assertEquals(reference.minusDays(6)..reference, Period.WEEK.range(reference))
        assertEquals(reference.minusDays(29)..reference, Period.MONTH.range(reference))
        assertEquals(reference.minusMonths(3).plusDays(1)..reference, Period.THREE_MONTHS.range(reference))
        assertEquals(reference.minusMonths(6).plusDays(1)..reference, Period.SIX_MONTHS.range(reference))
        assertEquals(reference.minusYears(1).plusDays(1)..reference, Period.YEAR.range(reference))
    }

    @Test
    fun `nombre de jours`() {
        assertEquals(1, Period.DAY.dayCount(reference))
        assertEquals(7, Period.WEEK.dayCount(reference))
        assertEquals(30, Period.MONTH.dayCount(reference))
        assertEquals(365, Period.YEAR.dayCount(LocalDate.of(2025, 12, 6)))
    }
}
