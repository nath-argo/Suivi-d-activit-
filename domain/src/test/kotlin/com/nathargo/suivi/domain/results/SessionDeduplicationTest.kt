package com.nathargo.suivi.domain.results

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionDeduplicationTest {

    private fun window(
        id: String,
        origin: String = "com.google.android.apps.fitness",
        start: Long,
        end: Long,
    ) = SessionDeduplication.SessionWindow(id, origin, start, end)

    @Test
    fun `trois seances au meme horaire de durees differentes - la plus longue est gardee`() {
        val base = 1_700_000_000_000L
        val sessions = listOf(
            window("a", start = base, end = base + 30 * 60_000L),
            window("b", origin = "com.google.android.apps.healthdata", start = base, end = base + 45 * 60_000L),
            window("c", start = base + 1_000L, end = base + 30 * 60_000L),
        )
        val keep = SessionDeduplication.keepIds(sessions)
        assertEquals(setOf("b"), keep)
    }

    @Test
    fun `a duree egale - la source la plus fiable selon la hierarchie est gardee`() {
        val base = 1_700_000_000_000L
        val phone = window("phone", origin = "com.google.android.apps.healthdata", start = base, end = base + 3_600_000L)
        val fit = window("fit", origin = "com.google.android.apps.fitness", start = base, end = base + 3_600_000L)
        assertEquals(setOf("fit"), SessionDeduplication.keepIds(listOf(phone, fit)))
    }

    @Test
    fun `chevauchement partiel inferieur a 50 percent - pas un doublon`() {
        val base = 1_700_000_000_000L
        val first = window("first", start = base, end = base + 60 * 60_000L)
        val second = window("second", start = base + 50 * 60_000L, end = base + 110 * 60_000L)
        val keep = SessionDeduplication.keepIds(listOf(first, second))
        assertEquals(setOf("first", "second"), keep)
    }

    @Test
    fun `activites distinctes successives - rien n est supprime`() {
        val base = 1_700_000_000_000L
        val sessions = listOf(
            window("m1", start = base, end = base + 20 * 60_000L),
            window("m2", start = base + 25 * 60_000L, end = base + 45 * 60_000L),
            window("course", start = base + 60 * 60_000L, end = base + 90 * 60_000L),
        )
        val keep = SessionDeduplication.keepIds(sessions)
        assertEquals(setOf("m1", "m2", "course"), keep)
    }

    @Test
    fun `keep preserve l ordre d entree`() {
        val base = 1_700_000_000_000L
        val sessions = listOf("c", "a", "b")
        val windows = sessions.mapIndexed { index, id ->
            window(id, start = base + index * 10 * 60_000L, end = base + (index + 1) * 10 * 60_000L)
        }
        val kept = SessionDeduplication.keep(windows) { it }
        assertEquals(listOf("c", "a", "b"), kept.map { it.id })
    }

    @Test
    fun `groupe transitif - chaque groupe garde exactement une seance`() {
        val base = 1_700_000_000_000L
        val sessions = listOf(
            window("x", start = base, end = base + 30 * 60_000L),
            window("y", start = base + 10 * 60_000L, end = base + 35 * 60_000L),
            window("z", start = base + 20 * 60_000L, end = base + 40 * 60_000L),
        )
        val keep = SessionDeduplication.keepIds(sessions)
        assertEquals(1, keep.size)
        assertEquals("x", keep.first())
    }
}
