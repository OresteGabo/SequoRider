package dev.orestegabo.sequorider.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSUserDefaults

@Composable
internal actual fun rememberRiderNavigationPreferences(): RiderNavigationPreferences = remember {
    val preferences = NSUserDefaults.standardUserDefaults
    RiderNavigationPreferences(object : RiderNavigationStorage {
        override fun read(key: String): Boolean = preferences.boolForKey("sequorider.ui.$key")

        override fun write(values: Map<String, Boolean>) {
            values.forEach { (key, value) -> preferences.setBool(value, forKey = "sequorider.ui.$key") }
        }
    })
}
