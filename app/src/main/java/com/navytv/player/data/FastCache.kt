package com.navytv.player.data

/**
 * Compact caches of the two things the app needs before its first frame: the parsed channel list
 * and the parsed guide. They are plain tab separated text, so opening the app reads lines instead
 * of parsing an M3U file and a 15 MB XMLTV file, which is what made every launch slow.
 */
object FastCache {

    private fun clean(s: String?): String =
        (s ?: "").replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    fun encodeChannels(p: Playlist): String = buildString {
        for (c in p.channels) {
            append(clean(c.group)).append('\t')
            append(c.number).append('\t')
            append(clean(c.name)).append('\t')
            append(clean(c.logo)).append('\t')
            append(clean(c.tvgId)).append('\t')
            append(clean(c.key)).append('\t')
            append(clean(c.url)).append('\t')
            append(clean(c.tvgName)).append('\t')
            append(clean(c.country)).append('\t')
            append(clean(c.language)).append('\n')
        }
    }

    fun decodeChannels(text: String): Playlist? {
        val channels = ArrayList<Channel>(1024)
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val f = line.split('\t')
            if (f.size < 8) continue
            channels.add(
                Channel(
                    key = f[5],
                    name = f[2],
                    url = f[6],
                    logo = f[3].takeIf { it.isNotBlank() },
                    group = f[0],
                    number = f[1].toIntOrNull() ?: 0,
                    tvgId = f[4].takeIf { it.isNotBlank() },
                    tvgName = f[7].takeIf { it.isNotBlank() },
                    country = f.getOrNull(8)?.takeIf { it.isNotBlank() },
                    language = f.getOrNull(9)?.takeIf { it.isNotBlank() }
                )
            )
        }
        if (channels.isEmpty()) return null
        return Playlist(channels, channels.map { it.group }.distinct())
    }

    fun encodeGuide(g: Guide): String = buildString {
        for (id in g.channelIds) {
            append("C\t").append(clean(id)).append('\t').append(clean(g.displayNames[id] ?: id)).append('\n')
        }
        for ((id, list) in g.programmes) {
            for (p in list) {
                append("P\t").append(clean(id)).append('\t')
                    .append(p.startMs).append('\t').append(p.endMs).append('\t')
                    .append(clean(p.title)).append('\t')
                    .append(clean(p.desc)).append('\t')
                    .append(clean(p.icon)).append('\t')
                    .append(clean(p.category)).append('\t')
                    .append(clean(p.year)).append('\n')
            }
        }
    }

    fun decodeGuide(text: String): Guide? {
        val channelIds = LinkedHashSet<String>()
        val names = LinkedHashMap<String, String>()
        val programmes = HashMap<String, MutableList<Programme>>()
        for (line in text.lineSequence()) {
            if (line.isEmpty()) continue
            val f = line.split('\t')
            if (f[0] == "C" && f.size >= 3) {
                channelIds.add(f[1])
                names[f[1]] = f[2]
            } else if (f[0] == "P" && f.size >= 8) {
                val start = f[2].toLongOrNull() ?: continue
                val end = f[3].toLongOrNull() ?: continue
                programmes.getOrPut(f[1]) { ArrayList() }.add(
                    Programme(
                        channelId = f[1],
                        title = f[4],
                        desc = f[5].takeIf { it.isNotBlank() },
                        startMs = start,
                        endMs = end,
                        icon = f[6].takeIf { it.isNotBlank() },
                        category = f[7].takeIf { it.isNotBlank() },
                        year = f.getOrNull(8)?.takeIf { it.isNotBlank() }
                    )
                )
            }
        }
        if (programmes.isEmpty()) return null
        for (list in programmes.values) list.sortBy { it.startMs }
        val normalized = HashMap<String, String>()
        for (id in channelIds) {
            val byName = GuideMatcher.normalize(names[id] ?: id)
            if (byName.isNotEmpty()) { normalized[byName] = id; normalized[byName.replace(" ", "")] = id }
            val byId = GuideMatcher.normalize(id)
            if (byId.isNotEmpty() && byId != byName) normalized[byId] = id
        }
        val cleaned = HashMap<String, String>()
        for (id in channelIds) {
            val k = NameClean.key(names[id] ?: id)
            if (k.isNotEmpty()) cleaned[k] = id
            val kId = NameClean.key(id)
            if (kId.isNotEmpty() && kId != k) cleaned[kId] = id
        }
        return Guide(channelIds.toList(), names, programmes, normalized, cleaned)
    }
}
