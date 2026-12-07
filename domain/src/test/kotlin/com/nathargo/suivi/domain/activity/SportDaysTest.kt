package com.nathargo.suivi.domain.activity

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SportDaysTest {

    private val monday = LocalDate.of(2026, 12, 7)

    @Test
    fun `marche exclue, randonnee comptee comme sport`() {
        val count = SportDays.count(
            listOf(
                SportDays.SessionDay(monday, ActivityType.WALKING),
                SportDays.SessionDay(monday.plusDays(1), ActivityType.HIKING),
                SportDays.SessionDay(monday.plusDays(2), ActivityType.WALKING),
            ),
        )
        assertEquals(1, count)
    }

    @Test
    fun `un jour avec plusieurs seances compte une fois`() {
        val count = SportDays.count(
            listOf(
                SportDays.SessionDay(monday, ActivityType.STRENGTH_TRAINING),
                SportDays.SessionDay(monday, ActivityType.RUNNING),
                SportDays.SessionDay(monday.plusDays(2), ActivityType.STRENGTH_TRAINING),
                SportDays.SessionDay(monday.plusDays(5), ActivityType.STRENGTH_TRAINING),
            ),
        )
        assertEquals(3, count)
    }

    @Test
    fun `marche et sport le meme jour compte comme jour de sport`() {
        val count = SportDays.count(
            listOf(
                SportDays.SessionDay(monday, ActivityType.WALKING),
                SportDays.SessionDay(monday, ActivityType.RUNNING),
            ),
        )
        assertEquals(1, count)
    }
}
