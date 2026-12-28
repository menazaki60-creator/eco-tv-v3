package com.navytv.player.data

/**
 * Matches a playlist channel to a guide channel without tvg-id.
 * Order: the user's manual mapping, then exact tvg-id, then strict normalized name equality.
 */
object GuideMatcher {

    private val QUALITY = Regex(
        "\\b(uhd|fhd|hd|sd|hq|4k|8k|hevc|h\\.?265|h\\.?264|avc|1080[pi]?|720[pi]?|576[pi]?|480[pi]?|2160p|265|264)\\b"
    )
    private val NOISE = Regex("\\b(fta|vip|multi|backup|test|raw|plus|live|channel|tv)\\b")
    private val BRACKETED = Regex("[\\[\\(\\{][^\\]\\)\\}]*[\\]\\)\\}]")
    private val COUNTRY_PREFIX = Regex("^\\s*(\\||\\[)?\\s*([a-z]{2,3})\\s*(\\]|\\||:)\\s*")
    private val LEADING_NUMBER = Regex("^\\s*\\d{1,4}\\s*[.\\-|:]?\\s*")
    private val ARABIC_DIACRITICS = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")

    fun normalize(name: String): String {
        var s = name.lowercase()
        s = ARABIC_DIACRITICS.replace(s, "")
        s = BRACKETED.replace(s, " ")
        s = s.replace('\u0623', '\u0627').replace('\u0625', '\u0627').replace('\u0622', '\u0627')
            .replace('\u0649', '\u064A').replace('\u0629', '\u0647')
        s = COUNTRY_PREFIX.replace(s, " ")
        s = LEADING_NUMBER.replace(s, " ")
        s = QUALITY.replace(s, " ")
        s = NOISE.replace(s, " ")
        s = s.replace(Regex("[^a-z0-9\\u0600-\\u06FF]+"), " ")
        s = s.trim().replace(Regex("\\s+"), " ")
        // the merged guide writes the country into the name ("Al Jadeed.ae", "OSN Comedy.uk")
        val parts = s.split(' ')
        if (parts.size > 1 && parts.last() in COUNTRY_CODES) s = parts.dropLast(1).joinToString(" ")
        return s
    }

    private val COUNTRY_CODES = setOf(
        "ae","uk","us","eg","sa","lb","qa","kw","bh","om","ye","jo","sy","iq","ps","ma","dz","tn",
        "ly","sd","mr","so","tr","ir","ca","fr","de","it","es","nl","ru","cn","jp","kr","in","pk",
        "br","au","se","be","ch","gr","pt","pl","ua","ro","hu","ie","fi","hr","rs","bg","al","am",
        "ge","az","kz","id","my","th","ph","vn","sg","bd","lk","ke","gh","et","ng","za","nz","mx",
        "ar","cl","co","pe","ve","dk","no","at","il","mt","cy","is","lt","lv","ee","si","sk","cz"
    )

    fun match(channel: Channel, guide: Guide, manual: Map<String, String>): String? {
        manual[channel.key]?.let { id ->
            if (guide.programmes.containsKey(id) || guide.displayNames.containsKey(id)) return id
        }
        channel.tvgId?.let { id ->
            if (guide.programmes.containsKey(id) || guide.displayNames.containsKey(id)) return id
        }
        val byName = normalize(channel.name)
        if (byName.isNotEmpty()) {
            guide.normalizedIndex[byName]?.let { return it }
            // "Al Jadeed" against "AlJadeed": the same name with the spaces taken out
            guide.normalizedIndex[byName.replace(" ", "")]?.let { return it }
        }
        channel.tvgName?.let { tn ->
            val byTvg = normalize(tn)
            if (byTvg.isNotEmpty() && byTvg != byName) guide.normalizedIndex[byTvg]?.let { return it }
        }
        // last: the cleaned name the logo lookup uses - "NM: beIN SPORTS 1 hevc" finds "beIN Sports 1"
        if (guide.cleanedIndex.isNotEmpty()) {
            val key = NameClean.key(channel.name)
            if (key.isNotEmpty()) guide.cleanedIndex[key]?.let { return it }
            channel.tvgName?.let { tn ->
                val key2 = NameClean.key(tn)
                if (key2.isNotEmpty() && key2 != key) guide.cleanedIndex[key2]?.let { return it }
            }
        }
        return null
    }
}
