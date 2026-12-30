package dev.orestegabo.sequorider.core.navigation

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Instant

internal val RiderLomeMapCenter = ScooterRoutePoint(latitude = 6.137, longitude = 1.223)

internal fun isRiderSolarNight(at: Instant, reference: ScooterRoutePoint?): Boolean {
    val point = reference?.takeIf(ScooterRoutePoint::isValid)
        ?: RiderLomeMapCenter
    // Compute solar altitude directly from the UTC instant and the observation point.
    val daysSinceJ2000 = at.epochSeconds / 86_400.0 - 10_957.5
    val meanLongitude = (280.46 + 0.9856474 * daysSinceJ2000).wrapDegrees()
    val anomaly = (357.528 + 0.9856003 * daysSinceJ2000).wrapDegrees().radians()
    val eclipticLongitude = (meanLongitude + 1.915 * sin(anomaly) + 0.020 * sin(2 * anomaly)).radians()
    val obliquity = (23.439 - 0.000000356 * daysSinceJ2000).radians()
    val rightAscension = atan2(cos(obliquity) * sin(eclipticLongitude), cos(eclipticLongitude))
    val declination = asin(sin(obliquity) * sin(eclipticLongitude))
    val siderealAngle = (280.46061837 + 360.98564736629 * daysSinceJ2000 + point.longitude).wrapDegrees().radians()
    val latitude = point.latitude.radians()
    val sinAltitude = sin(latitude) * sin(declination) +
        cos(latitude) * cos(declination) * cos(siderealAngle - rightAscension)
    // The usual visible sunrise/sunset threshold covers atmospheric refraction and the sun's radius.
    return sinAltitude < sin((-0.833).radians())
}

private fun Double.wrapDegrees(): Double = this % 360.0
private fun Double.radians(): Double = this * PI / 180.0
