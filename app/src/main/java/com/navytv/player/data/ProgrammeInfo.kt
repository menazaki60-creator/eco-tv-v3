package com.navytv.player.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Programme artwork and synopsis from Wikipedia: the Arabic article first, then English.
 * Public API, no key, exact-title lookup only so a title never pulls a random article.
 * A result that is not about a film, series or programme is rejected, and misses are cached.
 */
object ProgrammeInfo {

    data class Info(val title: String, val extract: String, val image: String?, val lang: String)

    private val cache = HashMap<String, Info?>()

    private val NOISE = Regex(
        "\\([^)]*\\)|\\[[^]]*\\]|\\b(HD|FHD|UHD|4K|SD|HEVC|H\\.?26[45]|1080[pi]?|720[pi]?|576[pi]?)\\b|" +
            "مترجم|مدبلج|حلقة|الحلقة|مباشر|live|repeat|new episode",
        RegexOption.IGNORE_CASE
    )

    /** Titles that must appear in the article text before we accept it as the programme. */
    private val WORK = Regex(
        "فيلم|مسلسل|برنامج|وثائقي|film|television series|tv series|miniseries|documentary|programme",
        RegexOption.IGNORE_CASE
    )

    fun clean(title: String): String {
        var t = title.replace(Regex("\\s*[-–|]\\s*(LIVE|مباشر)\\s*$", RegexOption.IGNORE_CASE), " ")
        t = t.replace(NOISE, " ")
        return t.replace(Regex("\\s+"), " ").trim().ifBlank { title.trim() }
    }

    suspend fun lookup(rawTitle: String): Info? = withContext(Dispatchers.IO) {
        val title = clean(rawTitle)
        if (title.length < 2) return@withContext null
        cache[title]?.let { return@withContext it }
        if (cache.containsKey(title)) return@withContext null
        gate.withLock {
            cache[title] ?: run {
                val found = exact("ar", title)
                    ?: exact("en", title)
                    ?: exact("en", "$title (film)")
                    ?: exact("en", "$title (TV series)")
                cache[title] = found
                found
            }
        }
    }

    /** A channel article says قناة / شبكة / channel; anything else is a different subject. */
    private val CHANNEL = Regex(
        "قناة|قناه|شبكة|تلفزيون|تلفاز|بث|channel|network|television|tv station|broadcaster|satellite",
        RegexOption.IGNORE_CASE
    )

    private val channelCache = java.util.Collections.synchronizedMap(HashMap<String, Info?>())

    /** one lookup on the wire at a time: a fast D-pad can ask for twenty titles in a second */
    private val gate = kotlinx.coroutines.sync.Mutex()

    /**
     * The channel's own two lines, Arabic article first, English after it. Same rules as the
     * programme lookup: exact titles only, a result that is not about a channel is rejected, and
     * a miss is cached so a channel with no article is asked for once.
     */
    suspend fun lookupChannel(rawName: String): Info? = withContext(Dispatchers.IO) {
        val title = clean(rawName)
        if (title.length < 2) return@withContext null
        channelCache[title]?.let { return@withContext it }
        if (channelCache.containsKey(title)) return@withContext null
        gate.withLock {
            channelCache[title] ?: run {
                val found = exact("ar", title, CHANNEL, 260)
                    ?: exact("ar", "قناة $title", CHANNEL, 260)
                    ?: exact("en", title, CHANNEL, 260)
                    ?: exact("en", "$title (TV channel)", CHANNEL, 260)
                    ?: exact("en", "$title (TV network)", CHANNEL, 260)
                channelCache[title] = found
                found
            }
        }
    }

    private fun exact(lang: String, title: String, accept: Regex = WORK, maxChars: Int = 600): Info? {
        return try {
            val url = "https://$lang.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&redirects=1" +
                "&titles=" + java.net.URLEncoder.encode(title, "UTF-8") +
                "&prop=extracts|pageimages&exintro=1&explaintext=1&piprop=thumbnail&pithumbsize=500"
            val body = Http.fetchText(url)
            if (!body.contains("\"extract\"")) return null
            val extract = Regex("\"extract\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(body)
                ?.groupValues?.get(1)?.let { unescape(it) }?.trim()
            if (extract.isNullOrBlank() || !accept.containsMatchIn(extract)) return null
            val image = Regex("\"source\"\\s*:\\s*\"(https:[^\"]+)\"").find(body)?.groupValues?.get(1)
            val pageTitle = Regex("\"title\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(body)
                ?.groupValues?.get(1)?.let { unescape(it) } ?: title
            Info(pageTitle, extract.take(maxChars), image, lang)
        } catch (t: Throwable) {
            null
        }
    }

    private fun unescape(s: String): String = s
        .replace("\\n", " ")
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
        .replace(Regex("\\u([0-9a-fA-F]{4})")) { m -> m.groupValues[1].toInt(16).toChar().toString() }
}
