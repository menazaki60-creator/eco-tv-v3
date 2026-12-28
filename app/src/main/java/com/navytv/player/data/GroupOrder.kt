package com.navytv.player.data

/**
 * The order he set for the groups: Lebanon, Egypt, news, MBC, OSN, the Gulf, Arabic documentaries,
 * films, series, USA, UK, then sports and kids last. A group he did not name keeps its alphabetical
 * place between the named ones and sports, and groups are never merged: each stays its own row.
 */
object GroupOrder {

    private val NAMED = listOf(
        "لبنان", "lebanon",
        "مصر", "egypt",
        "أخبار", "اخبار", "news",
        "mbc",
        "osn",
        "الإمارات", "الامارات", "uae",
        "قطر", "qatar",
        "وثائقي", "وثائقية", "documentary", "documentaries",
        "أفلام", "افلام", "movies", "films",
        "مسلسلات", "series",
        "أمريكا", "امريكا", "usa", "united states",
        "بريطانيا", "uk", "britain"
    )
    private val LAST = listOf("رياضة", "sport", "sports", "أطفال", "اطفال", "kids", "children")

    /** lower is earlier; unnamed groups sort between the named ones and the sports/kids tail */
    fun rank(group: String): Int {
        val g = group.lowercase()
        NAMED.forEachIndexed { i, k -> if (g.contains(k)) return i }
        LAST.forEachIndexed { i, k -> if (g.contains(k)) return 1000 + i }
        return 500
    }

    fun <T> sort(groups: List<T>, name: (T) -> String): List<T> =
        groups.sortedWith(compareBy({ rank(name(it)) }, { name(it).lowercase() }))
}
