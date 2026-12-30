package dev.orestegabo.sequorider.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberRiderPilotLocationSource(
    onStatus: (RiderPilotLocationStatus) -> Unit,
    onFix: (RiderPilotFix) -> Unit,
): RiderPilotLocationSource {
    val context = LocalContext.current
    val source = remember(context) { AndroidPilotLocationSource(context, onStatus, onFix) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        source.onPermissionResult()
    }
    SideEffect {
        source.requestLocationPermission = {
            launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }
    return source
}

private class AndroidPilotLocationSource(
    private val context: Context,
    private val onStatus: (RiderPilotLocationStatus) -> Unit,
    private val onFix: (RiderPilotFix) -> Unit,
) : RiderPilotLocationSource {
    private val manager = context.getSystemService(LocationManager::class.java)
    private var foreground = false
    private var permissionPending = false
    private var listener: LocationListener? = null
    private var status = RiderPilotLocationStatus.Idle
    var requestLocationPermission: () -> Unit = {}

    override fun start(requestPermission: Boolean) {
        foreground = true
        when {
            permissionPending -> publish(RiderPilotLocationStatus.RequestingPermission)
            hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) -> startGps()
            hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION) -> publish(RiderPilotLocationStatus.ApproximateLocation)
            requestPermission -> {
                permissionPending = true
                publish(RiderPilotLocationStatus.RequestingPermission)
                requestLocationPermission()
            }
            else -> publish(RiderPilotLocationStatus.PermissionDenied)
        }
    }

    fun onPermissionResult() {
        permissionPending = false
        if (foreground) start(requestPermission = false)
    }

    override fun stop() {
        foreground = false
        val previous = listener
        listener = null
        if (previous != null) manager?.removeUpdates(previous)
    }

    override fun openSettings() {
        val intent = if (status == RiderPilotLocationStatus.LocationDisabled) {
            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        }
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            // OEM devices may omit the requested system settings screen.
        }
    }

    private fun publish(next: RiderPilotLocationStatus) {
        status = next
        onStatus(next)
    }

    private fun hasPermission(permission: String): Boolean =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun startGps() {
        if (listener != null) return
        val gps = manager
        if (gps == null || !gps.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            publish(RiderPilotLocationStatus.LocationDisabled)
            return
        }
        val startedAtNanos = SystemClock.elapsedRealtimeNanos()
        val updates = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (listener !== this || location.elapsedRealtimeNanos < startedAtNanos) return
                riderPilotFix(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracyMeters = location.accuracy.takeIf { location.hasAccuracy() },
                    bearingDegrees = location.bearing.takeIf { location.hasBearing() && location.speed >= 1 },
                    timestampMillis = location.time,
                )?.let(onFix)
            }

            override fun onProviderEnabled(provider: String) {
                if (listener === this) publish(RiderPilotLocationStatus.FindingSignal)
            }

            override fun onProviderDisabled(provider: String) {
                if (listener === this) publish(RiderPilotLocationStatus.LocationDisabled)
            }

            @Deprecated("Legacy LocationListener callback")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        listener = updates
        publish(RiderPilotLocationStatus.FindingSignal)
        try {
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_500, 0f, updates, Looper.getMainLooper())
        } catch (_: SecurityException) {
            listener = null
            publish(RiderPilotLocationStatus.PermissionDenied)
        } catch (_: IllegalArgumentException) {
            listener = null
            publish(RiderPilotLocationStatus.LocationDisabled)
        }
    }
}
