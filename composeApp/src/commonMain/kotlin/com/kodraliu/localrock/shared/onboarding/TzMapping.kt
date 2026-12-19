package com.kodraliu.localrock.shared.onboarding

import kotlinx.datetime.TimeZone


private val IANA_TO_POSIX: Map<String, String> = mapOf(
    "America/New_York" to "EST5EDT,M3.2.0,M11.1.0",
    "America/Chicago" to "CST6CDT,M3.2.0,M11.1.0",
    "America/Denver" to "MST7MDT,M3.2.0,M11.1.0",
    "America/Los_Angeles" to "PST8PDT,M3.2.0,M11.1.0",
    "America/Phoenix" to "MST7",
    "America/Anchorage" to "AKST9AKDT,M3.2.0,M11.1.0",
    "Pacific/Honolulu" to "HST10",
    "America/Puerto_Rico" to "AST4",
    "America/Toronto" to "EST5EDT,M3.2.0,M11.1.0",
    "America/Vancouver" to "PST8PDT,M3.2.0,M11.1.0",
    "America/Winnipeg" to "CST6CDT,M3.2.0,M11.1.0",
    "America/Edmonton" to "MST7MDT,M3.2.0,M11.1.0",
    "Europe/London" to "GMT0BST,M3.5.0/1,M10.5.0",
    "Europe/Dublin" to "GMT0IST,M3.5.0/1,M10.5.0",
    "Europe/Lisbon" to "WET0WEST,M3.5.0/1,M10.5.0",
    "Europe/Berlin" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Paris" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Amsterdam" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Brussels" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Zurich" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Vienna" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Madrid" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Rome" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Warsaw" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Prague" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Stockholm" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Oslo" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Copenhagen" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Budapest" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Belgrade" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Zagreb" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Bratislava" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Ljubljana" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Luxembourg" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Monaco" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Malta" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Gibraltar" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Sarajevo" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Podgorica" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Europe/Skopje" to "CET-1CEST,M3.5.0,M10.5.0/3",
    "Asia/Shanghai" to "CST-8",
    "Asia/Seoul" to "KST-9",
    "Asia/Tokyo" to "JST-9",
    "Asia/Kolkata" to "IST-5:30",
    "Australia/Sydney" to "AEST-10AEDT,M10.1.0,M4.1.0/3",
    "Australia/Melbourne" to "AEST-10AEDT,M10.1.0,M4.1.0/3",
    "Australia/Perth" to "AWST-8",
)

private val IANA_TO_COUNTRY: Map<String, String> = mapOf(
    "America/New_York" to "us",
    "America/Chicago" to "us",
    "America/Denver" to "us",
    "America/Los_Angeles" to "us",
    "America/Phoenix" to "us",
    "America/Anchorage" to "us",
    "Pacific/Honolulu" to "us",
    "America/Puerto_Rico" to "us",
    "America/Toronto" to "us",
    "America/Vancouver" to "us",
    "America/Winnipeg" to "us",
    "America/Edmonton" to "us",
    "Europe/London" to "gb",
    "Europe/Dublin" to "ie",
    "Europe/Lisbon" to "pt",
    "Europe/Berlin" to "de",
    "Europe/Paris" to "fr",
    "Europe/Amsterdam" to "nl",
    "Europe/Brussels" to "be",
    "Europe/Zurich" to "ch",
    "Europe/Vienna" to "at",
    "Europe/Madrid" to "es",
    "Europe/Rome" to "it",
    "Europe/Warsaw" to "pl",
    "Europe/Prague" to "cz",
    "Europe/Stockholm" to "se",
    "Europe/Oslo" to "no",
    "Europe/Copenhagen" to "dk",
    "Europe/Budapest" to "hu",
    "Europe/Belgrade" to "rs",
    "Europe/Zagreb" to "hr",
    "Europe/Bratislava" to "sk",
    "Europe/Ljubljana" to "si",
    "Europe/Luxembourg" to "lu",
    "Europe/Monaco" to "mc",
    "Europe/Malta" to "mt",
    "Europe/Gibraltar" to "gi",
    "Europe/Sarajevo" to "ba",
    "Europe/Podgorica" to "me",
    "Europe/Skopje" to "mk",
    "Asia/Shanghai" to "cn",
    "Asia/Seoul" to "kr",
    "Asia/Tokyo" to "jp",
    "Asia/Kolkata" to "in",
    "Australia/Sydney" to "au",
    "Australia/Melbourne" to "au",
    "Australia/Perth" to "au",
)

const val DEFAULT_IANA_TZ: String = "America/New_York"
const val DEFAULT_POSIX_TZ: String = "EST5EDT,M3.2.0,M11.1.0"
const val DEFAULT_COUNTRY_DOMAIN: String = "us"

fun posixTzFromIana(iana: String): String =
    IANA_TO_POSIX[iana.trim()] ?: DEFAULT_POSIX_TZ

fun countryDomainFromIana(iana: String): String =
    IANA_TO_COUNTRY[iana.trim()] ?: DEFAULT_COUNTRY_DOMAIN

fun supportedIanaTimezones(): List<String> = IANA_TO_POSIX.keys.toList()

/**
 * The phone's current IANA timezone (e.g. `Europe/Warsaw`), used to pre-select the onboarding
 * timezone so the robot is configured for the user's real zone instead of a hardcoded default.
 *
 * Returns the platform zone id whenever it is IANA-shaped (`Region/City`); zones outside the
 * curated [IANA_TO_POSIX] map still ship their correct `tz` to the robot (POSIX/country fall back
 * to defaults). Falls back to [DEFAULT_IANA_TZ] only when the platform id is missing or not
 * IANA-shaped (some setups report `GMT+02:00`-style ids the firmware can't use).
 */
fun deviceIanaTimezone(): String = runCatching {
    val id = TimeZone.currentSystemDefault().id.trim()
    if (id.contains('/')) id else DEFAULT_IANA_TZ
}.getOrDefault(DEFAULT_IANA_TZ)


fun sanitizeStackServer(baseUrl: String): String {
    val trimmed = baseUrl.trim()
    if (trimmed.isEmpty()) throw IllegalArgumentException("Server URL is required")
    val afterScheme = if ("://" in trimmed) trimmed.substringAfter("://") else trimmed
    var host = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
    if (host.isEmpty()) throw IllegalArgumentException("Server URL has no host: $baseUrl")
    if (host.startsWith("api-", ignoreCase = true)) host = host.substring(4)
    return "$host/"
}
