package com.navytv.player.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * One saved source: a panel (Xtream Codes) or an M3U link. It lives in the device preferences
 * only - nothing here is ever written into the app, the repository or a build.
 */
data class SavedPlaylist(
    val id: String,
    val name: String,
    val kind: String,
    val host: String = "",
    val user: String = "",
    val pass: String = "",
    val url: String = "",
    /** several playlists can be on at once; their channels are merged into one tree */
    val enabled: Boolean = true
) {
    /** what the row shows under the name: the host and the user, never the password */
    val detail: String
        get() = if (kind == "xtream") {
            listOf(Xtream.normalize(host), user).filter { it.isNotBlank() }.joinToString("  ·  ")
        } else {
            url
        }

    companion object {
        fun encode(list: List<SavedPlaylist>): String {
            val arr = JSONArray()
            for (p in list) {
                arr.put(
                    JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("kind", p.kind)
                        put("host", p.host)
                        put("user", p.user)
                        put("pass", p.pass)
                        put("url", p.url)
                        put("enabled", p.enabled)
                    }
                )
            }
            return arr.toString()
        }

        fun decode(raw: String?): List<SavedPlaylist> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.optString("id")
                    if (id.isBlank()) return@mapNotNull null
                    SavedPlaylist(
                        id = id,
                        name = o.optString("name").ifBlank { "قائمة" },
                        kind = o.optString("kind", "xtream").ifBlank { "xtream" },
                        host = o.optString("host"),
                        user = o.optString("user"),
                        pass = o.optString("pass"),
                        url = o.optString("url"),
                        enabled = o.optBoolean("enabled", true)
                    )
                }
            }.getOrDefault(emptyList())
        }
    }
}
