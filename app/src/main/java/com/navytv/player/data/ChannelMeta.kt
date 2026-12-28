package com.navytv.player.data

/**
 * What the playlist itself says about a channel. His provider writes every group as
 * "لبنان | LEBANON" or "رياضة | SPORTS", so the Arabic half is the value. A field the playlist
 * does not carry stays null and its row is hidden: nothing here is invented.
 */
object ChannelMeta {

    private val COUNTRIES = setOf(
        "لبنان", "سوريا", "الأردن", "فلسطين", "مصر", "العراق", "السعودية", "الإمارات", "قطر",
        "الكويت", "البحرين", "عُمان", "عمان", "اليمن", "المغرب", "الجزائر", "تونس", "ليبيا",
        "السودان", "موريتانيا", "الصومال", "جيبوتي", "تركيا", "إيران", "أمريكا", "الولايات المتحدة",
        "كندا", "بريطانيا", "فرنسا", "ألمانيا", "إيطاليا", "إسبانيا", "هولندا", "روسيا", "الصين",
        "اليابان", "كوريا", "الهند", "باكستان", "أفغانستان", "البرازيل", "الأرجنتين", "المكسيك",
        "أستراليا", "السويد", "النرويج", "الدنمارك", "بلجيكا", "سويسرا", "النمسا", "اليونان",
        "البرتغال", "بولندا", "أوكرانيا", "رومانيا", "المجر", "أيرلندا", "فنلندا", "كرواتيا",
        "صربيا", "بلغاريا", "ألبانيا", "أرمينيا", "جورجيا", "أذربيجان", "كازاخستان", "إندونيسيا",
        "ماليزيا", "تايلاند", "الفلبين", "فيتنام", "سنغافورة", "بنغلاديش", "سريلانكا", "كينيا",
        "غانا", "إثيوبيا", "نيجيريا", "جنوب أفريقيا"
    )

    private val GENRES = setOf(
        "رياضة", "أخبار", "اخبار", "أفلام", "افلام", "مسلسلات", "أطفال", "اطفال", "وثائقي",
        "وثائقية", "موسيقى", "ديني", "دينية", "ترفيه", "طبخ", "سفر", "تعليم", "برامج", "منوعة",
        "متنوعة", "عامة", "أزياء", "أفلام ومسلسلات"
    )

    private val COUNTRY_CODES = mapOf(
        "lb" to "لبنان", "sy" to "سوريا", "jo" to "الأردن", "ps" to "فلسطين", "eg" to "مصر",
        "iq" to "العراق", "sa" to "السعودية", "ae" to "الإمارات", "qa" to "قطر", "kw" to "الكويت",
        "bh" to "البحرين", "om" to "عُمان", "ye" to "اليمن", "ma" to "المغرب", "dz" to "الجزائر",
        "tn" to "تونس", "ly" to "ليبيا", "sd" to "السودان", "mr" to "موريتانيا", "so" to "الصومال",
        "tr" to "تركيا", "ir" to "إيران", "us" to "أمريكا", "ca" to "كندا", "gb" to "بريطانيا",
        "uk" to "بريطانيا", "fr" to "فرنسا", "de" to "ألمانيا", "it" to "إيطاليا", "es" to "إسبانيا",
        "nl" to "هولندا", "ru" to "روسيا", "cn" to "الصين", "jp" to "اليابان", "kr" to "كوريا",
        "in" to "الهند", "br" to "البرازيل", "au" to "أستراليا", "se" to "السويد", "be" to "بلجيكا",
        "ch" to "سويسرا"
    )

    private val LANGUAGE_CODES = mapOf(
        "ar" to "عربية", "arabic" to "عربية", "en" to "إنكليزية", "english" to "إنكليزية",
        "fr" to "فرنسية", "french" to "فرنسية", "tr" to "تركية", "turkish" to "تركية",
        "es" to "إسبانية", "spanish" to "إسبانية", "de" to "ألمانية", "german" to "ألمانية",
        "it" to "إيطالية", "italian" to "إيطالية", "ru" to "روسية", "russian" to "روسية",
        "ur" to "أردية", "urdu" to "أردية", "hi" to "هندية", "hindi" to "هندية",
        "ku" to "كردية", "kurdish" to "كردية", "fa" to "فارسية", "persian" to "فارسية",
        "pt" to "برتغالية", "portuguese" to "برتغالية", "am" to "أمهرية", "sw" to "سواحيلية"
    )

    /** the Arabic half of "X | Y", or the only part there is */
    private fun arabicHalf(group: String?): String? {
        val parts = group?.split('|')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        if (parts.isEmpty()) return null
        return parts.firstOrNull { part -> part.any { it.code in 0x0600..0x06FF } } ?: parts.first()
    }

    private fun isArabic(text: String): Boolean = text.any { it.code in 0x0600..0x06FF }

    fun country(channel: Channel): String? {
        val raw = channel.country?.trim()?.takeIf { it.isNotEmpty() }
        if (raw != null) {
            COUNTRY_CODES[raw.lowercase()]?.let { return it }
            if (isArabic(raw)) return raw
        }
        val half = arabicHalf(channel.group) ?: return null
        return half.takeIf { it in COUNTRIES }
    }

    fun language(channel: Channel): String? {
        val raw = channel.language?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        LANGUAGE_CODES[raw.lowercase()]?.let { return it }
        return raw.takeIf { isArabic(it) }
    }

    private val ISO = mapOf(
        "لبنان" to "LB", "سوريا" to "SY", "الأردن" to "JO", "فلسطين" to "PS", "مصر" to "EG",
        "العراق" to "IQ", "السعودية" to "SA", "الإمارات" to "AE", "قطر" to "QA", "الكويت" to "KW",
        "البحرين" to "BH", "عُمان" to "OM", "عمان" to "OM", "اليمن" to "YE", "المغرب" to "MA",
        "الجزائر" to "DZ", "تونس" to "TN", "ليبيا" to "LY", "السودان" to "SD", "موريتانيا" to "MR",
        "الصومال" to "SO", "تركيا" to "TR", "إيران" to "IR", "أمريكا" to "US", "كندا" to "CA",
        "بريطانيا" to "GB", "فرنسا" to "FR", "ألمانيا" to "DE", "إيطاليا" to "IT", "إسبانيا" to "ES",
        "هولندا" to "NL", "روسيا" to "RU", "الصين" to "CN", "اليابان" to "JP", "كوريا" to "KR",
        "الهند" to "IN", "باكستان" to "PK", "البرازيل" to "BR", "أستراليا" to "AU", "السويد" to "SE",
        "بلجيكا" to "BE", "سويسرا" to "CH"
    )

    /** the country as the logo library writes it, for the lookup hint */
    fun iso(channel: Channel): String? {
        val raw = channel.country?.trim()
        if (raw != null && raw.length == 2 && raw.all { it.isLetter() }) return raw.uppercase()
        return country(channel)?.let { ISO[it] }
    }

    /** the programme's own category first, then the group when the group names a genre */
    fun genre(channel: Channel, programmeCategory: String?): String? {
        programmeCategory?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        val half = arabicHalf(channel.group) ?: return null
        return half.takeIf { it in GENRES }
    }
}
