package com.navytv.player.data

/**
 * The cleaning and the logo lookup run on every row, every time it is drawn. Both are cached by
 * the raw name here, so scrolling a list of nine hundred channels does no regex work at all after
 * the first pass - this is what keeps the D-pad smooth with the logo pack in place.
 */
object Memo {

    private val labels = java.util.Collections.synchronizedMap(HashMap<String, String>(2048))
    private val logos = java.util.Collections.synchronizedMap(HashMap<String, String?>(2048))

    fun label(raw: String): String {
        if (raw.isEmpty()) return raw
        labels[raw]?.let { return it }
        val v = if (DisplayOptions.cleanNames.value) NameClean.display(raw) else raw
        labels[raw] = v
        return v
    }

    fun logo(channel: Channel): String? {
        val key = channel.key + "|" + channel.name + "|" + (channel.country ?: "")
        if (logos.containsKey(key)) return logos[key]
        val v = LogoResolver.forChannel(channel)
        logos[key] = v
        return v
    }

    /** fills both caches off the main thread when a playlist arrives */
    fun warm(channels: List<Channel>) {
        for (c in channels) {
            label(c.name)
            logo(c)
        }
    }

    fun clear() {
        labels.clear()
        logos.clear()
    }
}
