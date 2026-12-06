package com.nathargo.suivi.domain.results

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SourceHierarchyTest {

    @Test
    fun `origine de reference - Google Fit avant Sante Connect avant services Google`() {
        val origins = setOf(
            "com.google.android.apps.healthdata",
            "com.google.android.apps.fitness",
            "com.google.android.gms",
        )
        assertEquals("com.google.android.apps.fitness", SourceHierarchy.referenceOrigin(origins))
    }

    @Test
    fun `origine de reference - retombe sur Sante Connect si Google Fit absent`() {
        assertEquals(
            "com.google.android.apps.healthdata",
            SourceHierarchy.referenceOrigin(setOf("com.google.android.apps.healthdata", "com.google.android.gms")),
        )
    }

    @Test
    fun `pickOrigin - la montre prime sur tout (hierarchie D10)`() {
        assertEquals(
            "com.google.android.apps.wear.fitness",
            SourceHierarchy.pickOrigin(
                setOf("com.google.android.apps.fitness", "com.google.android.apps.wear.fitness"),
            ),
        )
    }

    @Test
    fun `pickOrigin - une seule source retenue, jamais de somme`() {
        assertEquals(
            "com.google.android.apps.fitness",
            SourceHierarchy.pickOrigin(setOf("com.decathlon.coach", "com.google.android.apps.fitness")),
        )
    }

    @Test
    fun `pickOrigin - vide ou inconnu`() {
        assertNull(SourceHierarchy.pickOrigin(emptySet()))
        assertEquals("com.samsung.health", SourceHierarchy.pickOrigin(setOf("com.samsung.health")))
    }
}
