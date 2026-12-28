package com.navytv.player.data

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import java.util.zip.GZIPInputStream

/**
 * The channel's logo, the way the Thamer Picons idea works: the playlist's own tvg-logo first,
 * and when it has none, a logo from the public iptv-org logo library looked up by the channel's
 * cleaned name, with the playlist's country as a hint.
 *
 * The library ships inside the app as a gzipped index (name -> logo url) built from
 * iptv-org.github.io/api, so a lookup is a hash read and never a request: the tree and the list
 * never wait on it. The images themselves are cached by the image loader on the device, so a logo
 * he has seen once appears at once on the next launch.
 */
object LogoResolver {

    /** "name|CC" -> the logo that ships inside the app, as an asset uri */
    private val bundled = HashMap<String, String>(1 shl 12)

    /** "name|CC" and "name|" -> a logo url, for a channel the bundle does not cover */
    private val byKey = HashMap<String, String>(1 shl 17)

    private val started = java.util.concurrent.atomic.AtomicBoolean(false)

    /** bumped once the index is in memory, so the rows redraw with the logos */
    val version = mutableStateOf(0)

    /**
     * Only the bundled index is read at startup: 7k short lines, about a megabyte, on a background
     * thread. The big network index is not touched here - reading it at launch was what pushed the
     * process over the edge on a small box, so it is loaded later, once, and only when there is
     * room for it.
     */
    fun warm(context: Context) {
        if (!started.compareAndSet(false, true)) return
        Thread({
            runCatching {
                context.assets.open("logos.idx").bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        val a = line.indexOf('\t')
                        if (a <= 0) return@forEach
                        val b = line.indexOf('\t', a + 1)
                        if (b <= 0) return@forEach
                        val file = line.substring(b + 1).trim()
                        if (file.isEmpty()) return@forEach
                        bundled[line.substring(0, a) + "|" + line.substring(a + 1, b)] =
                            "file:///android_asset/logos/$file"
                    }
                }
            }
            version.value = version.value + 1
        }, "logo-index").apply { isDaemon = true }.start()
    }

    private val remoteStarted = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * The network index, for a channel the pack does not cover. Called after the first frame and
     * only when the device has heap to spare; if it cannot be read, the app keeps working with the
     * bundled pack and the letter placeholder.
     */
    fun warmRemote(context: Context, countries: Set<String> = emptySet()) {
        if (!remoteStarted.compareAndSet(false, true)) return
        Thread({
            runCatching {
                context.assets.open("logos.tsv.gz").use { raw ->
                    GZIPInputStream(raw, 32 * 1024).bufferedReader().useLines { lines ->
                        lines.forEach { line ->
                            val a = line.indexOf('\t')
                            if (a <= 0) return@forEach
                            val b = line.indexOf('\t', a + 1)
                            if (b <= 0) return@forEach
                            val cc = line.substring(a + 1, b)
                            // only the countries his own list uses: a few thousand entries instead
                            // of the whole library, so the index fits on a small TV box
                            if (cc.isNotEmpty() && countries.isNotEmpty() && cc !in countries) return@forEach
                            byKey[line.substring(0, a) + "|" + cc] = line.substring(b + 1)
                        }
                    }
                }
            }
            version.value = version.value + 1
        }, "logo-index-remote").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
    }

    /** the same cleaning the names get on screen, so the logo key and the title agree */
    fun normalize(raw: String): String = NameClean.key(raw)

    private fun lookup(key: String, cc: String): String? =
        bundled[key + "|" + cc]
            ?: bundled[key + "|"]
            ?: byKey[key + "|" + cc]
            ?: byKey[key + "|"]

    /** words that mark a sister channel rather than a different one */
    private val FAMILY = Regex("\\b(mubasher|plus|extra|news|live|arabic|english|hd|sd|2|3|4|1)\\b")

    fun logo(name: String, iso: String?): String? {
        if (bundled.isEmpty() && byKey.isEmpty()) return null
        val key = normalize(name)
        if (key.length < 2) return null
        val cc = iso ?: ""
        lookup(key, cc)?.let { return it }
        // "Al Jazeera 2" and "Al Jazeera Mubasher 1" fall back to the family logo of "Al Jazeera"
        var base = key
        var guard = 0
        while (guard < 4) {
            val next = base.replace(Regex("\\s+\\d+$"), " ").replace(FAMILY, " ")
                .replace(Regex("\\s+"), " ").trim()
            if (next == base || next.length < 3) break
            base = next
            lookup(base, cc)?.let { return it }
            guard++
        }
        return null
    }

    /** how many logos ship inside the app, for the Settings line */
    fun bundledCount(): Int = bundled.size

    /** the playlist's own logo wins; the library is only the fallback */
    fun forChannel(channel: Channel): String? {
        channel.logo?.takeIf { it.isNotBlank() }?.let { return it }
        return logo(channel.name, ChannelMeta.iso(channel))
    }

    /** what a channel with no logo at all shows: its first letter, never a broken image */
    fun initial(channel: Channel): String = channel.name.trim().take(1).uppercase().ifBlank { "•" }
}
