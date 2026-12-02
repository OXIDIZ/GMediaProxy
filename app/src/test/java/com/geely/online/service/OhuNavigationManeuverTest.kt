package com.geely.online.service

import com.geely.online.service.OhuNavigationManeuver.Arrow
import org.junit.Assert.*
import org.junit.Test

class OhuNavigationManeuverTest {
    @Test
    fun distinguishesDirectionAndShape() {
        val left = OhuNavigationManeuver.from(4, 1, -1, 123)!!
        val right = OhuNavigationManeuver.from(6, 2, -1, 124)!!
        assertEquals(Arrow.TURN, left.arrow)
        assertTrue(left.left)
        assertEquals(Arrow.U_TURN, right.arrow)
        assertFalse(right.left)
        assertEquals(123, left.distanceMeters)
        assertEquals(7, OhuNavigationManeuver.from(4, 2, -1, 7)?.distanceMeters)
    }

    @Test
    fun onlyRoundaboutsShowAnExitNumber() {
        assertEquals(3, OhuNavigationManeuver.from(13, 3, 3, 500)?.exitNumber)
        assertNull(OhuNavigationManeuver.from(13, 3, -1, 20)?.exitNumber)
        assertNull(OhuNavigationManeuver.from(4, 1, 3, 20)?.exitNumber)
        assertEquals(Arrow.DESTINATION, OhuNavigationManeuver.from(19, 3, -1, 50)?.arrow)
    }

    @Test
    fun stopAndMissingDirectionClearArtwork() {
        assertNull(OhuNavigationManeuver.from(0, 3, -1, -1))
        assertNull(OhuNavigationManeuver.from(0, 3, -1, 100))
        assertNull(OhuNavigationManeuver.from(4, 3, -1, 100))
        assertEquals(501, OhuNavigationManeuver.from(4, 1, -1, 501)?.distanceMeters)
        assertNull(OhuNavigationManeuver.from(4, 1, -1, -1))
    }
}
