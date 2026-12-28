package com.navytv.player.data

import java.security.MessageDigest

/** Parses M3U / M3U8 playlists into channels with groups, logos and numbering. */
object M3uParser {

    private val ATTR_QUOTED = Regex("([A-Za-z0-9_.\\-]+)\\s*=\\s*\"([^\"]*)\"")
    private val ATTR_BARE = Regex("([A-Za-z0-9_.\\-]+)\\s*=\\s*([^\\s\",]+)")

    fun parse(text: String): Playlist {
        val channels = ArrayList<Channel>()
        val groups = LinkedHashSet<String>()
        var attrs: Map<String, String> = emptyMap()
        var title: String? = null
        var group: String? = null
        var number = 0

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim().trimStart('\uFEFF')
            if (line.isEmpty()) continue
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val body = line.substringAfter(':', "")
                    attrs = readAttributes(body)
                    title = readTitle(body)
                    group = attrs["group-title"]?.takeIf { it.isNotBlank() }
                }
                line.startsWith("#EXTGRP", ignoreCase = true) -> {
                    val g = line.substringAfter(':').trim()
                    if (g.isNotEmpty()) group = g
                }
                line.startsWith("#") -> Unit
                else -> {
                    if (!line.contains("://") && !line.startsWith("/")) continue
                    val name = (title ?: attrs["tvg-name"] ?: nameFromUrl(line)).ifBlank { nameFromUrl(line) }
                    val grp = group ?: "Ungrouped"
                    number += 1
                    groups.add(grp)
                    channels.add(
                        Channel(
                            key = keyOf(line),
                            name = name.trim(),
                            url = line,
                            logo = attrs["tvg-logo"]?.trim()?.takeIf { it.isNotEmpty() },
                            group = grp,
                            number = number,
                            tvgId = attrs["tvg-id"]?.trim()?.takeIf { it.isNotEmpty() },
                            tvgName = attrs["tvg-name"]?.trim()?.takeIf { it.isNotEmpty() },
                            country = attrs["tvg-country"]?.trim()?.takeIf { it.isNotEmpty() },
                            language = attrs["tvg-language"]?.trim()?.takeIf { it.isNotEmpty() }
                        )
                    )
                    attrs = emptyMap()
                    title = null
                    group = null
                }
            }
        }
        return Playlist(channels, groups.toList())
    }

    fun keyOf(url: String): String = try {
        val md = MessageDigest.getInstance("MD5")
        md.digest(url.toByteArray(Charsets.UTF_8)).take(8).joinToString("") { "%02x".format(it.toInt() and 0xff) }
    } catch (t: Throwable) {
        Integer.toHexString(url.hashCode())
    }

    private fun readAttributes(body: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (m in ATTR_QUOTED.findAll(body)) out[m.groupValues[1].lowercase()] = m.groupValues[2]
        for (m in ATTR_BARE.findAll(body)) {
            val k = m.groupValues[1].lowercase()
            if (!out.containsKey(k)) out[k] = m.groupValues[2]
        }
        return out
    }

    /** The display title is everything after the last comma that is outside quotes. */
    private fun readTitle(body: String): String? {
        var inQuotes = false
        var last = -1
        for (i in body.indices) {
            val c = body[i]
            when {
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> last = i
            }
        }
        if (last < 0) return null
        return body.substring(last + 1).trim().takeIf { it.isNotEmpty() }
    }

    private fun nameFromUrl(url: String): String {
        val clean = url.substringBefore('?').trimEnd('/')
        val last = clean.substringAfterLast('/')
        return last.substringBeforeLast('.').ifBlank { "Channel" }
    }
}
