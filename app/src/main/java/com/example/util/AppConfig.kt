package com.example.util

/**
 * Central configuration for network endpoints, refresh cadences, and mascot behavior.
 */
object AppConfig {
    const val TRACKING_ENDPOINT_URL = "https://ipsbd.bdpost.gov.bd/app_mail_tracking/search1.php"
    const val TRACKING_ORIGIN_HEADER = "https://ipsbd.bdpost.gov.bd"
    const val TRACKING_REFERER_HEADER = "https://ipsbd.bdpost.gov.bd/mail-tracking.html"
    const val DOMESTIC_PRIMARY_PORTAL_URL = "https://bpodms.gov.bd/"
    const val DOMESTIC_PORTAL_URL = "https://report.dms.bdpost.gov.bd/"

    const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    const val API_TIMEOUT_SECONDS = 15L
    const val MULTI_PARCEL_DELAY_MS = 350L

    const val INCOMING_DESTINATION_COUNTRY_CODE = "BD"

    const val DEFAULT_REFRESH_INTERVAL_HOURS = 2
    val REFRESH_INTERVAL_OPTIONS_HOURS = listOf(1, 2, 4, 6)

    const val RAW_HTML_MAX_CHARS = 24_000
    const val MASCOT_SLEEP_IDLE_TIMEOUT_MS = 20_000L
}
