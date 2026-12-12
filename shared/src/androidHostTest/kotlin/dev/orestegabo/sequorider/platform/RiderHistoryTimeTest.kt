package dev.orestegabo.sequorider.platform

import dev.orestegabo.sequorider.feature.settings.AppLanguage
import java.util.Locale
import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class RiderHistoryTimeTest {
    @Test
    fun parsesServerOffsetsAndFractionalSecondsWithoutInventingLegacyTimes() {
        assertEquals(
            Instant.parse("2026-01-02T01:04:05.123456789Z"),
            parseRiderHistoryInstant(" 2026-01-02T03:04:05.123456789+02:00 "),
        )
        assertNull(parseRiderHistoryInstant(null))
        assertNull(parseRiderHistoryInstant("  "))
        assertNull(parseRiderHistoryInstant("2026-01-02T03:04:05"))
        assertNull(parseRiderHistoryInstant("legacy timestamp missing"))
    }

    @Test
    fun rendersInRiderLanguageAndDeviceTimeZone() {
        val originalLocale = Locale.getDefault()
        val originalTimeZone = TimeZone.getDefault()
        try {
            Locale.setDefault(Locale.FRANCE)
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
            val instant = assertNotNull(parseRiderHistoryInstant("2026-01-02T03:04:05+02:00"))

            val french = formatRiderHistoryTime(instant, AppLanguage.French)
            val english = formatRiderHistoryTime(instant, AppLanguage.English)

            assertTrue(french.contains("janv", ignoreCase = true))
            assertTrue(english.contains("Jan", ignoreCase = true))
            assertTrue(french.contains("6:34"))
            assertTrue(english.contains("6:34"))
        } finally {
            Locale.setDefault(originalLocale)
            TimeZone.setDefault(originalTimeZone)
        }
    }
}
