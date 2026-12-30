package dev.orestegabo.sequorider.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

enum class RiderAppearance(internal val label: RiderText, internal val storedValue: String) {
    System(RiderText.AppearanceSystem, "system"),
    Light(RiderText.Light, "light"),
    Dark(RiderText.Dark, "dark"),
}

/** A device preference independent of the signed-in account. */
internal interface RiderAppearanceStorage {
    fun read(): String?
    fun write(value: String)
}

internal class RiderAppearancePreferences(private val storage: RiderAppearanceStorage) {
    fun load(): RiderAppearance {
        val value = storage.read()
        return RiderAppearance.entries.firstOrNull { it.storedValue == value } ?: RiderAppearance.System
    }

    fun save(appearance: RiderAppearance) = storage.write(appearance.storedValue)
}

internal data class RiderAppearanceState(
    val selected: RiderAppearance,
    val onSelect: (RiderAppearance) -> Unit,
)

internal val LocalRiderAppearance = compositionLocalOf { RiderAppearanceState(RiderAppearance.System) {} }

@Composable
internal expect fun rememberRiderAppearancePreferences(): RiderAppearancePreferences
