package com.nathargo.suivi.domain.steps

import org.junit.Assert.assertEquals
import org.junit.Test

class ActivityKindTest {

    @Test
    fun `seuils de detection marche course`() {
        assertEquals(ActivityKind.IMMOBILE, ActivityKind.fromSpeed(0.0))
        assertEquals(ActivityKind.IMMOBILE, ActivityKind.fromSpeed(0.4))
        assertEquals(ActivityKind.MARCHE, ActivityKind.fromSpeed(0.5))
        assertEquals(ActivityKind.MARCHE, ActivityKind.fromSpeed(5.0))
        assertEquals(ActivityKind.MARCHE, ActivityKind.fromSpeed(6.5))
        assertEquals(ActivityKind.COURSE, ActivityKind.fromSpeed(6.6))
        assertEquals(ActivityKind.COURSE, ActivityKind.fromSpeed(12.0))
    }
}
