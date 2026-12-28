package com.navytv.player.data

import android.util.JsonReader
import android.util.JsonToken
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.URLEncoder

/**
 * An Xtream Codes panel: a host plus a username and password. The app talks to the panel's
 * player_api.php for the live list and builds the stream links itself, so the 166 MB m3u_plus
 * file never has to be downloaded on the TV.
 *
 * The credentials live in the app's private preferences on the device only. They are never
 * written into the APK, the repo or any log.
 */
class Xtream(host: String, val user: String, val pass: String) {

    val base: String = normalize(host)

    private val auth: String
        get() = "username=" + enc(user) + "&password=" + enc(pass)

    /** player_api.php, with an optional action such as get_live_streams */
    fun api(action: String? = null): String =
        "$base/player_api.php?$auth" + (action?.let { "&action=$it" } ?: "")

    /** live stream link for one channel id */
    fun liveUrl(streamId: Int): String =
        "$base/live/${enc(user)}/${enc(pass)}/$streamId.m3u8"

    /** movie link for one vod id */
    fun vodUrl(streamId: Int, ext: String): String =
        "$base/movie/${enc(user)}/${enc(pass)}/$streamId." + ext.ifBlank { "mp4" }

    /** episode link for one series episode id */
    fun seriesUrl(episodeId: Int, ext: String): String =
        "$base/series/${enc(user)}/${enc(pass)}/$episodeId." + ext.ifBlank { "mp4" }

    companion object {
        fun normalize(host: String): String {
            var h = host.trim().trimEnd('/')
            if (h.isEmpty()) return h
            if (!h.startsWith("http://") && !h.startsWith("https://")) h = "http://$h"
            // a pasted player_api.php / get.php / xmltv.php link keeps only its host part
            for (tail in listOf("/player_api.php", "/get.php", "/xmltv.php")) {
                val i = h.indexOf(tail)
                if (i > 0) {
                    h = h.substring(0, i)
                    break
                }
            }
            return h.trimEnd('/')
        }

        fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    }
}

object XtreamParser {

    /** get_live_categories -> category id to its display name */
    fun categories(json: String): Map<String, String> {
        if (json.isBlank()) return emptyMap()
        val out = HashMap<String, String>()
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("category_id")
            val name = o.optString("category_name").trim()
            if (id.isNotEmpty() && name.isNotEmpty()) out[id] = name
        }
        return out
    }

    /** get_live_streams -> live channels only, grouped by the panel's own category names */
    fun liveChannels(streamsJson: String, categoriesJson: String?, xt: Xtream): Playlist {
        if (streamsJson.isBlank()) throw IOException("the panel returned nothing")
        val cats = runCatching { categories(categoriesJson.orEmpty()) }.getOrDefault(emptyMap())
        val arr = JSONArray(streamsJson)
        val out = ArrayList<Channel>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optInt("stream_id", 0)
            if (id <= 0) continue
            val name = o.optString("name").trim()
            if (name.isEmpty()) continue
            val group = cats[o.optString("category_id")] ?: "Other"
            out.add(
                Channel(
                    key = "xt:$id",
                    name = name,
                    url = xt.liveUrl(id),
                    logo = o.optString("stream_icon").takeIf { it.isNotBlank() },
                    group = group,
                    number = o.optInt("num", 0),
                    tvgId = o.optString("epg_channel_id").takeIf { it.isNotBlank() },
                    tvgName = name
                )
            )
        }
        if (out.isEmpty()) throw IOException("the panel returned no live channels")
        val sorted = out.sortedWith(
            compareBy({ it.group.lowercase() }, { it.number }, { it.name.lowercase() })
        )
        return Playlist(sorted, sorted.map { it.group }.distinct())
    }

    /**
     * Streams the panel's list straight out of the response instead of building a JSONArray
     * first. A 20k channel list is about 10 MB of JSON, and parsing that into objects on a TV
     * box runs out of heap; this reads it record by record.
     */
    fun liveChannelsFrom(input: InputStream, cats: Map<String, String>, xt: Xtream): Playlist {
        val out = ArrayList<Channel>(2048)
        JsonReader(input.reader(Charsets.UTF_8)).use { r ->
            r.beginArray()
            while (r.hasNext()) {
                var id = 0
                var name = ""
                var logo: String? = null
                var cat = ""
                var num = 0
                var epg: String? = null
                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "num" -> num = r.nextString().toIntOrNull() ?: 0
                        "name" -> name = r.nextString().trim()
                        "stream_id" -> id = r.nextString().toIntOrNull() ?: 0
                        "stream_icon" -> logo = r.nextString().takeIf { it.isNotBlank() }
                        "category_id" -> cat = r.nextString()
                        "epg_channel_id" -> epg = r.nextString().takeIf { it.isNotBlank() }
                        else -> r.skipValue()
                    }
                }
                r.endObject()
                if (id > 0 && name.isNotEmpty()) {
                    out.add(Channel("xt:$id", name, xt.liveUrl(id), logo, cats[cat] ?: "Other", num, epg, name))
                }
            }
            r.endArray()
        }
        if (out.isEmpty()) throw IOException("the panel returned no live channels")
        val sorted = out.sortedWith(compareBy({ it.group.lowercase() }, { it.number }, { it.name.lowercase() }))
        return Playlist(sorted, sorted.map { it.group }.distinct())
    }

    /** the same, for the movie list */
    fun vodChannelsFrom(input: InputStream, cats: Map<String, String>, xt: Xtream): Playlist {
        val out = ArrayList<Channel>(4096)
        JsonReader(input.reader(Charsets.UTF_8)).use { r ->
            r.beginArray()
            while (r.hasNext()) {
                var id = 0
                var name = ""
                var logo: String? = null
                var cat = ""
                var ext = "mp4"
                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "name" -> name = r.nextString().trim()
                        "stream_id" -> id = r.nextString().toIntOrNull() ?: 0
                        "stream_icon" -> logo = r.nextString().takeIf { it.isNotBlank() }
                        "category_id" -> cat = r.nextString()
                        "container_extension" -> ext = r.nextString().ifBlank { "mp4" }
                        else -> r.skipValue()
                    }
                }
                r.endObject()
                if (id > 0 && name.isNotEmpty()) {
                    out.add(Channel("vod:$id", name, xt.vodUrl(id, ext), logo, cats[cat] ?: "Movies", 0, null, name))
                }
            }
            r.endArray()
        }
        if (out.isEmpty()) throw IOException("the panel returned no movies")
        val sorted = out.sortedWith(compareBy({ it.group.lowercase() }, { it.name.lowercase() }))
        return Playlist(sorted, sorted.map { it.group }.distinct())
    }

    /** get_vod_streams -> movies, grouped by the panel's own movie categories */
    fun vodChannels(json: String, categoriesJson: String?, xt: Xtream): Playlist {
        if (json.isBlank()) throw IOException("the panel returned nothing")
        val cats = runCatching { categories(categoriesJson.orEmpty()) }.getOrDefault(emptyMap())
        val arr = JSONArray(json)
        val out = ArrayList<Channel>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optInt("stream_id", 0)
            if (id <= 0) continue
            val name = o.optString("name").trim()
            if (name.isEmpty()) continue
            val ext = o.optString("container_extension").ifBlank { "mp4" }
            out.add(
                Channel(
                    key = "vod:$id",
                    name = name,
                    url = xt.vodUrl(id, ext),
                    logo = o.optString("stream_icon").takeIf { it.isNotBlank() },
                    group = cats[o.optString("category_id")] ?: "Movies",
                    number = 0,
                    tvgId = null,
                    tvgName = name
                )
            )
        }
        if (out.isEmpty()) throw IOException("the panel returned no movies")
        val sorted = out.sortedWith(compareBy({ it.group.lowercase() }, { it.name.lowercase() }))
        return Playlist(sorted, sorted.map { it.group }.distinct())
    }

    /** a cached live list, one channel per line: group, number, name, logo, tvg id, stream id */
    fun encode(playlist: Playlist, xt: Xtream): String = buildString {
        for (c in playlist.channels) {
            append(c.group.replace('\t', ' ')).append('\t')
            append(c.number).append('\t')
            append(c.name.replace('\t', ' ')).append('\t')
            append(c.logo.orEmpty()).append('\t')
            append(c.tvgId.orEmpty()).append('\t')
            append(c.key.removePrefix("xt:")).append('\n')
        }
    }

    fun decode(text: String, xt: Xtream): Playlist? {
        val channels = ArrayList<Channel>()
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val f = line.split('\t')
            if (f.size < 6) continue
            val id = f[5].toIntOrNull() ?: continue
            channels.add(
                Channel(
                    key = "xt:$id",
                    name = f[2],
                    url = xt.liveUrl(id),
                    logo = f[3].takeIf { it.isNotBlank() },
                    group = f[0],
                    number = f[1].toIntOrNull() ?: 0,
                    tvgId = f[4].takeIf { it.isNotBlank() },
                    tvgName = f[2]
                )
            )
        }
        if (channels.isEmpty()) return null
        return Playlist(channels, channels.map { it.group }.distinct())
    }


    /** get_series -> the series list, grouped by the panel's own series categories */
    fun seriesChannelsFrom(input: InputStream, cats: Map<String, String>, xt: Xtream): Playlist {
        val out = ArrayList<Channel>(4096)
        JsonReader(input.reader(Charsets.UTF_8)).use { r ->
            r.beginArray()
            while (r.hasNext()) {
                var id = 0
                var name = ""
                var cover: String? = null
                var cat = ""
                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "name" -> name = r.nextString().trim()
                        "series_id" -> id = r.valueAsString().toIntOrNull() ?: 0
                        "cover" -> cover = r.valueAsString().takeIf { it.isNotBlank() }
                        "category_id" -> cat = r.valueAsString()
                        else -> r.skipValue()
                    }
                }
                r.endObject()
                if (id > 0 && name.isNotEmpty()) {
                    // a series has no playable link of its own: opening it asks for its episodes
                    out.add(Channel("ser:$id", name, "", cover, cats[cat] ?: "Series", 0, null, name))
                }
            }
            r.endArray()
        }
        if (out.isEmpty()) throw IOException("the panel returned no series")
        val sorted = out.sortedWith(compareBy({ it.group.lowercase() }, { it.name.lowercase() }))
        return Playlist(sorted, sorted.map { it.group }.distinct())
    }

    /** the next value whatever its JSON type, so a panel that numbers its ids still parses */
    private fun JsonReader.valueAsString(): String = when (peek()) {
        JsonToken.NUMBER -> nextLong().toString()
        JsonToken.STRING -> nextString()
        JsonToken.NULL -> { nextNull(); "" }
        JsonToken.BOOLEAN -> nextBoolean().toString()
        else -> { skipValue(); "" }
    }

    /** the series cache: one series per line, id, group, name, cover */
    fun encodeSeries(playlist: Playlist): String = buildString {
        for (c in playlist.channels) {
            append(c.key.removePrefix("ser:")).append('\t')
            append(c.group.replace('\t', ' ')).append('\t')
            append(c.name.replace('\t', ' ')).append('\t')
            append(c.logo.orEmpty()).append('\n')
        }
    }

    fun decodeSeries(text: String): Playlist? {
        val out = ArrayList<Channel>()
        for (line in text.lineSequence()) {
            if (line.isBlank()) continue
            val f = line.split('\t')
            if (f.size < 4) continue
            val id = f[0].toIntOrNull() ?: continue
            out.add(Channel("ser:$id", f[2], "", f[3].takeIf { it.isNotBlank() }, f[1], 0, null, f[2]))
        }
        if (out.isEmpty()) return null
        return Playlist(out, out.map { it.group }.distinct())
    }

    /** get_series_info -> seasons and the episodes inside each one */
    fun seriesInfo(json: String): SeriesDetail {
        if (json.isBlank()) throw IOException("the panel returned nothing")
        val o = JSONObject(json)
        val info = o.optJSONObject("info")
        val title = info?.optString("name").orEmpty().trim()
        val cover = info?.optString("cover")?.takeIf { it.isNotBlank() }
        val plot = info?.optString("plot")?.takeIf { it.isNotBlank() && it != "n/A" }
        val node = o.opt("episodes")
        val seasons = LinkedHashMap<Int, List<Episode>>()
        val arr = node as? JSONArray
        if (arr != null) {
            // a panel that sends one flat list: read it as season 1
            seasons[1] = episodesOf(arr, 1)
        } else if (node is JSONObject) {
            val keys = node.keys().asSequence().mapNotNull { it.toIntOrNull() }.sorted()
            for (season in keys) {
                val a = node.optJSONArray(season.toString()) ?: continue
                val list = episodesOf(a, season)
                if (list.isNotEmpty()) seasons[season] = list
            }
        }
        if (seasons.isEmpty()) throw IOException("the panel listed no episodes for this series")
        return SeriesDetail(
            title, seasons.keys.toList(), seasons, cover, plot,
            cast = clean(info?.optString("cast")),
            director = clean(info?.optString("director")),
            genre = clean(info?.optString("genre")),
            year = clean(info?.optString("releaseDate")) ?: clean(info?.optString("releasedate")),
            rating = clean(info?.optString("rating")),
            duration = clean(info?.optString("duration"))
        )
    }

    private fun episodesOf(arr: JSONArray, season: Int): List<Episode> {
        val list = ArrayList<Episode>(arr.length())
        for (i in 0 until arr.length()) {
            val e = arr.optJSONObject(i) ?: continue
            val id = e.optString("id").toIntOrNull() ?: e.optInt("id", 0)
            if (id <= 0) continue
            val num = e.optString("episode_num").toIntOrNull() ?: (i + 1)
            val raw = e.optString("title").trim()
            val t = raw.ifBlank { "الحلقة $num" }
            val ext = e.optString("container_extension").ifBlank { "mp4" }
            list.add(Episode(id, season, num, t, ext))
        }
        return list
    }

    /** one movie's own details, from the panel: plot, cast, director, genre, year, rating, runtime, poster */
    fun vodInfo(json: String): VodDetail {
        if (json.isBlank()) throw IOException("the panel returned nothing")
        val o = JSONObject(json)
        val info = o.optJSONObject("info")
        val data = o.optJSONObject("movie_data")
        val title = clean(info?.optString("name")) ?: clean(data?.optString("name")) ?: ""
        if (title.isEmpty() && info == null) throw IOException("the panel has no details for this movie")
        return VodDetail(
            title = title,
            plot = clean(info?.optString("plot")) ?: clean(info?.optString("description")),
            cast = clean(info?.optString("cast")) ?: clean(info?.optString("actors")),
            director = clean(info?.optString("director")),
            genre = clean(info?.optString("genre")),
            year = clean(info?.optString("releasedate")) ?: clean(info?.optString("releaseDate"))
                ?: clean(info?.optString("year")),
            rating = clean(info?.optString("rating")),
            duration = clean(info?.optString("duration")) ?: clean(data?.optString("duration")),
            poster = clean(info?.optString("movie_image")) ?: clean(info?.optString("cover_big"))
        )
    }

    /** the panel's filler values: "n/A", "0", "-" mean the field is empty */
    private fun clean(v: String?): String? {
        val t = v?.trim() ?: return null
        return t.takeIf { it.isNotEmpty() && it != "n/A" && it != "n/a" && it != "0" && it != "-" && it != "null" }
    }

    /** true when the panel accepted the login */
    fun accepted(loginJson: String): Boolean = runCatching {
        val o = JSONObject(loginJson)
        val info = o.optJSONObject("user_info") ?: return@runCatching true
        info.optInt("auth", 1) == 1
    }.getOrDefault(true)
}
