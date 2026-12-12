package dev.orestegabo.sequorider.platform

import dev.orestegabo.sequorider.feature.settings.AppLanguage
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Instant

internal actual fun formatRiderHistoryTime(instant: Instant, language: AppLanguage): String {
    val locale = Locale.Builder()
        .setLanguage(language.historyLanguageCode)
        .setRegion(Locale.getDefault().country)
        .build()
    val instantDate = Date(instant.toEpochMilliseconds())
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(instantDate)
    val time = DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(instantDate)
    return "$date · $time"
}
