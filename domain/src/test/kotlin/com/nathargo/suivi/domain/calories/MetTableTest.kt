package com.nathargo.suivi.domain.calories

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MetTableTest {

    @Test
    fun `tranches de la table MET de marche CDC`() {
        assertEquals(2.4, MetTable.walking(0.0), 1e-9)
        assertEquals(2.4, MetTable.walking(2.9), 1e-9)
        assertEquals(2.8, MetTable.walking(3.0), 1e-9)
        assertEquals(2.8, MetTable.walking(3.99), 1e-9)
        assertEquals(3.3, MetTable.walking(4.0), 1e-9)
        assertEquals(3.3, MetTable.walking(4.99), 1e-9)
        assertEquals(4.0, MetTable.walking(5.0), 1e-9)
        assertEquals(4.0, MetTable.walking(5.99), 1e-9)
        assertEquals(4.8, MetTable.walking(6.0), 1e-9)
        assertEquals(4.8, MetTable.walking(6.5), 1e-9)
    }

    @Test
    fun `vitesse au dessus de la marche plafonnee a 4_8`() {
        assertEquals(MetTable.MET_ABOVE_MAX, MetTable.walking(7.2), 1e-9)
    }

    @Test
    fun `vitesse negative rejetee`() {
        assertThrows(IllegalArgumentException::class.java) { MetTable.walking(-1.0) }
    }
}
