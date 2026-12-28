package com.navytv.player.data

/** One live channel from the user's playlist. */
data class Channel(
    val key: String,
    val name: String,
    val url: String,
    val logo: String?,
    val group: String,
    val number: Int,
    val tvgId: String?,
    val tvgName: String?,
    /** playlist metadata when the provider writes it; null means absent, never guessed */
    val country: String? = null,
    val language: String? = null,
    /** the saved playlist this channel came from, when several are merged */
    val playlist: String? = null
)

data class Playlist(
    val channels: List<Channel>,
    val groups: List<String>
)

/** One XMLTV programme. */
data class Programme(
    val channelId: String,
    val title: String,
    val desc: String?,
    val startMs: Long,
    val endMs: Long,
    val icon: String?,
    val category: String?,
    val year: String?
)

/** Parsed guide: which guide channels exist, their names and their programmes. */
data class Guide(
    val channelIds: List<String>,
    val displayNames: Map<String, String>,
    val programmes: Map<String, List<Programme>>,
    /** normalized display name -> guide channel id */
    val normalizedIndex: Map<String, String>,
    /** the same, built with the cleaner the channel names get, so odd playlist names match too */
    val cleanedIndex: Map<String, String> = emptyMap()
) {
    fun forChannel(id: String?): List<Programme> =
        if (id == null) emptyList() else programmes[id].orEmpty()

    /** the programmes of a channel are kept in time order, so a lookup is a binary search */
    fun now(id: String?, atMs: Long): Programme? {
        val list = forChannel(id)
        var lo = 0
        var hi = list.size - 1
        var found: Programme? = null
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            val p = list[mid]
            if (p.startMs <= atMs) {
                if (atMs < p.endMs) found = p
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return found
    }

    fun next(id: String?, atMs: Long, count: Int): List<Programme> {
        val list = forChannel(id)
        if (list.isEmpty()) return emptyList()
        var lo = 0
        var hi = list.size
        while (lo < hi) {
            val mid = (lo + hi) / 2
            if (list[mid].startMs < atMs) lo = mid + 1 else hi = mid
        }
        val end = (lo + count).coerceAtMost(list.size)
        return if (lo >= end) emptyList() else list.subList(lo, end)
    }

    /** everything that overlaps the window, in time order: one day for the guide list */
    fun day(id: String?, fromMs: Long, toMs: Long): List<Programme> =
        forChannel(id).filter { it.endMs > fromMs && it.startMs < toMs }.sortedBy { it.startMs }
}

/** one episode of a series, as the panel lists it */
data class Episode(
    val id: Int,
    val season: Int,
    val number: Int,
    val title: String,
    val ext: String
)

/** a series opened: its seasons and the episodes inside each one */
data class SeriesDetail(
    val title: String,
    val seasons: List<Int>,
    val episodes: Map<Int, List<Episode>>,
    val cover: String?,
    val plot: String?,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    val year: String? = null,
    val rating: String? = null,
    val duration: String? = null
)

/** one movie, from the panel's own get_vod_info: the first source, before any lookup */
data class VodDetail(
    val title: String,
    val plot: String? = null,
    val cast: String? = null,
    val director: String? = null,
    val genre: String? = null,
    val year: String? = null,
    val rating: String? = null,
    val duration: String? = null,
    val poster: String? = null
)
