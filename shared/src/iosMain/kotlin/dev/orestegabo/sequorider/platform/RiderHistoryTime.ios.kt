package dev.orestegabo.sequorider.platform

import dev.orestegabo.sequorider.feature.settings.AppLanguage
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterMediumStyle
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.countryCode
import platform.Foundation.currentLocale
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.localTimeZone
import kotlin.time.Instant

internal actual fun formatRiderHistoryTime(instant: Instant, language: AppLanguage): String {
    val localeIdentifier = listOfNotNull(language.historyLanguageCode, NSLocale.currentLocale.countryCode)
        .joinToString("_")
    val date = NSDate.dateWithTimeIntervalSince1970(instant.toEpochMilliseconds() / 1000.0)
    val formatter = NSDateFormatter().apply {
        locale = NSLocale(localeIdentifier = localeIdentifier)
        timeZone = NSTimeZone.localTimeZone
        dateStyle = NSDateFormatterMediumStyle
        timeStyle = NSDateFormatterNoStyle
    }
    val dateLabel = formatter.stringFromDate(date)
    formatter.dateStyle = NSDateFormatterNoStyle
    formatter.timeStyle = NSDateFormatterShortStyle
    return "$dateLabel · ${formatter.stringFromDate(date)}"
}
