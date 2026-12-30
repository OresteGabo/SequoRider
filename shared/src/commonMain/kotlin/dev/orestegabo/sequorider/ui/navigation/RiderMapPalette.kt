package dev.orestegabo.sequorider.ui.navigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.luminance
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.orestegabo.sequorider.core.navigation.ScooterRoutePoint
import dev.orestegabo.sequorider.core.navigation.isRiderSolarNight
import dev.orestegabo.sequorider.feature.settings.LocalRiderNavigation
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.time.Clock

@Composable
internal fun useNightRiderMap(reference: ScooterRoutePoint?): Boolean {
    if (!LocalRiderNavigation.current.options.automaticNightMap) {
        return MaterialTheme.colorScheme.surface.luminance() < 0.4f
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentReference by rememberUpdatedState(reference)
    val initiallyNight = remember(lifecycle) { isRiderSolarNight(Clock.System.now(), reference) }
    val night by produceState(initiallyNight, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                value = isRiderSolarNight(Clock.System.now(), currentReference)
                delay(30_000)
            }
        }
    }
    return night
}
