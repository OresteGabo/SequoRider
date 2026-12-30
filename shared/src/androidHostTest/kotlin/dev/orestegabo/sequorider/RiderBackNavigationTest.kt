package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.model.RiderSection
import dev.orestegabo.sequorider.ui.navigation.riderBackDestination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RiderBackNavigationTest {
    @Test
    fun homeIsTheBackStackRoot() {
        assertNull(riderBackDestination(RiderSection.Home))
        assertEquals(RiderSection.Home, riderBackDestination(RiderSection.Missions))
        assertEquals(RiderSection.Home, riderBackDestination(RiderSection.Account))
        assertEquals(RiderSection.Home, riderBackDestination(RiderSection.Payout))
    }

    @Test
    fun routeReturnsToMissionsAndHistoryReturnsToItsOrigin() {
        assertEquals(RiderSection.Missions, riderBackDestination(RiderSection.ActiveRoute))
        assertEquals(RiderSection.Home, riderBackDestination(RiderSection.History, RiderSection.Home))
        assertEquals(RiderSection.Missions, riderBackDestination(RiderSection.History, RiderSection.Missions))
    }
}
