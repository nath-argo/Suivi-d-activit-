package com.nathargo.suivi.domain.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DecimalInputTest {

    @Test
    fun `format attendu accepté`() {
        assertTrue(DecimalInput.isValid("24"))
        assertTrue(DecimalInput.isValid("24,5"))
        assertTrue(DecimalInput.isValid("84,4"))
        assertTrue(DecimalInput.isValid("0,75"))
        assertTrue(DecimalInput.isValid("24,"))
        assertTrue(DecimalInput.isValid(""))
    }

    @Test
    fun `point décimal refusé`() {
        assertTrue(DecimalInput.hasForbiddenCharacters("24.5"))
        assertFalse(DecimalInput.isValid("24.5"))
        assertNull(DecimalInput.parse("24.5"))
    }

    @Test
    fun `espace refusé`() {
        assertFalse(DecimalInput.isValid("24 5"))
        assertFalse(DecimalInput.isValid(" 24,5"))
        assertNull(DecimalInput.parse("24 5"))
    }

    @Test
    fun `lettres et symboles refusés`() {
        assertFalse(DecimalInput.isValid("24,5kg"))
        assertFalse(DecimalInput.isValid("abc"))
        assertFalse(DecimalInput.isValid("24,5-"))
    }

    @Test
    fun `deux virgules refusées`() {
        assertFalse(DecimalInput.isValid("24,5,5"))
    }

    @Test
    fun `parse convertit la virgule décimale`() {
        assertEquals(24.5, DecimalInput.parse("24,5")!!, 1e-9)
        assertEquals(84.4, DecimalInput.parse("84,4")!!, 1e-9)
        assertEquals(24.0, DecimalInput.parse("24,")!!, 1e-9)
    }

    @Test
    fun `parse vide et invalide donnent null`() {
        assertNull(DecimalInput.parse(""))
        assertNull(DecimalInput.parse("24.5"))
        assertNull(DecimalInput.parse("-5"))
    }
}
