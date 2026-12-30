package dev.orestegabo.sequorider.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource

class RiderOfferTiming internal constructor(
    private val responseWindow: Duration?,
    private val remainingAtReceipt: Duration,
    timeSource: TimeSource = TimeSource.Monotonic,
) {
    private val receivedAt = timeSource.markNow()

    internal fun countdown(): RiderOfferCountdown {
        val remaining = (remainingAtReceipt - receivedAt.elapsedNow()).coerceAtLeast(Duration.ZERO)
        val wholeSeconds = remaining.inWholeSeconds
        return RiderOfferCountdown(
            secondsRemaining = if (remaining > wholeSeconds.seconds) wholeSeconds + 1 else wholeSeconds,
            progress = responseWindow?.let { (remaining / it).toFloat().coerceIn(0f, 1f) },
        )
    }

    internal companion object {
        fun fromServer(openedAt: String?, expiresAt: String?, serverTime: String?): RiderOfferTiming? {
            val end = expiresAt?.toOfferInstant() ?: return null
            val responseAt = serverTime?.toOfferInstant() ?: return null
            val window = openedAt?.toOfferInstant()?.let { end - it }?.takeIf { it.isPositive() }
            return RiderOfferTiming(window, end - responseAt)
        }
    }
}

internal data class RiderOfferCountdown(val secondsRemaining: Long, val progress: Float?)

private fun String.toOfferInstant(): Instant? = runCatching { Instant.parse(this) }.getOrNull()

// Both coordinates are the approximate areas published before acceptance, in the same service region.
internal fun RiderOfferMapPreview.approximateDispatchKm(): Int? {
    val origin = pickup ?: return null
    val destination = dropoff ?: return null
    val averageLatitude = (origin.latitude + destination.latitude) / 2
    val kilometers = 111.195 * hypot(
        destination.latitude - origin.latitude,
        (destination.longitude - origin.longitude) * cos(averageLatitude * PI / 180),
    )
    return kilometers.roundToInt().takeIf { it > 0 }
}
