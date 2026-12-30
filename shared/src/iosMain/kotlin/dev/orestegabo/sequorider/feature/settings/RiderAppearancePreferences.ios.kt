package dev.orestegabo.sequorider.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSUserDefaults

@Composable
internal actual fun rememberRiderAppearancePreferences(): RiderAppearancePreferences = remember {
    val preferences = NSUserDefaults.standardUserDefaults
    RiderAppearancePreferences(object : RiderAppearanceStorage {
        override fun read(): String? = preferences.stringForKey("sequorider.ui.appearance")

        override fun write(value: String) {
            preferences.setObject(value, forKey = "sequorider.ui.appearance")
        }
    })
}
