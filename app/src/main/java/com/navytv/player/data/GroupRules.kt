package com.navytv.player.data

/**
 * Which group a channel belongs to. A channel goes in the group that names its kind when it has
 * one - MBC, OSN, News - and only otherwise stays in its country group, which is where the
 * playlist files it. Nothing is invented: a channel that matches none of these rules keeps the
 * group its playlist gave it.
 */
object GroupRules {

    const val MBC = "MBC"
    const val OSN = "OSN"
    const val NEWS = "أخبار | NEWS"

    /** brands that are news before they are a country */
    private val NEWS_BRANDS = listOf(
        "al jazeera", "aljazeera", "الجزيرة",
        "al arabiya", "alarabiya", "العربية",
        "al hadath", "الحدث",
        "sky news", "سكاي نيوز",
        "bbc", "بي بي سي",
        "cnn", "سي ان ان",
        "cnbc", "euronews", "يورونيوز", "france 24", "فرانس 24",
        "dw", "deutsche welle", "دي دبليو",
        "rt", "russia today", "روسيا اليوم",
        "al mayadeen", "الميادين",
        "al manar", "المنار",
        "al ekhbariya", "الإخبارية", "الاخبارية",
        "alhurra", "الحرة",
        "al alam", "العالم",
        "trt arabi", "trt عربي",
        "alghad", "الغد",
        "asharq", "الشرق",
        "al aqsa", "الأقصى",
        "extra news", "اكسترا نيوز", "إكسترا نيوز",
        "al kahera", "cairo news", "القاهرة الإخبارية", "القاهره الاخباريه",
        "nile news", "النيل للأخبار", "النيل للاخبار",
        "on news", "cbc extra", "al jadeed news", "lbci news",
        "news", "أخبار", "اخبار", "نيوز"
    )

    /** a Latin brand has to be its own word: "5Sport 4K" is not RT and "Al Alamiya" is not Alam */
    private fun hit(text: String, brand: String): Boolean {
        if (brand.any { it.code in 0x0600..0x06FF }) return text.contains(brand)
        return Regex("\\b" + Regex.escape(brand.trim()) + "\\b").containsMatchIn(text)
    }

    fun groupFor(channel: Channel): String {
        val both = channel.name.lowercase() + " " + NameClean.display(channel.name).lowercase()
        if (hit(both, "mbc")) return MBC
        if (hit(both, "osn")) return OSN
        for (brand in NEWS_BRANDS) if (hit(both, brand)) return NEWS
        return channel.group
    }
}
