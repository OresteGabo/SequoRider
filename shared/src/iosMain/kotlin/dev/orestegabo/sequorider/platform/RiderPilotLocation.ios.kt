package dev.orestegabo.sequorider.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreLocation.CLAccuracyAuthorization.CLAccuracyAuthorizationReducedAccuracy
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.CoreLocation.kCLDistanceFilterNone
import platform.CoreLocation.kCLErrorDenied
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.NSURL
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.darwin.NSObject

@Composable
internal actual fun rememberRiderPilotLocationSource(
    onStatus: (RiderPilotLocationStatus) -> Unit,
    onFix: (RiderPilotFix) -> Unit,
): RiderPilotLocationSource = remember {
    IosPilotLocationSource(onStatus, onFix)
}

@OptIn(ExperimentalForeignApi::class)
private class IosPilotLocationSource(
    private val onStatus: (RiderPilotLocationStatus) -> Unit,
    private val onFix: (RiderPilotFix) -> Unit,
) : RiderPilotLocationSource {
    private val manager = CLLocationManager().apply {
        desiredAccuracy = kCLLocationAccuracyBest
        distanceFilter = kCLDistanceFilterNone
        pausesLocationUpdatesAutomatically = false
        allowsBackgroundLocationUpdates = false
    }
    private var foreground = false
    private var permissionPending = false
    private var trackingStartedAtMillis: Long? = null

    private val delegate = object : NSObject(), CLLocationManagerDelegateProtocol {
        override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
            if (manager.authorizationStatus != kCLAuthorizationStatusNotDetermined) permissionPending = false
            if (foreground) updateAuthorization(requestPermission = false)
        }

        override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
            val startedAt = trackingStartedAtMillis ?: return
            if (!foreground || manager.accuracyAuthorization == CLAccuracyAuthorizationReducedAccuracy) return
            val location = didUpdateLocations.lastOrNull() as? CLLocation ?: return
            val timestamp = (location.timestamp.timeIntervalSince1970 * 1000).toLong()
            if (timestamp < startedAt || location.horizontalAccuracy < 0) return
            val fix = location.coordinate.useContents {
                riderPilotFix(
                    latitude = latitude,
                    longitude = longitude,
                    accuracyMeters = location.horizontalAccuracy.toFloat(),
                    bearingDegrees = location.course.toFloat().takeIf { location.speed >= 1 },
                    timestampMillis = timestamp,
                )
            }
            if (fix != null) onFix(fix)
        }

        override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
            if (!foreground || trackingStartedAtMillis == null) return
            if (didFailWithError.code == kCLErrorDenied.toLong()) {
                stopTracking()
                onStatus(RiderPilotLocationStatus.PermissionDenied)
            } else {
                onStatus(RiderPilotLocationStatus.FindingSignal)
            }
        }
    }

    init {
        manager.delegate = delegate
    }

    override fun start(requestPermission: Boolean) {
        foreground = true
        updateAuthorization(requestPermission)
    }

    override fun stop() {
        foreground = false
        stopTracking()
    }

    override fun openSettings() {
        NSURL.URLWithString(UIApplicationOpenSettingsURLString)?.let { url ->
            UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
        }
    }

    private fun updateAuthorization(requestPermission: Boolean) {
        when (manager.authorizationStatus) {
            kCLAuthorizationStatusAuthorizedAlways, kCLAuthorizationStatusAuthorizedWhenInUse -> {
                if (manager.accuracyAuthorization == CLAccuracyAuthorizationReducedAccuracy) {
                    stopTracking()
                    onStatus(RiderPilotLocationStatus.ApproximateLocation)
                } else if (trackingStartedAtMillis == null) {
                    trackingStartedAtMillis = (NSDate().timeIntervalSince1970 * 1000).toLong()
                    onStatus(RiderPilotLocationStatus.FindingSignal)
                    manager.startUpdatingLocation()
                }
            }
            kCLAuthorizationStatusNotDetermined -> {
                if (requestPermission && !permissionPending) {
                    permissionPending = true
                    manager.requestWhenInUseAuthorization()
                }
                onStatus(if (permissionPending) RiderPilotLocationStatus.RequestingPermission else RiderPilotLocationStatus.PermissionDenied)
            }
            kCLAuthorizationStatusRestricted -> {
                stopTracking()
                onStatus(RiderPilotLocationStatus.PermissionRestricted)
            }
            kCLAuthorizationStatusDenied -> {
                stopTracking()
                onStatus(RiderPilotLocationStatus.PermissionDenied)
            }
        }
    }

    private fun stopTracking() {
        if (trackingStartedAtMillis != null) {
            trackingStartedAtMillis = null
            manager.stopUpdatingLocation()
        }
    }
}
