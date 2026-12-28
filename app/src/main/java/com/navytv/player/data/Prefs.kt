package com.navytv.player.data

import android.content.Context

class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("navytv", Context.MODE_PRIVATE)

    var playlistUrl: String
        get() = sp.getString("playlist_url", "").orEmpty()
        set(value) = sp.edit().putString("playlist_url", value).apply()

    /** where the channel list comes from: "xtream" (panel) or "m3u" (a playlist URL) */
    var sourceMode: String
        get() = sp.getString("source_mode", "xtream") ?: "xtream"
        set(value) = sp.edit().putString("source_mode", value).apply()

    /** panel host, e.g. http://example.tv:8080 - device only, never shipped */
    var xtHost: String
        get() = sp.getString("xt_host", "").orEmpty()
        set(value) = sp.edit().putString("xt_host", value).apply()

    var xtUser: String
        get() = sp.getString("xt_user", "").orEmpty()
        set(value) = sp.edit().putString("xt_user", value).apply()

    var xtPass: String
        get() = sp.getString("xt_pass", "").orEmpty()
        set(value) = sp.edit().putString("xt_pass", value).apply()

    var guideUrl: String
        // a build that shipped before the merged guide existed stored an empty string;
        // empty means "use the default", the same as never having set it
        get() {
            val stored = sp.getString("guide_url", DEFAULT_GUIDE_URL)?.takeIf { it.isNotBlank() } ?: DEFAULT_GUIDE_URL
            // an install that still holds the old default moves to the merged guide on its own
            return if (stored == FALLBACK_GUIDE_URL) DEFAULT_GUIDE_URL else stored
        }
        set(value) = sp.edit().putString("guide_url", value).apply()

    /** true only when a guide URL has actually been set */
    val hasGuide: Boolean get() = guideUrl.isNotBlank()

    var lastChannelKey: String?
        get() = sp.getString("last_channel", null)
        set(value) = sp.edit().putString("last_channel", value).apply()

    /** tidy the playlist's machine names on screen, and resolve channel logos */
    var cleanNames: Boolean
        get() = sp.getBoolean("clean_names", true)
        set(value) = sp.edit().putBoolean("clean_names", value).apply()

    var autoLogos: Boolean
        get() = sp.getBoolean("auto_logos", true)
        set(value) = sp.edit().putBoolean("auto_logos", value).apply()

    /** when the quiet update check last ran, so it runs at most once a day */
    var updateCheckAt: Long
        get() = sp.getLong("update_check_at", 0L)
        set(value) = sp.edit().putLong("update_check_at", value).apply()

    var epgEnabled: Boolean
        get() = sp.getBoolean("epg_enabled", true)
        set(value) = sp.edit().putBoolean("epg_enabled", value).apply()

    var city: String
        get() = sp.getString("city", "Beirut").orEmpty()
        set(value) = sp.edit().putString("city", value).apply()

    var lat: Double?
        get() = if (sp.contains("lat")) sp.getFloat("lat", 0f).toDouble() else null
        set(value) = sp.edit().putFloat("lat", value?.toFloat() ?: 0f).apply()

    var lon: Double?
        get() = if (sp.contains("lon")) sp.getFloat("lon", 0f).toDouble() else null
        set(value) = sp.edit().putFloat("lon", value?.toFloat() ?: 0f).apply()

    var weatherTemp: Int?
        get() = if (sp.contains("weather_temp")) sp.getInt("weather_temp", 0) else null
        set(value) = sp.edit().putInt("weather_temp", value ?: 0).apply()

    var weatherCode: Int
        get() = sp.getInt("weather_code", -1)
        set(value) = sp.edit().putInt("weather_code", value).apply()

    var weatherTs: Long
        get() = sp.getLong("weather_ts", 0L)
        set(value) = sp.edit().putLong("weather_ts", value).apply()

    /** One of the colour themes of the app (see Themes). */
    var theme: String
        get() = sp.getString("theme", "eco") ?: "eco"
        set(value) = sp.edit().putString("theme", value).apply()

    /** "playlist|group" entries he hid; the channels stay in the playlist and come back on restore */
    var hiddenGroups: Set<String>
        get() = sp.getStringSet("hidden_groups", emptySet()) ?: emptySet()
        set(value) = sp.edit().putStringSet("hidden_groups", value).apply()

    /** single channels he hid, as "playlist|name" */
    /** channels that failed to play on this device, so a zap can skip them */
    var deadChannels: Set<String>
        get() = sp.getStringSet("dead_channels", emptySet()) ?: emptySet()
        set(value) = sp.edit().putStringSet("dead_channels", value).apply()

    /** hide the channels that failed to play, when the viewer asks for it */
    var hideDead: Boolean
        get() = sp.getBoolean("hide_dead", false)
        set(value) = sp.edit().putBoolean("hide_dead", value).apply()

    var hiddenChannels: Set<String>
        get() = sp.getStringSet("hidden_channels", emptySet()) ?: emptySet()
        set(value) = sp.edit().putStringSet("hidden_channels", value).apply()

    var favourites: Set<String>
        get() = sp.getStringSet("favourites", emptySet()) ?: emptySet()
        set(value) = sp.edit().putStringSet("favourites", value).apply()

    /** channel key -> XMLTV channel id, set by hand. Never overwritten by a guide refresh. */
    var manualMap: Map<String, String>
        get() = (sp.getStringSet("manual_map", emptySet()) ?: emptySet())
            .mapNotNull { entry ->
                val i = entry.indexOf('=')
                if (i > 0) entry.substring(0, i) to entry.substring(i + 1) else null
            }
            .toMap()
        set(value) = sp.edit()
            .putStringSet("manual_map", value.map { "${it.key}=${it.value}" }.toSet())
            .apply()

    /** every playlist he saved; the active one is copied into the fields above */
    var playlists: List<SavedPlaylist>
        get() = SavedPlaylist.decode(sp.getString("playlists", null))
        set(value) = sp.edit().putString("playlists", SavedPlaylist.encode(value)).apply()

    var activePlaylistId: String?
        get() = sp.getString("active_playlist", null)
        set(value) = sp.edit().putString("active_playlist", value).apply()

    companion object {
        /**
         * Empty on purpose: the guide is our own merged XMLTV file, set once it exists.
         * The provider's own xmltv endpoint is never used - it may count against the
         * single connection the line allows.
         */
        /** the guide the app uses: only the channels his list matches, extracted and merged by us */
        const val DEFAULT_GUIDE_URL =
            "https://drive.usercontent.google.com/download?id=1ulzCfCUwG9eQPOEXL-7dch0VjDc54MES&export=download"

        /** the older, larger guide: kept as the fallback when the merged one cannot be fetched */
        const val FALLBACK_GUIDE_URL =
            "https://drive.usercontent.google.com/download?id=1EovIZQfKoJOcgoNSxE9ErsVV-U5mYwXU&export=download"
    }
}
