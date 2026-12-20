package com.example.data.parser

import android.util.Log
import com.example.util.AppConfig
import com.example.util.CountryCatalog
import com.example.util.TrackingIdValidator
import org.jsoup.Jsoup
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

enum class ParseStatus {
    SUCCESS,
    NO_DATA,
    PARSE_FAILED
}

data class ParsedTrackingEvent(
    val timestamp: String,
    val eventEpochMs: Long,
    val originCountryName: String,
    val status: String,
    val location: String,
    val trackingStage: TrackingStage,
    val isDeliveredEvent: Boolean,
    val isProblemEvent: Boolean
) {
    val eventKey: String
        get() = normalizedKey(eventEpochMs, location, status)

    companion object {
        fun normalizedKey(epochMs: Long, location: String, status: String): String {
            return "$epochMs|${location.trim().lowercase(Locale.US)}|${status.trim().lowercase(Locale.US)}"
        }
    }
}

data class ParsedTrackingResult(
    val events: List<ParsedTrackingEvent>,
    val originCountryCode: String?,
    val isDelivered: Boolean,
    val latestStage: TrackingStage,
    val highestStepperIndex: Int,
    val status: ParseStatus = ParseStatus.NO_DATA,
    val rejectedRowCount: Int = 0
)

/**
 * Parses the JSON-encoded HTML fragment returned by Bangladesh Post (`search1.php`).
 *
 * There is a single parsing path: decode JSON string -> Jsoup select `table#tbl_result`
 * -> validate and emit one event per data row. Unparseable responses never emit
 * synthetic fallback events.
 */
class BdPostHtmlParser {

    companion object {
        private const val TAG = "BdPostHtmlParser"
        private val DHAKA_ZONE: ZoneId = ZoneId.of("Asia/Dhaka")
        private val STRICT_DATE_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("dd-MM-uuuu HH:mm:ss", Locale.US)
                .withResolverStyle(ResolverStyle.STRICT)
    }

    fun parse(rawResponse: String, trackingId: String = ""): ParsedTrackingResult {
        val idSuffixCountry = if (trackingId.trim().length == 13) {
            TrackingIdValidator.deriveSendingCountry(trackingId)
                .takeIf { it != AppConfig.INCOMING_DESTINATION_COUNTRY_CODE }
        } else {
            null
        }

        val cleanedResponse = rawResponse.removePrefix("\uFEFF").trim()
        if (cleanedResponse.isEmpty() || cleanedResponse == "\"\"") {
            return emptyResult(originCode = idSuffixCountry, status = ParseStatus.NO_DATA)
        }

        var usedFallbackDecode = false
        val decodedHtml = if (cleanedResponse.startsWith("\"")) {
            try {
                parseJsonStringStrict(cleanedResponse)
            } catch (_: Exception) {
                usedFallbackDecode = true
                fallbackUnescape(cleanedResponse)
            }
        } else {
            cleanedResponse
        }

        if (decodedHtml.isBlank()) {
            return emptyResult(
                originCode = idSuffixCountry,
                status = if (usedFallbackDecode) ParseStatus.PARSE_FAILED else ParseStatus.NO_DATA
            )
        }

        val doc = Jsoup.parse(decodedHtml)
        val table = doc.selectFirst("table#tbl_result")
        if (table == null) {
            val plain = doc.text().trim().lowercase(Locale.US)
            val status = if (
                !usedFallbackDecode &&
                (plain.contains("no data") || plain.contains("no record") || plain.contains("not found"))
            ) {
                ParseStatus.NO_DATA
            } else {
                ParseStatus.PARSE_FAILED
            }
            return emptyResult(originCode = idSuffixCountry, status = status)
        }

        val rows = table.select("tr")
        if (rows.isEmpty()) {
            return emptyResult(originCode = idSuffixCountry, status = ParseStatus.NO_DATA)
        }

        val columns = mapHeaderColumns(rows)
        val parsedEvents = mutableListOf<ParsedTrackingEvent>()
        var parsedOriginCountryName = ""
        var rejectedRows = 0
        var sawDataRow = false

        for (row in rows) {
            if (row.select("th").isNotEmpty()) continue

            val tdElements = row.select("td")
            if (tdElements.isEmpty()) continue
            sawDataRow = true

            val maxNeeded = maxOf(columns.dateCol, columns.locationCol, columns.statusCol)
            if (tdElements.size <= maxNeeded && tdElements.size < 3) {
                logRejectedRow()
                rejectedRows++
                continue
            }

            val dateEl = tdElements.getOrNull(columns.dateCol)
            val originEl = tdElements.getOrNull(columns.originCol)
            val locationEl = tdElements.getOrNull(columns.locationCol)
            val statusEl = tdElements.getOrNull(columns.statusCol)

            if (dateEl == null || statusEl == null) {
                logRejectedRow()
                rejectedRows++
                continue
            }

            val rawDateInner = dateEl.html().trim()
            val rawOriginInner = originEl?.html()?.trim().orEmpty()
            val rawLocationInner = locationEl?.html()?.trim().orEmpty()
            val rawStatusInner = statusEl.html().trim()

            val dateText = cleanCellText(dateEl.text())
            val originText = originEl?.let { cleanCellText(it.text()) }.orEmpty()
            val locationText = locationEl?.let { cleanCellText(it.text()) }.orEmpty()
            val statusText = cleanCellText(statusEl.text())

            if (!isSanitizedEvent(
                    rawInnerValues = listOf(rawDateInner, rawOriginInner, rawLocationInner, rawStatusInner),
                    rawTextValues = listOf(
                        dateEl.text().trim(' '),
                        originEl?.text()?.trim(' ').orEmpty(),
                        locationEl?.text()?.trim(' ').orEmpty(),
                        statusEl.text().trim(' ')
                    ),
                    dateText = dateText,
                    statusText = statusText
                )
            ) {
                logRejectedRow()
                rejectedRows++
                continue
            }

            val epochMs = parseEventDateToEpochMs(dateText)
            if (epochMs <= 0L) {
                logRejectedRow()
                rejectedRows++
                continue
            }

            if (parsedOriginCountryName.isBlank() && CountryCatalog.findCodeFromText(originText) != null) {
                parsedOriginCountryName = originText
            }

            val mapped = StatusMapper.map(rawStatus = statusText, rawLocation = locationText)

            parsedEvents.add(
                ParsedTrackingEvent(
                    timestamp = dateText,
                    eventEpochMs = epochMs,
                    originCountryName = originText,
                    status = statusText,
                    location = locationText,
                    trackingStage = mapped.stage,
                    isDeliveredEvent = mapped.isDelivered,
                    isProblemEvent = mapped.isProblem
                )
            )
        }

        if (parsedEvents.isEmpty()) {
            val status = if (rejectedRows > 0 && sawDataRow) {
                ParseStatus.PARSE_FAILED
            } else {
                ParseStatus.NO_DATA
            }
            return emptyResult(
                originCode = idSuffixCountry,
                status = status,
                rejectedRowCount = rejectedRows
            )
        }

        val sortedEvents = parsedEvents
            .sortedByDescending { it.eventEpochMs }
            .distinctBy { it.eventKey }

        // Prefer the tracking ID suffix if it disagrees with the HTML Origin Country name.
        val originFromName = CountryCatalog.findCodeFromText(parsedOriginCountryName)
        val resolvedOriginCode = idSuffixCountry ?: originFromName

        val latest = sortedEvents.first()
        val isDelivered = sortedEvents.any { it.isDeliveredEvent }
        val highestStepper = StatusMapper.computeHighestStepperIndex(sortedEvents.map { it.trackingStage })

        return ParsedTrackingResult(
            events = sortedEvents,
            originCountryCode = resolvedOriginCode,
            isDelivered = isDelivered,
            latestStage = latest.trackingStage,
            highestStepperIndex = highestStepper,
            status = ParseStatus.SUCCESS,
            rejectedRowCount = rejectedRows
        )
    }

    internal fun isSanitizedEvent(
        rawInnerValues: List<String>,
        rawTextValues: List<String>,
        dateText: String,
        statusText: String
    ): Boolean {
        if (dateText.isBlank() || statusText.isBlank()) return false

        for (value in rawInnerValues + rawTextValues) {
            if (containsForbiddenMarkupOrEscape(value)) {
                return false
            }
        }
        return true
    }

    private fun containsForbiddenMarkupOrEscape(value: String): Boolean {
        if (value.isEmpty()) return false
        for (ch in value) {
            when (ch) {
                '<', '>', '\\', '\r', '\n', '\t', '\u00A0' -> return true
            }
        }
        val lower = value.lowercase(Locale.US)
        if (lower.contains("&nbsp;") ||
            lower.contains("&lt;") ||
            lower.contains("\\r") ||
            lower.contains("\\n") ||
            lower.contains("\\t")
        ) {
            return true
        }
        return false
    }

    private fun logRejectedRow() {
        runCatching {
            Log.d(TAG, "Rejected malformed tracking table row during sanitization")
        }
    }

    private data class ColumnIndexes(
        val dateCol: Int,
        val originCol: Int,
        val locationCol: Int,
        val statusCol: Int
    )

    private fun mapHeaderColumns(rows: List<org.jsoup.nodes.Element>): ColumnIndexes {
        var dateCol = -1
        var originCol = -1
        var locationCol = -1
        var statusCol = -1

        val headerRow = rows.firstOrNull { it.select("th").isNotEmpty() }
        if (headerRow != null) {
            val headers = headerRow.select("th").map { cleanCellText(it.text()).lowercase(Locale.US) }
            headers.forEachIndexed { index, h ->
                when {
                    h.contains("event date") || h == "date" || h.contains("date") -> dateCol = index
                    h.contains("origin") -> originCol = index
                    h.contains("location") -> locationCol = index
                    h.contains("status") -> statusCol = index
                }
            }
        }

        // Standard server column layout: Event Date | Origin Country | Destination Country | Location | Status
        return ColumnIndexes(
            dateCol = if (dateCol >= 0) dateCol else 0,
            originCol = if (originCol >= 0) originCol else 1,
            locationCol = if (locationCol >= 0) locationCol else 3,
            statusCol = if (statusCol >= 0) statusCol else 4
        )
    }

    internal fun parseJsonStringStrict(input: String): String {
        val s = input.removePrefix("\uFEFF").trim()
        require(s.length >= 2 && s.first() == '"' && s.last() == '"') { "Not a complete JSON string" }
        val out = StringBuilder(s.length)
        var i = 1
        val end = s.length - 1
        while (i < end) {
            val c = s[i]
            if (c == '"') {
                throw IllegalArgumentException("Unescaped quote inside JSON string")
            }
            if (c != '\\') {
                out.append(c)
                i++
                continue
            }
            i++
            require(i < end) { "Trailing backslash" }
            when (val esc = s[i]) {
                '"' -> out.append('"')
                '\\' -> out.append('\\')
                '/' -> out.append('/')
                'b' -> out.append('\b')
                'f' -> out.append('\u000C')
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                't' -> out.append('\t')
                'u' -> {
                    require(i + 4 < end) { "Truncated unicode escape" }
                    val hex = s.substring(i + 1, i + 5)
                    out.append(hex.toInt(16).toChar())
                    i += 4
                }
                else -> throw IllegalArgumentException("Unsupported JSON escape \\$esc")
            }
            i++
        }
        return out.toString()
    }

    private fun fallbackUnescape(input: String): String {
        var text = input.removePrefix("\uFEFF").trim()
        if (text.startsWith("\"")) text = text.drop(1)
        if (text.endsWith("\"")) text = text.dropLast(1)
        return text
            .replace("\\\"", "\"")
            .replace("\\/", "/")
            .replace("\\r\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\n", "\n")
            .replace("\\t", "\t")
            .replace("\\\\", "\\")
    }

    internal fun parseEventDateToEpochMs(rawDate: String): Long {
        val cleaned = rawDate.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return 0L

        return runCatching {
            val ldt = LocalDateTime.parse(cleaned, STRICT_DATE_FORMATTER)
            ldt.atZone(DHAKA_ZONE).toInstant().toEpochMilli()
        }.getOrDefault(0L)
    }

    private fun cleanCellText(raw: String): String {
        return raw.replace(Regex("[ ]+"), " ").trim()
    }

    private fun emptyResult(
        originCode: String?,
        status: ParseStatus,
        rejectedRowCount: Int = 0
    ): ParsedTrackingResult {
        return ParsedTrackingResult(
            events = emptyList(),
            originCountryCode = originCode,
            isDelivered = false,
            latestStage = TrackingStage.UNKNOWN_UPDATE,
            highestStepperIndex = 0,
            status = status,
            rejectedRowCount = rejectedRowCount
        )
    }
}
