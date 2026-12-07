package com.nathargo.suivi.domain.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BirthDateTest {

    @Test
    fun `format iso avec année`() {
        assertEquals(2001, BirthDate.year("2001-03-15"))
    }

    @Test
    fun `format européen jour mois année`() {
        assertEquals(2001, BirthDate.year("15/03/2001"))
        assertEquals(1990, BirthDate.year("15.03.1990"))
        assertEquals(1985, BirthDate.year("15-03-1985"))
    }

    @Test
    fun `sans année donne null`() {
        assertNull(BirthDate.year("--03-15"))
        assertNull(BirthDate.year("03-15"))
    }

    @Test
    fun `vide ou null donne null`() {
        assertNull(BirthDate.year(null))
        assertNull(BirthDate.year(""))
        assertNull(BirthDate.year("   "))
    }

    @Test
    fun `texte non date donne null`() {
        assertNull(BirthDate.year("inconnu"))
    }
}
