package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.platform.RiderDirectionsTarget
import dev.orestegabo.sequorider.platform.RiderMapPin
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class RiderRouteExternalActionsTest {
    @Test
    fun aPinRequestsDrivingNavigationAndOmitsTheAddress() {
        val link = assertNotNull(RiderDirectionsTarget("Address omitted for a pin", RiderMapPin(6.125, 1.25)).googleMapsDirectionsUrl())
        val url = Url(link)

        assertEquals(URLProtocol.HTTPS, url.protocol)
        assertEquals("www.google.com", url.host)
        assertEquals("/maps/dir/", url.encodedPath)
        assertEquals(setOf("api", "destination", "travelmode", "dir_action"), url.parameters.names())
        assertEquals("1", url.parameters["api"])
        assertEquals("6.125,1.25", url.parameters["destination"])
        assertEquals("driving", url.parameters["travelmode"])
        assertEquals("navigate", url.parameters["dir_action"])
    }

    @Test
    fun anAddressOpensDrivingDirectionsAndKeepsSpecialCharactersInsideTheDestination() {
        val landmark = "Tokoin + Gare & marché, Lomé #4"
        val link = assertNotNull(RiderDirectionsTarget("  $landmark  ", null).googleMapsDirectionsUrl())
        val url = Url(link)

        assertEquals(landmark, url.parameters["destination"])
        assertEquals(setOf("api", "destination", "travelmode"), url.parameters.names())
        assertNull(RiderDirectionsTarget("   ", null).googleMapsDirectionsUrl())
        assertNull(RiderDirectionsTarget("é".repeat(500), null).googleMapsDirectionsUrl())
    }
}
