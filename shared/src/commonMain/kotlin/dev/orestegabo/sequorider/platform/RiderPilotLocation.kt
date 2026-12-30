package dev.orestegabo.sequorider.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay

internal enum class RiderPilotLocationStatus {
    Idle,
    RequestingPermission,
    PermissionDenied,
    PermissionRestricted,
    ApproximateLocation,
    LocationDisabled,
    FindingSignal,
    Ready,
}

internal data class RiderPilotFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val bearingDegrees: Float?,
    val timestampMillis: Long,
)

internal data class RiderPilotLocation(
    val status: RiderPilotLocationStatus,
    val fix: RiderPilotFix?,
    val start: () -> Unit,
    val stop: () -> Unit,
    val openSettings: () -> Unit,
)

@Composable
internal fun rememberRiderPilotLocation(): RiderPilotLocation {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state = remember { PilotLocationState() }
    val source = rememberRiderPilotLocationSource(state::onPlatformStatus, state::onPlatformFix)
    DisposableEffect(lifecycle, source) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> if (state.started) source.start(requestPermission = false)
                Lifecycle.Event.ON_PAUSE -> {
                    source.stop()
                    state.fix = null
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            source.stop()
            state.reset()
        }
    }

    LaunchedEffect(state.fix) {
        if (state.fix != null) {
            delay(15_000)
            state.onPlatformStatus(RiderPilotLocationStatus.FindingSignal)
        }
    }

    return RiderPilotLocation(
        status = state.status,
        fix = state.fix,
        start = {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                state.started = true
                source.start(requestPermission = true)
            }
        },
        stop = {
            state.reset()
            source.stop()
        },
        openSettings = source::openSettings,
    )
}

private class PilotLocationState {
    var started = false
    var status by mutableStateOf(RiderPilotLocationStatus.Idle)
    var fix by mutableStateOf<RiderPilotFix?>(null)

    fun onPlatformStatus(next: RiderPilotLocationStatus) {
        if (!started) return
        status = next
        if (next != RiderPilotLocationStatus.Ready) fix = null
    }

    fun onPlatformFix(next: RiderPilotFix) {
        if (!started) return
        fix = next
        status = RiderPilotLocationStatus.Ready
    }

    fun reset() {
        started = false
        status = RiderPilotLocationStatus.Idle
        fix = null
    }
}

internal fun riderPilotFix(
    latitude: Double,
    longitude: Double,
    accuracyMeters: Float?,
    bearingDegrees: Float?,
    timestampMillis: Long,
): RiderPilotFix? {
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0 || timestampMillis <= 0) return null
    return RiderPilotFix(
        latitude,
        longitude,
        accuracyMeters?.takeIf { it.isFinite() && it > 0 },
        bearingDegrees?.takeIf { it >= 0 && it < 360 },
        timestampMillis,
    )
}

internal interface RiderPilotLocationSource {
    fun start(requestPermission: Boolean)
    fun stop()
    fun openSettings()
}

@Composable
internal expect fun rememberRiderPilotLocationSource(
    onStatus: (RiderPilotLocationStatus) -> Unit,
    onFix: (RiderPilotFix) -> Unit,
): RiderPilotLocationSource
