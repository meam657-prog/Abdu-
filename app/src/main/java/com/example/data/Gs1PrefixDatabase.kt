package com.example.data

import com.example.data.model.BarcodeCheckInfo

data class Gs1PrefixEntry(
    val rangeStart: Int,
    val rangeEnd: Int,
    val countryAr: String,
    val countryCode: String,
    val flagEmoji: String,
    val regionAr: String
) {
    val rangeLabel: String
        get() = if (rangeStart == rangeEnd) {
            rangeStart.toString().padStart(3, '0')
        } else {
            "${rangeStart.toString().padStart(3, '0')}–${rangeEnd.toString().padStart(3, '0')}"
        }
}

object Gs1PrefixDatabase {

    val entries: List<Gs1PrefixEntry> = listOf(
        // Arab World / Middle East
        Gs1PrefixEntry(628, 628, "المملكة العربية السعودية", "SA", "🇸🇦", "الشرق الأوسط"),
        Gs1PrefixEntry(629, 629, "الإمارات العربية المتحدة", "AE", "🇦🇪", "الشرق الأوسط"),
        Gs1PrefixEntry(622, 622, "مصر", "EG", "🇪🇬", "الشرق الأوسط"),
        Gs1PrefixEntry(625, 625, "الأردن", "JO", "🇯🇴", "الشرق الأوسط"),
        Gs1PrefixEntry(627, 627, "الكويت", "KW", "🇰🇼", "الشرق الأوسط"),
        Gs1PrefixEntry(630, 630, "قطر", "QA", "🇶🇦", "الشرق الأوسط"),
        Gs1PrefixEntry(608, 608, "البحرين", "BH", "🇧🇭", "الشرق الأوسط"),
        Gs1PrefixEntry(621, 621, "سوريا", "SY", "🇸🇾", "الشرق الأوسط"),
        Gs1PrefixEntry(528, 528, "لبنان", "LB", "🇱🇧", "الشرق الأوسط"),
        Gs1PrefixEntry(624, 624, "ليبيا", "LY", "🇱🇾", "شمال أفريقيا"),
        Gs1PrefixEntry(619, 619, "تونس", "TN", "🇹🇳", "شمال أفريقيا"),
        Gs1PrefixEntry(613, 613, "الجزائر", "DZ", "🇩🇿", "شمال أفريقيا"),
        Gs1PrefixEntry(611, 611, "المغرب", "MA", "🇲🇦", "شمال أفريقيا"),
        Gs1PrefixEntry(623, 623, "فلسطين", "PS", "🇵🇸", "الشرق الأوسط"),
        Gs1PrefixEntry(620, 620, "تنزانيا", "TZ", "🇹🇿", "أفريقيا"),
        Gs1PrefixEntry(626, 626, "إيران", "IR", "🇮🇷", "آسيا"),
        Gs1PrefixEntry(729, 729, "أراضي الشرق الأوسط (729)", "IL", "🌐", "الشرق الأوسط"),
        Gs1PrefixEntry(868, 869, "تركيا", "TR", "🇹🇷", "الشرق الأوسط"),

        // Europe
        Gs1PrefixEntry(300, 379, "فرنسا وموناكو", "FR", "🇫🇷", "أوروبا"),
        Gs1PrefixEntry(380, 380, "بلغاريا", "BG", "🇧🇬", "أوروبا"),
        Gs1PrefixEntry(383, 383, "سلوفينيا", "SI", "🇸🇮", "أوروبا"),
        Gs1PrefixEntry(385, 385, "كرواتيا", "HR", "🇭🇷", "أوروبا"),
        Gs1PrefixEntry(387, 387, "البوسنة والهرسك", "BA", "🇧🇦", "أوروبا"),
        Gs1PrefixEntry(400, 440, "ألمانيا", "DE", "🇩🇪", "أوروبا"),
        Gs1PrefixEntry(460, 469, "روسيا", "RU", "🇷🇺", "أوروبا"),
        Gs1PrefixEntry(471, 471, "تايوان", "TW", "🇹🇼", "آسيا"),
        Gs1PrefixEntry(474, 474, "إستونيا", "EE", "🇪🇪", "أوروبا"),
        Gs1PrefixEntry(475, 475, "لاتفيا", "LV", "🇱🇻", "أوروبا"),
        Gs1PrefixEntry(476, 476, "أذربيجان", "AZ", "🇦🇿", "آسيا"),
        Gs1PrefixEntry(477, 477, "ليتوانيا", "LT", "🇱🇹", "أوروبا"),
        Gs1PrefixEntry(478, 478, "أوزبكستان", "UZ", "🇺🇿", "آسيا"),
        Gs1PrefixEntry(481, 481, "بيلاروسيا", "BY", "🇧🇾", "أوروبا"),
        Gs1PrefixEntry(482, 482, "أوكرانيا", "UA", "🇺🇦", "أوروبا"),
        Gs1PrefixEntry(487, 487, "كازاخستان", "KZ", "🇰🇿", "آسيا"),
        Gs1PrefixEntry(500, 509, "المملكة المتحدة", "GB", "🇬🇧", "أوروبا"),
        Gs1PrefixEntry(520, 521, "اليونان", "GR", "🇬🇷", "أوروبا"),
        Gs1PrefixEntry(529, 529, "قبرص", "CY", "🇨🇾", "أوروبا"),
        Gs1PrefixEntry(535, 535, "مالطا", "MT", "🇲🇹", "أوروبا"),
        Gs1PrefixEntry(539, 539, "أيرلندا", "IE", "🇮🇪", "أوروبا"),
        Gs1PrefixEntry(540, 549, "بلجيكا ولوكسمبورغ", "BE", "🇧🇪", "أوروبا"),
        Gs1PrefixEntry(560, 560, "البرتغال", "PT", "🇵🇹", "أوروبا"),
        Gs1PrefixEntry(569, 569, "آيسلندا", "IS", "🇮🇸", "أوروبا"),
        Gs1PrefixEntry(570, 579, "الدنمارك", "DK", "🇩🇰", "أوروبا"),
        Gs1PrefixEntry(590, 590, "بولندا", "PL", "🇵🇱", "أوروبا"),
        Gs1PrefixEntry(594, 594, "رومانيا", "RO", "🇷🇴", "أوروبا"),
        Gs1PrefixEntry(599, 599, "المجر", "HU", "🇭🇺", "أوروبا"),
        Gs1PrefixEntry(640, 649, "فنلندا", "FI", "🇫🇮", "أوروبا"),
        Gs1PrefixEntry(700, 709, "النرويج", "NO", "🇳🇴", "أوروبا"),
        Gs1PrefixEntry(730, 739, "السويد", "SE", "🇸🇪", "أوروبا"),
        Gs1PrefixEntry(760, 769, "سويسرا", "CH", "🇨🇭", "أوروبا"),
        Gs1PrefixEntry(800, 839, "إيطاليا", "IT", "🇮🇹", "أوروبا"),
        Gs1PrefixEntry(840, 849, "إسبانيا", "ES", "🇪🇸", "أوروبا"),
        Gs1PrefixEntry(858, 858, "سلوفاكيا", "SK", "🇸🇰", "أوروبا"),
        Gs1PrefixEntry(859, 859, "التشيك", "CZ", "🇨🇿", "أوروبا"),
        Gs1PrefixEntry(860, 860, "صربيا", "RS", "🇷🇸", "أوروبا"),
        Gs1PrefixEntry(870, 879, "هولندا", "NL", "🇳🇱", "أوروبا"),
        Gs1PrefixEntry(900, 919, "النمسا", "AT", "🇦🇹", "أوروبا"),

        // Americas
        Gs1PrefixEntry(0, 19, "الولايات المتحدة وكندا", "US", "🇺🇸", "أمريكا الشمالية"),
        Gs1PrefixEntry(30, 39, "الولايات المتحدة (أدوية ومنتجات)", "US", "🇺🇸", "أمريكا الشمالية"),
        Gs1PrefixEntry(60, 99, "الولايات المتحدة وكندا", "US", "🇺🇸", "أمريكا الشمالية"),
        Gs1PrefixEntry(100, 139, "الولايات المتحدة", "US", "🇺🇸", "أمريكا الشمالية"),
        Gs1PrefixEntry(750, 750, "المكسيك", "MX", "🇲🇽", "أمريكا الشمالية"),
        Gs1PrefixEntry(770, 771, "كولومبيا", "CO", "🇨🇴", "أمريكا الجنوبية"),
        Gs1PrefixEntry(779, 779, "الأرجنتين", "AR", "🇦🇷", "أمريكا الجنوبية"),
        Gs1PrefixEntry(780, 780, "تشيلي", "CL", "🇨🇱", "أمريكا الجنوبية"),
        Gs1PrefixEntry(789, 790, "البرازيل", "BR", "🇧🇷", "أمريكا الجنوبية"),

        // Asia & Oceania
        Gs1PrefixEntry(450, 459, "اليابان", "JP", "🇯🇵", "آسيا"),
        Gs1PrefixEntry(490, 499, "اليابان", "JP", "🇯🇵", "آسيا"),
        Gs1PrefixEntry(489, 489, "هونغ كونغ", "HK", "🇭🇰", "آسيا"),
        Gs1PrefixEntry(690, 699, "الصين", "CN", "🇨🇳", "آسيا"),
        Gs1PrefixEntry(880, 880, "كوريا الجنوبية", "KR", "🇰🇷", "آسيا"),
        Gs1PrefixEntry(884, 884, "كمبوديا", "KH", "🇰🇭", "آسيا"),
        Gs1PrefixEntry(885, 885, "تايلاند", "TH", "🇹🇭", "آسيا"),
        Gs1PrefixEntry(888, 888, "سنغافورة", "SG", "🇸🇬", "آسيا"),
        Gs1PrefixEntry(890, 890, "الهند", "IN", "🇮🇳", "آسيا"),
        Gs1PrefixEntry(893, 893, "فيتنام", "VN", "🇻🇳", "آسيا"),
        Gs1PrefixEntry(896, 896, "باكستان", "PK", "🇵🇰", "آسيا"),
        Gs1PrefixEntry(899, 899, "إندونيسيا", "ID", "🇮🇩", "آسيا"),
        Gs1PrefixEntry(930, 939, "أستراليا", "AU", "🇦🇺", "أوقيانوسيا"),
        Gs1PrefixEntry(940, 949, "نيوزيلندا", "NZ", "🇳🇿", "أوقيانوسيا"),
        Gs1PrefixEntry(955, 955, "ماليزيا", "MY", "🇲🇾", "آسيا"),
        Gs1PrefixEntry(958, 958, "ماكاو", "MO", "🇲🇴", "آسيا"),

        // Africa
        Gs1PrefixEntry(600, 601, "جنوب أفريقيا", "ZA", "🇿🇦", "أفريقيا"),
        Gs1PrefixEntry(603, 603, "غانا", "GH", "🇬🇭", "أفريقيا"),
        Gs1PrefixEntry(604, 604, "السنغال", "SN", "🇸🇳", "أفريقيا"),
        Gs1PrefixEntry(615, 615, "نيجيريا", "NG", "🇳🇬", "أفريقيا"),
        Gs1PrefixEntry(616, 616, "كينيا", "KE", "🇰🇪", "أفريقيا"),

        // Special
        Gs1PrefixEntry(977, 977, "دوريات ومجلات دولية (ISSN)", "INT", "📰", "دولي"),
        Gs1PrefixEntry(978, 979, "كتب ومطبوعات دولية (ISBN)", "INT", "📚", "دولي")
    )

    fun decodeBarcode(rawInput: String, detectedFormat: String? = null): BarcodeCheckInfo {
        val cleaned = rawInput.trim().filter { it.isDigit() }
        val normalized = if (cleaned.isNotEmpty()) cleaned else rawInput.trim()

        val formatLabel = when {
            !detectedFormat.isNullOrBlank() -> detectedFormat
            cleaned.length == 13 -> "EAN-13"
            cleaned.length == 12 -> "UPC-A"
            cleaned.length == 8 -> "EAN-8"
            cleaned.length == 14 -> "GTIN-14"
            rawInput.trim().startsWith("http", ignoreCase = true) -> "QR Code"
            else -> "رمز منتج"
        }

        // Pad UPC-A (12 digits) with a leading 0 to match GS1 EAN-13 prefixes
        val ean13Equivalent = when (cleaned.length) {
            12 -> "0$cleaned"
            14 -> cleaned.drop(1)
            else -> cleaned
        }

        val prefix = if (ean13Equivalent.length >= 3) ean13Equivalent.take(3) else ""
        val prefixNum = prefix.toIntOrNull()
        val matched = if (prefixNum != null) {
            entries.firstOrNull { prefixNum in it.rangeStart..it.rangeEnd }
        } else null

        val checkDigitResult = calculateCheckDigitValidity(cleaned)

        return BarcodeCheckInfo(
            normalizedCode = normalized,
            formatLabel = formatLabel,
            prefix = prefix,
            registeredCountryAr = matched?.countryAr ?: "غير مدرج في نطاق GS1 الأساسي",
            countryCode = matched?.countryCode ?: "UN",
            flagEmoji = matched?.flagEmoji ?: "🌍",
            isCheckDigitValid = checkDigitResult?.first,
            expectedCheckDigit = checkDigitResult?.second
        )
    }

    /**
     * Returns Pair(isValid, expectedCheckDigit) for EAN-8, UPC-A (12), EAN-13, GTIN-14.
     */
    private fun calculateCheckDigitValidity(digits: String): Pair<Boolean, Int>? {
        if (digits.length !in listOf(8, 12, 13, 14) || !digits.all { it.isDigit() }) return null
        val payload = digits.dropLast(1)
        val actual = digits.last().digitToInt()
        var sum = 0
        payload.reversed().forEachIndexed { index, ch ->
            val weight = if (index % 2 == 0) 3 else 1
            sum += ch.digitToInt() * weight
        }
        val expected = (10 - (sum % 10)) % 10
        return (actual == expected) to expected
    }

    fun flagEmojiFromIso(isoCode: String?): String {
        val code = isoCode?.trim()?.uppercase().orEmpty()
        if (code.length != 2 || !code.all { it in 'A'..'Z' }) return "🌍"
        val first = Character.codePointAt(code, 0) - 'A'.code + 0x1F1E6
        val second = Character.codePointAt(code, 1) - 'A'.code + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    fun searchEntries(query: String): List<Gs1PrefixEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return entries
        return entries.filter { entry ->
            entry.countryAr.lowercase().contains(q) ||
                entry.regionAr.lowercase().contains(q) ||
                entry.countryCode.lowercase().contains(q) ||
                entry.rangeLabel.contains(q) ||
                q.toIntOrNull()?.let { it in entry.rangeStart..entry.rangeEnd } == true
        }
    }
}
