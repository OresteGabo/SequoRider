package dev.orestegabo.sequorider.platform

import dev.orestegabo.sequorider.feature.settings.AppLanguage
import kotlin.time.Instant

internal fun parseRiderHistoryInstant(value: String?): Instant? =
    value?.trim()?.takeIf(String::isNotEmpty)?.let { runCatching { Instant.parse(it) }.getOrNull() }

internal val AppLanguage.historyLanguageCode: String
    get() = when (this) {
        AppLanguage.English -> "en"
        AppLanguage.French -> "fr"
    }

internal expect fun formatRiderHistoryTime(instant: Instant, language: AppLanguage): String
