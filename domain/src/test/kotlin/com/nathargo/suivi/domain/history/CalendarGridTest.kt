package com.nathargo.suivi.domain.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CalendarGridTest {

    @Test
    fun `grille de decembre 2026 - 1er un mardi`() {
        val grid = CalendarGrid.monthGrid(LocalDate.of(2026, 12, 15))
        assertEquals(LocalDate.of(2026, 12, 1), grid[0][1])
        assertNull(grid[0][0])
        assertEquals(31, grid.flatten().filterNotNull().size)
        grid.forEach { week -> assertEquals(7, week.size) }
    }

    @Test
    fun `premiere colonne = lundi quand le 1er est lundi`() {
        val grid = CalendarGrid.monthGrid(LocalDate.of(2026, 6, 20))
        assertEquals(LocalDate.of(2026, 6, 1), grid[0][0])
        assertEquals(java.time.DayOfWeek.MONDAY, grid[0][0]!!.dayOfWeek)
    }

    @Test
    fun `mois se terminant un dimanche rempli jusqu'a dimanche`() {
        val grid = CalendarGrid.monthGrid(LocalDate.of(2026, 5, 10))
        val lastWeek = grid.last()
        assertEquals(java.time.DayOfWeek.SUNDAY, lastWeek.last { it != null }!!.dayOfWeek)
    }

    @Test
    fun `en-tetes lundi a dimanche`() {
        assertEquals(listOf("L", "M", "M", "J", "V", "S", "D"), CalendarGrid.weekDayHeaders())
    }
}
