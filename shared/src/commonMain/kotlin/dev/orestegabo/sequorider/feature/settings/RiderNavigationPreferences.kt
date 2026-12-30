package dev.orestegabo.sequorider.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

internal data class RiderNavigationOptions(
    val automaticNightMap: Boolean = false,
    val largerGuidanceText: Boolean = false,
)

/** Device-level options, stored independently of the Rider account and app appearance. */
internal interface RiderNavigationStorage {
    fun read(key: String): Boolean?
    fun write(values: Map<String, Boolean>)
}

internal class RiderNavigationPreferences(private val storage: RiderNavigationStorage) {
    fun load(): RiderNavigationOptions = RiderNavigationOptions(
        automaticNightMap = storage.read(AutomaticNightMapKey) == true,
        largerGuidanceText = storage.read(LargerGuidanceTextKey) == true,
    )

    fun save(options: RiderNavigationOptions) = storage.write(mapOf(
        AutomaticNightMapKey to options.automaticNightMap,
        LargerGuidanceTextKey to options.largerGuidanceText,
    ))

    private companion object {
        const val AutomaticNightMapKey = "navigation_automatic_night_map"
        const val LargerGuidanceTextKey = "navigation_larger_guidance_text"
    }
}

internal data class RiderNavigationState(
    val options: RiderNavigationOptions,
    val onChange: ((RiderNavigationOptions) -> RiderNavigationOptions) -> Unit,
)

internal val LocalRiderNavigation = compositionLocalOf { RiderNavigationState(RiderNavigationOptions()) {} }

@Composable
internal expect fun rememberRiderNavigationPreferences(): RiderNavigationPreferences
