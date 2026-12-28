package com.navytv.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.GZIPInputStream

class Repository(private val context: Context, private val prefs: Prefs) {

    private val playlistCache = File(context.filesDir, "playlist.m3u")
    private val guideCache = File(context.filesDir, "guide.xml")
    private val xtreamCache = File(context.filesDir, "xtream_live.tsv")
    private val vodCache = File(context.filesDir, "xtream_vod.tsv")
    private val guideStamp = File(context.filesDir, "guide.stamp")
    /** the parsed list and the parsed guide, so a launch reads lines instead of parsing files */
    private val channelFast = File(context.filesDir, "channels.fast")
    private val guideFast = File(context.filesDir, "guide.fast")

    fun cachedPlaylist(): Playlist? {
        if (channelFast.exists()) {
            runCatching { FastCache.decodeChannels(channelFast.readText()) }
                .getOrNull()?.takeIf { it.channels.isNotEmpty() }?.let { return it }
        }
        return if (playlistCache.exists()) {
            runCatching { M3uParser.parse(playlistCache.readText()) }.getOrNull()?.takeIf { it.channels.isNotEmpty() }
        } else null
    }

    suspend fun loadPlaylist(url: String): Playlist = withContext(Dispatchers.IO) {
        if (url.isBlank()) throw IOException("no playlist URL")
        val text = Http.fetchText(url)
        if (!text.contains("#EXTM3U", true) && !text.contains("#EXTINF", true)) {
            throw IOException("that link did not return an M3U playlist")
        }
        val parsed = M3uParser.parse(text)
        if (parsed.channels.isEmpty()) throw IOException("the playlist has no channels")
        runCatching { playlistCache.writeText(text) }
        runCatching { writeAtomic(channelFast, FastCache.encodeChannels(parsed)) }
        withContext(Dispatchers.Main) { prefs.playlistUrl = url }
        parsed
    }

    fun cachedXtream(): Playlist? = if (xtreamCache.exists()) {
        runCatching {
            XtreamParser.decode(xtreamCache.readText(), Xtream(prefs.xtHost, prefs.xtUser, prefs.xtPass))
        }.getOrNull()
    } else null

    /**
     * Live channels from the panel. Only the live list is fetched, never the 166 MB m3u_plus,
     * so a TV box opens in a couple of seconds.
     */
    suspend fun loadXtream(host: String, user: String, pass: String): Playlist = withContext(Dispatchers.IO) {
        if (host.isBlank() || user.isBlank()) throw IOException("the panel needs a host, a username and a password")
        val xt = Xtream(host, user, pass)
        val login = Http.fetchText(xt.api())
        if (!XtreamParser.accepted(login)) throw IOException("the panel rejected that username or password")
        val catsJson = runCatching { Http.fetchText(xt.api("get_live_categories")) }.getOrNull()
        val cats = runCatching { XtreamParser.categories(catsJson.orEmpty()) }.getOrDefault(emptyMap())
        val playlist = Http.open(xt.api("get_live_streams")).use { stream ->
            XtreamParser.liveChannelsFrom(stream, cats, xt)
        }
        runCatching { writeAtomic(xtreamCache, XtreamParser.encode(playlist, xt)) }
        withContext(Dispatchers.Main) {
            prefs.xtHost = Xtream.normalize(host)
            prefs.xtUser = user
            prefs.xtPass = pass
            prefs.sourceMode = "xtream"
        }
        playlist
    }

    /** write to a temp file and rename, so a kill mid-write never leaves a half cache */
    private fun writeAtomic(target: File, text: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, true)
            tmp.delete()
        }
    }

    /** how old the live cache is, in ms; Long.MAX_VALUE when there is none */
    fun xtreamCacheAgeMs(): Long =
        if (xtreamCache.exists()) System.currentTimeMillis() - xtreamCache.lastModified() else Long.MAX_VALUE

    fun cachedVod(): Playlist? = if (vodCache.exists()) {
        runCatching {
            XtreamParser.decode(vodCache.readText(), Xtream(prefs.xtHost, prefs.xtUser, prefs.xtPass))
        }.getOrNull()
    } else null

    /** Movies on demand: only fetched when the Movies tab is opened, then kept on the device. */
    suspend fun loadVod(host: String, user: String, pass: String): Playlist = withContext(Dispatchers.IO) {
        val xt = Xtream(host, user, pass)
        val catsJson = runCatching { Http.fetchText(xt.api("get_vod_categories")) }.getOrNull()
        val cats = runCatching { XtreamParser.categories(catsJson.orEmpty()) }.getOrDefault(emptyMap())
        val playlist = Http.open(xt.api("get_vod_streams")).use { stream ->
            XtreamParser.vodChannelsFrom(stream, cats, xt)
        }
        runCatching { writeAtomic(vodCache, XtreamParser.encode(playlist, xt)) }
        playlist
    }

    private val seriesCache = File(context.filesDir, "xtream_series.tsv")

    fun cachedSeries(): Playlist? = if (seriesCache.exists()) {
        runCatching { XtreamParser.decodeSeries(seriesCache.readText()) }.getOrNull()
    } else null

    /** Series on demand, the same way as the movies: only when the tab opens, then kept on the device. */
    suspend fun loadSeries(host: String, user: String, pass: String): Playlist = withContext(Dispatchers.IO) {
        val xt = Xtream(host, user, pass)
        val catsJson = runCatching { Http.fetchText(xt.api("get_series_categories")) }.getOrNull()
        val cats = runCatching { XtreamParser.categories(catsJson.orEmpty()) }.getOrDefault(emptyMap())
        val playlist = Http.open(xt.api("get_series")).use { stream ->
            XtreamParser.seriesChannelsFrom(stream, cats, xt)
        }
        runCatching { writeAtomic(seriesCache, XtreamParser.encodeSeries(playlist)) }
        playlist
    }

    /** one series opened: a single small call, kept in memory only */
    suspend fun loadSeriesInfo(host: String, user: String, pass: String, seriesId: Int): SeriesDetail =
        withContext(Dispatchers.IO) {
            val xt = Xtream(host, user, pass)
            XtreamParser.seriesInfo(Http.fetchText(xt.api("get_series_info&series_id=$seriesId")))
        }

    /** one movie's details: a single small call, kept in memory only */
    suspend fun loadVodInfo(host: String, user: String, pass: String, vodId: Int): VodDetail =
        withContext(Dispatchers.IO) {
            val xt = Xtream(host, user, pass)
            XtreamParser.vodInfo(Http.fetchText(xt.api("get_vod_info&vod_id=$vodId")))
        }

    suspend fun loadGuide(url: String, force: Boolean = false): Guide = withContext(Dispatchers.IO) {
        val stale = !guideCache.exists() || !guideStamp.exists() ||
            System.currentTimeMillis() - guideStamp.lastModified() > 12L * 3600_000L
        if (force || stale) {
            val tmp = File(context.filesDir, "guide.download")
            Http.download(url, tmp)
            if (!tmp.renameTo(guideCache)) {
                tmp.copyTo(guideCache, true)
                tmp.delete()
            }
            guideStamp.writeText(System.currentTimeMillis().toString())
            guideFast.delete()
        }
        val parsed = parseGuideFile(guideCache)
        runCatching { writeAtomic(guideFast, FastCache.encodeGuide(parsed)) }
        parsed
    }


    /* ------------------------------------------------------------ several playlists at once */

    private fun cacheFor(entry: SavedPlaylist) = File(context.filesDir, "pl_${entry.id}.tsv")

    /** the merged list from the device: every enabled playlist's cache, read and de-duplicated */
    fun cachedMerged(enabled: List<SavedPlaylist>): Playlist? {
        val parts = ArrayList<Playlist>()
        for (entry in enabled) {
            val f = cacheFor(entry)
            val cached = if (f.exists()) {
                runCatching { FastCache.decodeChannels(f.readText()) }.getOrNull()
            } else null
            val p = cached ?: if (entry.url.startsWith("asset://")) {
                runCatching {
                    val assetPath = entry.url.removePrefix("asset://")
                    val text = context.assets.open(assetPath).bufferedReader().use { it.readText() }
                    val parsed = M3uParser.parse(text)
                    if (parsed.channels.isNotEmpty()) {
                        runCatching { writeAtomic(f, FastCache.encodeChannels(parsed)) }
                    }
                    parsed
                }.getOrNull()
            } else null
            if (p != null && p.channels.isNotEmpty()) {
                parts.add(Playlist(p.channels.map { it.copy(playlist = entry.name) }, p.groups))
            }
        }
        return merge(parts)
    }

    /** fetches every enabled playlist and merges them; a playlist that fails is skipped, not fatal */
    suspend fun loadMerged(enabled: List<SavedPlaylist>): Playlist = withContext(Dispatchers.IO) {
        val parts = ArrayList<Playlist>()
        var lastError: Throwable? = null
        for (entry in enabled) {
            val result = runCatching {
                val p = if (entry.kind == "xtream") {
                    loadXtream(entry.host, entry.user, entry.pass)
                } else if (entry.url.startsWith("asset://")) {
                    // the free playlist that ships inside the app
                    val text = context.assets.open(entry.url.removePrefix("asset://")).bufferedReader().use { it.readText() }
                    val parsed = M3uParser.parse(text)
                    if (parsed.channels.isEmpty()) throw java.io.IOException("the bundled playlist is empty")
                    parsed
                } else {
                    loadPlaylist(entry.url)
                }
                withContext(Dispatchers.IO) {
                    runCatching { writeAtomic(cacheFor(entry), FastCache.encodeChannels(p)) }
                }
                Playlist(p.channels.map { it.copy(playlist = entry.name) }, p.groups)
            }
            result.onSuccess { parts.add(it) }.onFailure { lastError = it }
        }
        if (parts.isEmpty()) throw java.io.IOException(lastError?.message ?: "no playlist could be read")
        merge(parts) ?: throw java.io.IOException("the playlists are empty")
    }

    /**
     * One tree from several playlists: every channel remembers which playlist it came from, and a
     * channel that two playlists both carry is shown once - same cleaned name in the same group.
     */
    private fun merge(parts: List<Playlist>): Playlist? {
        if (parts.isEmpty()) return null
        val seen = HashSet<String>()
        val out = ArrayList<Channel>()
        for (p in parts) {
            for (c in p.channels) {
                val key = NameClean.key(c.name) + "|" + c.group
                if (!seen.add(key)) continue
                out.add(c)
            }
        }
        if (out.isEmpty()) return null
        return Playlist(out, out.map { it.group }.distinct())
    }

    /** size and last-modified of the cached guide, for the Settings diagnostic line */
    fun guideFileInfo(): Pair<Long, Long> =
        if (guideCache.exists()) guideCache.length() to guideCache.lastModified() else 0L to 0L

    fun cachedGuide(): Guide? {
        if (!guideCache.exists() || !guideStamp.exists()) return null
        val stamp = guideStamp.lastModified()
        if (guideFast.exists() && guideFast.lastModified() >= stamp) {
            runCatching { FastCache.decodeGuide(guideFast.readText()) }.getOrNull()?.let { return it }
        }
        val parsed = runCatching { parseGuideFile(guideCache) }.getOrNull() ?: return null
        runCatching { writeAtomic(guideFast, FastCache.encodeGuide(parsed)) }
        return parsed
    }

    private fun parseGuideFile(file: File): Guide {
        file.inputStream().use { raw ->
            val stream = if (Http.isGzip(file)) GZIPInputStream(raw, 64 * 1024) else raw
            return XmltvParser.parse(stream, System.currentTimeMillis())
        }
    }
}
