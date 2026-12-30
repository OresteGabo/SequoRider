package dev.orestegabo.sequorider.feature.settings

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberRiderNavigationPreferences(): RiderNavigationPreferences {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        val preferences = context.getSharedPreferences("sequo_rider_preferences", Context.MODE_PRIVATE)
        RiderNavigationPreferences(object : RiderNavigationStorage {
            override fun read(key: String): Boolean? = preferences.all[key] as? Boolean

            override fun write(values: Map<String, Boolean>) {
                val editor = preferences.edit()
                values.forEach { (key, value) -> editor.putBoolean(key, value) }
                editor.apply()
            }
        })
    }
}
