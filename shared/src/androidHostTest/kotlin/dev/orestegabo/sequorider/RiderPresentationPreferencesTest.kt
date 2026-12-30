package dev.orestegabo.sequorider

import dev.orestegabo.sequorider.feature.settings.RiderAppearance
import dev.orestegabo.sequorider.feature.settings.RiderAppearancePreferences
import dev.orestegabo.sequorider.feature.settings.RiderAppearanceStorage
import dev.orestegabo.sequorider.feature.settings.RiderNavigationOptions
import dev.orestegabo.sequorider.feature.settings.RiderNavigationPreferences
import dev.orestegabo.sequorider.feature.settings.RiderNavigationStorage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RiderPresentationPreferencesTest {
    @Test
    fun missingAppearanceDefaultsToLightWithoutWritingAPreference() {
        for (original in listOf(null, "", "unsupported")) {
            val storage = AppearanceStorage(original)
            assertEquals(RiderAppearance.Light, RiderAppearancePreferences(storage).load())
            assertEquals(original, storage.persisted)
        }
    }

    @Test
    fun previouslySavedLightDarkAndSystemChoicesAreRetained() {
        for ((key, appearance) in listOf("light" to RiderAppearance.Light, "dark" to RiderAppearance.Dark, "system" to RiderAppearance.System)) {
            val storage = AppearanceStorage(key)
            assertEquals(appearance, RiderAppearancePreferences(storage).load())
            RiderAppearancePreferences(storage).save(appearance)
            assertEquals(key, storage.persisted)
            assertEquals(appearance, RiderAppearancePreferences(storage).load())
        }
    }

    @Test
    fun navigationTogglesDefaultOffAndCanBeSavedIndependently() {
        val storage = NavigationStorage()
        val first = RiderNavigationPreferences(storage)
        assertEquals(RiderNavigationOptions(), first.load())
        assertTrue(storage.values.isEmpty())

        first.save(first.load().copy(automaticNightMap = true))
        val recreated = RiderNavigationPreferences(storage)
        assertEquals(RiderNavigationOptions(automaticNightMap = true), recreated.load())
        recreated.save(recreated.load().copy(largerGuidanceText = true))
        assertEquals(RiderNavigationOptions(automaticNightMap = true, largerGuidanceText = true), first.load())
        first.save(first.load().copy(automaticNightMap = false))
        assertEquals(RiderNavigationOptions(largerGuidanceText = true), RiderNavigationPreferences(storage).load())
        recreated.save(RiderNavigationOptions())
        assertEquals(RiderNavigationOptions(), RiderNavigationPreferences(storage).load())
    }

    private class AppearanceStorage(var persisted: String?) : RiderAppearanceStorage {
        override fun read(): String? = persisted

        override fun write(value: String) {
            persisted = value
        }
    }

    private class NavigationStorage : RiderNavigationStorage {
        val values = mutableMapOf<String, Boolean>()

        override fun read(key: String): Boolean? = values[key]

        override fun write(values: Map<String, Boolean>) {
            this.values.putAll(values)
        }
    }
}
