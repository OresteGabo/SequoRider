package dev.orestegabo.sequorider.platform

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PersistableBundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.math.BigDecimal

@Composable
internal actual fun rememberRiderRouteExternalActions(): RiderRouteExternalActions {
    val context = LocalContext.current
    return remember(context) {
        RiderRouteExternalActions(
            openDirections = { target -> context.openDirections(target) },
            copyLocation = { location ->
                val clip = ClipData.newPlainText(null, location)
                clip.description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
                context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
            },
            call = { number ->
                context.openExternalActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
            },
            composeMessage = { number ->
                context.openExternalActivity(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)))
            },
        )
    }
}

private fun Context.openDirections(target: RiderDirectionsTarget): Boolean {
    target.pin?.let { pin ->
        val latitude = BigDecimal.valueOf(pin.latitude).toPlainString()
        val longitude = BigDecimal.valueOf(pin.longitude).toPlainString()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$latitude,$longitude&mode=d"))
            .setPackage("com.google.android.apps.maps")
        if (openExternalActivity(intent)) return true
    }
    val directions = target.googleMapsDirectionsUrl() ?: return false
    return openExternalActivity(Intent(Intent.ACTION_VIEW, Uri.parse(directions)))
}

private fun Context.openExternalActivity(intent: Intent): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
