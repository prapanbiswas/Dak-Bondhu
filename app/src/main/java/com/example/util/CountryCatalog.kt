package com.example.util

import java.util.Locale

data class CountryInfo(
    val code: String,
    val nameEn: String,
    val nameBn: String
) {
    val flagEmoji: String get() = CountryCatalog.isoToFlagEmoji(code)
}

object CountryCatalog {

    private val BANGLA_LOCALE: Locale = Locale.forLanguageTag("bn")

    private val banglaNames: Map<String, String> = mapOf(
        "BD" to "বাংলাদেশ",
        "US" to "যুক্তরাষ্ট্র",
        "GB" to "যুক্তরাজ্য",
        "CA" to "কানাডা",
        "AU" to "অস্ট্রেলিয়া",
        "IN" to "ভারত",
        "CN" to "চীন",
        "JP" to "জাপান",
        "DE" to "জার্মানি",
        "FR" to "ফ্রান্স",
        "IT" to "ইতালি",
        "ES" to "স্পেন",
        "NL" to "নেদারল্যান্ডস",
        "BE" to "বেলজিয়াম",
        "CH" to "সুইজারল্যান্ড",
        "SE" to "সুইডেন",
        "NO" to "নরওয়ে",
        "DK" to "ডেনমার্ক",
        "FI" to "ফিনল্যান্ড",
        "IE" to "আয়ারল্যান্ড",
        "PT" to "পর্তুগাল",
        "AT" to "অস্ট্রিয়া",
        "PL" to "পোল্যান্ড",
        "GR" to "গ্রিস",
        "CZ" to "চেকিয়া",
        "RO" to "রোমানিয়া",
        "HU" to "হাঙ্গেরি",
        "RU" to "রাশিয়া",
        "UA" to "ইউক্রেন",
        "TR" to "তুরস্ক",
        "AE" to "সংযুক্ত আরব আমিরাত",
        "SA" to "সৌদি আরব",
        "QA" to "কাতার",
        "KW" to "কুয়েত",
        "OM" to "ওমান",
        "BH" to "বাহরাইন",
        "JO" to "জর্ডান",
        "SG" to "সিঙ্গাপুর",
        "MY" to "মালয়েশিয়া",
        "TH" to "থাইল্যান্ড",
        "ID" to "ইন্দোনেশিয়া",
        "PH" to "ফিলিপাইন",
        "VN" to "ভিয়েতনাম",
        "KR" to "দক্ষিণ কোরিয়া",
        "TW" to "তাইওয়ান",
        "HK" to "হংকং",
        "PK" to "পাকিস্তান",
        "LK" to "শ্রীলঙ্কা",
        "NP" to "নেপাল",
        "BT" to "ভুটান",
        "MV" to "মালদ্বীপ",
        "MM" to "মিয়ানমার",
        "NZ" to "নিউজিল্যান্ড",
        "ZA" to "দক্ষিণ আফ্রিকা",
        "EG" to "মিশর",
        "NG" to "নাইজেরিয়া",
        "KE" to "কেনিয়া",
        "MA" to "মরক্কো",
        "BR" to "ব্রাজিল",
        "MX" to "মেক্সিকো",
        "AR" to "আর্জেন্টিনা",
        "CL" to "চিলি",
        "CO" to "কলম্বিয়া",
        "IL" to "ইসরায়েল",
        "IQ" to "ইরাক",
        "IR" to "ইরান",
        "AF" to "আফগানিস্তান",
        "UZ" to "উজবেকিস্তান",
        "KZ" to "কাজাখস্তান",
        "BN" to "ব্রুনাই",
        "KH" to "কম্বোডিয়া",
        "LA" to "লাওস",
        "CY" to "সাইপ্রাস",
        "MT" to "মাল্টা",
        "LU" to "লুক্সেমবার্গ"
    )

    private val priorityOrder = listOf(
        "BD", "US", "GB", "CA", "AU", "IN", "CN", "JP", "DE", "FR", "SG", "MY", "MV",
        "AE", "SA", "QA", "KW", "OM", "BH", "KR", "TH", "IT", "ES", "NL", "TR"
    )

    /**
     * Full ISO 3166-1 alpha-2 country list built from JVM/Android Locale.getISOCountries()
     * so every country is supported for both picking and HTML name matching.
     */
    val countries: List<CountryInfo> by lazy {
        val all = Locale.getISOCountries().map { rawCode ->
            val code = rawCode.uppercase(Locale.US)
            val regionLocale = Locale.Builder().setRegion(code).build()
            val en = regionLocale.getDisplayCountry(Locale.ENGLISH)
                .takeIf { it.isNotBlank() } ?: code
            val bn = banglaNames[code]
                ?: regionLocale.getDisplayCountry(BANGLA_LOCALE)
                    .takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
                ?: en
            CountryInfo(code = code, nameEn = en, nameBn = bn)
        }
        val priorityRank = priorityOrder.withIndex().associate { it.value to it.index }
        all.sortedWith(
            compareBy<CountryInfo> { priorityRank[it.code] ?: Int.MAX_VALUE }
                .thenBy { it.nameEn }
        )
    }

    private val byCode: Map<String, CountryInfo> by lazy {
        countries.associateBy { it.code }
    }

    private val nameToCode: Map<String, String> by lazy {
        buildMap {
            countries.forEach { info ->
                put(normalizeNameKey(info.nameEn), info.code)
            }
            aliases.forEach { (alias, code) ->
                put(normalizeNameKey(alias), code)
            }
        }
    }

    private val aliases: Map<String, String> = mapOf(
        "USA" to "US",
        "U.S.A." to "US",
        "U.S." to "US",
        "UNITED STATES OF AMERICA" to "US",
        "AMERICA" to "US",
        "UK" to "GB",
        "U.K." to "GB",
        "GREAT BRITAIN" to "GB",
        "ENGLAND" to "GB",
        "UNITED KINGDOM OF GREAT BRITAIN" to "GB",
        "UAE" to "AE",
        "U.A.E." to "AE",
        "KOREA" to "KR",
        "KOREA, REPUBLIC OF" to "KR",
        "REPUBLIC OF KOREA" to "KR",
        "SOUTH KOREA" to "KR",
        "NORTH KOREA" to "KP",
        "KOREA, DEMOCRATIC PEOPLE'S REPUBLIC OF" to "KP",
        "KSA" to "SA",
        "KINGDOM OF SAUDI ARABIA" to "SA",
        "CZECH REPUBLIC" to "CZ",
        "CZECHIA" to "CZ",
        "PEOPLE'S REPUBLIC OF CHINA" to "CN",
        "CHINA, PEOPLE'S REPUBLIC OF" to "CN",
        "PRC" to "CN",
        "HONG KONG SAR" to "HK",
        "MACAO" to "MO",
        "MACAU" to "MO",
        "TAIWAN, PROVINCE OF CHINA" to "TW",
        "HOLLAND" to "NL",
        "THE NETHERLANDS" to "NL",
        "TURKIYE" to "TR",
        "TÜRKIYE" to "TR",
        "RUSSIAN FEDERATION" to "RU",
        "RUSSIA" to "RU",
        "IRAN, ISLAMIC REPUBLIC OF" to "IR",
        "IRAN" to "IR",
        "VIET NAM" to "VN",
        "VIETNAM" to "VN",
        "BRUNEI DARUSSALAM" to "BN",
        "LAO PEOPLE'S DEMOCRATIC REPUBLIC" to "LA",
        "SYRIAN ARAB REPUBLIC" to "SY",
        "TANZANIA, UNITED REPUBLIC OF" to "TZ",
        "BOLIVIA, PLURINATIONAL STATE OF" to "BO",
        "VENEZUELA, BOLIVARIAN REPUBLIC OF" to "VE",
        "MOLDOVA, REPUBLIC OF" to "MD",
        "MYANMAR" to "MM",
        "BURMA" to "MM",
        "REPUBLIC OF MALDIVES" to "MV",
        "MALDIVES" to "MV"
    )

    private val invalidCountryTokens = setOf(
        "NOT FOUND",
        "UNKNOWN",
        "N/A",
        "NA",
        "NONE",
        "NULL",
        "-",
        "--"
    )

    private fun normalizeNameKey(raw: String): String {
        return raw.trim()
            .uppercase(Locale.US)
            .replace(Regex("[.,()'\"]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Converts a 2-letter ISO country code into regional indicator flag emoji.
     */
    fun isoToFlagEmoji(isoCode: String?): String {
        val code = isoCode?.trim()?.uppercase(Locale.US) ?: return "🌐"
        if (code.length != 2 || !code[0].isLetter() || !code[1].isLetter()) return "🌐"
        val first = 0x1F1E6 + (code[0] - 'A')
        val second = 0x1F1E6 + (code[1] - 'A')
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    fun getName(isoCode: String?, isBangla: Boolean = false): String {
        val code = isoCode?.trim()?.uppercase(Locale.US) ?: return if (isBangla) "অজানা" else "Unknown"
        val found = byCode[code]
        if (found != null) {
            return if (isBangla) found.nameBn else found.nameEn
        }
        val localeName = Locale.Builder().setRegion(code).build()
            .getDisplayCountry(if (isBangla) BANGLA_LOCALE else Locale.ENGLISH)
        return if (localeName.isNotBlank() && !localeName.equals(code, ignoreCase = true)) {
            localeName
        } else {
            code
        }
    }

    fun findCodeFromText(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val trimmed = rawText.trim()
        val upper = trimmed.uppercase(Locale.US)
        if (upper in invalidCountryTokens) return null

        if (upper.length == 2 && upper.all { it in 'A'..'Z' }) {
            if (byCode.containsKey(upper)) return upper
        }

        val normalized = normalizeNameKey(trimmed)
        if (normalized in invalidCountryTokens) return null

        nameToCode[normalized]?.let { return it }

        // Fallback partial/word-boundary match against aliases and all ISO names
        aliases.entries.firstOrNull { (alias, _) ->
            val key = normalizeNameKey(alias)
            normalized == key || Regex("\\b${Regex.escape(key)}\\b").containsMatchIn(normalized)
        }?.let { return it.value }

        countries.firstOrNull { info ->
            val key = normalizeNameKey(info.nameEn)
            key.length >= 4 && (normalized == key || Regex("\\b${Regex.escape(key)}\\b").containsMatchIn(normalized))
        }?.let { return it.code }

        return null
    }
}
