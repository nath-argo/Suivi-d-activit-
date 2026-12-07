package com.nathargo.suivi.domain.results

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DayLinePolicyTest {

    private val window = 10 * 60_000L

    @Test
    fun `ligne rafraichie recemment reste fraiche`() {
        val now = 1_000_000L
        assertTrue(DayLinePolicy.healthConnectLineIsFresh(now - 60_000L, now, window))
    }

    @Test
    fun `ligne agee d'exactement la fenetre est obsolete`() {
        val now = 1_000_000L
        assertFalse(DayLinePolicy.healthConnectLineIsFresh(now - window, now, window))
    }

    @Test
    fun `ligne depassant la fenetre est obsolete - telephone reprend la main`() {
        val now = 1_000_000L
        assertFalse(DayLinePolicy.healthConnectLineIsFresh(now - window - 1L, now, window))
    }

    @Test
    fun `ligne jamais datee est obsolete`() {
        assertFalse(DayLinePolicy.healthConnectLineIsFresh(0L, 1_000_000L, window))
    }

    @Test
    fun `horloge en arriere est traitee comme fraiche`() {
        val now = 1_000_000L
        assertTrue(DayLinePolicy.healthConnectLineIsFresh(now + 60_000L, now, window))
    }

    @Test
    fun `fenetre nulle ou negative desactive le blocage`() {
        val now = 1_000_000L
        assertFalse(DayLinePolicy.healthConnectLineIsFresh(now - 1_000L, now, 0L))
        assertFalse(DayLinePolicy.healthConnectLineIsFresh(now - 1_000L, now, -1L))
    }
}
