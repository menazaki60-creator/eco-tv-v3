package com.navytv.player.data

/**
 * The playlist's names are written for a machine ("NM: beIN SPORTS 1 hevc", "F: ALKASS 3 HD").
 * This turns one into the channel's real name for the screen, and into a key that the logo
 * library and the guide both understand. The raw name stays on the Channel and is what search
 * and diagnostics use.
 */
object NameClean {

    private val PREFIX = Regex(
        "^(nm|ar|fr|uk|us|de|es|it|tr|en|f|hd|sd|tv|ch|channel|قناة|باقة)\\s*[:|\\-]\\s*",
        RegexOption.IGNORE_CASE
    )
    private val BRACKETS = Regex("[\\[\\(\\{][^\\]\\)\\}]*[\\]\\)\\}]")
    private val QUALITY = Regex(
        "\\b(fhd|uhd|hd|sd|hq|4k|8k|raw|hevc|h\\.?265|h\\.?264|avc|vip|plus|backup|test|multi|" +
            "1080[pi]?|720[pi]?|576[pi]?|480[pi]?|2160p|1080|720)\\b",
        RegexOption.IGNORE_CASE
    )
    private val DIACRITICS = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val SEPARATORS = Regex("[_\\|/•·]+")

    /** short names that are meant to be shouted, so the tidying leaves them alone */
    private val ACRONYMS = setOf(
        "TV", "MBC", "BBC", "CNN", "MTV", "LBC", "OTV", "NBN", "RT", "DW", "CCTV", "ATV", "SBS",
        "ABC", "NBC", "CBS", "UAE", "USA", "UK", "FM", "HBO", "NBA", "NHK", "ZEE", "ART", "ONE",
        "LDC", "NTV", "KTV", "SSC", "AD", "DM"
    )

    private fun strip(raw: String): String {
        var s = DIACRITICS.replace(raw, " ")
        s = s.replace('_', ' ')
        var guard = 0
        while (guard < 3) {
            val next = PREFIX.replace(s, " ")
            if (next == s) break
            s = next
            guard++
        }
        s = BRACKETS.replace(s, " ")
        s = QUALITY.replace(s, " ")
        s = SEPARATORS.replace(s, " ")
        return s.replace(Regex("\\s+"), " ").trim()
    }

    /** what the screen shows: "NM: beIN SPORTS 1 hevc" becomes "beIN Sports 1" */
    fun display(raw: String): String {
        val s = strip(raw)
        if (s.isBlank()) return raw.trim()
        return s.split(' ').joinToString(" ") { word ->
            when {
                word.isEmpty() -> word
                word.uppercase() in ACRONYMS -> word.uppercase()
                word.length > 1 && word == word.uppercase() && word.any { it.isLetter() } ->
                    word.lowercase().replaceFirstChar { it.uppercase() }
                else -> word
            }
        }
    }

    /** the key the logo library and the guide use */
    fun key(raw: String): String {
        val s = strip(raw.lowercase())
        return s.replace(Regex("[^0-9a-z\\u0600-\\u06FF]+"), " ").replace(Regex("\\s+"), " ").trim()
    }
}
