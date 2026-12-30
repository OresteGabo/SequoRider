package dev.orestegabo.sequorider.core.navigation

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class RiderSolarNightTest {
    @Test
    fun lomeChangesPaletteAroundSunriseAndSunset() {
        assertTrue(isRiderSolarNight(Instant.parse("2026-03-20T05:30:00Z"), RiderLomeMapCenter))
        assertFalse(isRiderSolarNight(Instant.parse("2026-03-20T06:25:00Z"), RiderLomeMapCenter))
        assertFalse(isRiderSolarNight(Instant.parse("2026-03-20T17:35:00Z"), RiderLomeMapCenter))
        assertTrue(isRiderSolarNight(Instant.parse("2026-03-20T18:35:00Z"), RiderLomeMapCenter))
    }

    @Test
    fun localSunriseDependsOnLongitudeAtTheSameUtcTime() {
        val earlyMorning = Instant.parse("2026-03-20T06:25:00Z")
        val westOfLome = ScooterRoutePoint(latitude = 6.137, longitude = -17.45)
        assertFalse(isRiderSolarNight(earlyMorning, RiderLomeMapCenter))
        assertTrue(isRiderSolarNight(earlyMorning, westOfLome))
    }

    @Test
    fun invalidOrMissingCoordinatesUseTheOfflineLomeReference() {
        val invalid = ScooterRoutePoint(latitude = Double.NaN, longitude = 1.223)
        val day = Instant.parse("2026-12-30T12:00:00Z")
        val night = Instant.parse("2026-12-30T00:00:00Z")
        assertFalse(isRiderSolarNight(day, null))
        assertTrue(isRiderSolarNight(night, null))
        assertFalse(isRiderSolarNight(day, invalid))
        assertTrue(isRiderSolarNight(night, invalid))
    }

    @Test
    fun continuousDaylightAndDarknessAtExtremeLatitudesRemainStable() {
        val north = ScooterRoutePoint(latitude = 89.9, longitude = 0.0)
        assertFalse(isRiderSolarNight(Instant.parse("2026-06-21T00:00:00Z"), north))
        assertTrue(isRiderSolarNight(Instant.parse("2026-12-21T12:00:00Z"), north))
    }
}
