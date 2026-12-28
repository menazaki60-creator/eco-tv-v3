package com.navytv.player.data

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** Streaming XMLTV parser. Reads plain or gzip input (gzip handled by the caller). */
object XmltvParser {

    private val FORMATS = listOf(
        "yyyyMMddHHmmss Z", "yyyyMMddHHmm Z", "yyyyMMddHHmmss", "yyyyMMddHHmm", "yyyyMMdd"
    )

    fun parse(input: InputStream, nowMs: Long): Guide {
        val displayNames = LinkedHashMap<String, String>()
        val programmes = HashMap<String, MutableList<Programme>>()
        val channelIds = LinkedHashSet<String>()
        val from = nowMs - 12L * 3600_000L
        val to = nowMs + 96L * 3600_000L

        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)

        var currentChannel: String? = null
        var progChannel: String? = null
        var inProgramme = false
        var title: String? = null
        var desc: String? = null
        var icon: String? = null
        var category: String? = null
        var year: String? = null
        var start = 0L
        var stop = 0L

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "channel" -> currentChannel = parser.getAttributeValue(null, "id")
                    "display-name" -> {
                        val id = currentChannel
                        val text = safeText(parser)
                        if (id != null && text.isNotEmpty() && !displayNames.containsKey(id)) displayNames[id] = text
                    }
                    "programme" -> {
                        inProgramme = true
                        progChannel = parser.getAttributeValue(null, "channel")
                        start = parseTime(parser.getAttributeValue(null, "start")) ?: 0L
                        stop = parseTime(parser.getAttributeValue(null, "stop")) ?: 0L
                        title = null; desc = null; icon = null; category = null; year = null
                    }
                    "title" -> if (inProgramme) title = safeText(parser)
                    "desc" -> if (inProgramme && desc == null) desc = safeText(parser).ifEmpty { null }
                    "icon" -> if (inProgramme) icon = parser.getAttributeValue(null, "src")
                    "category" -> if (inProgramme && category == null) category = safeText(parser).ifEmpty { null }
                    "date" -> if (inProgramme) year = safeText(parser).take(4).ifEmpty { null }
                }
            } else if (event == XmlPullParser.END_TAG) {
                if (parser.name == "channel") currentChannel = null
                if (parser.name == "programme") {
                    val ch = progChannel
                    if (ch != null && start > 0 && stop > start && stop > from && start < to) {
                        channelIds.add(ch)
                        programmes.getOrPut(ch) { ArrayList() }.add(
                            Programme(ch, title ?: "—", desc, start, stop, icon, category, year)
                        )
                    }
                    inProgramme = false
                    progChannel = null
                }
            }
            event = parser.next()
        }

        programmes.values.forEach { list -> list.sortBy { it.startMs } }

        val normalized = HashMap<String, String>()
        for ((id, name) in displayNames) {
            val key = GuideMatcher.normalize(name)
            if (key.isNotEmpty() && !normalized.containsKey(key)) { normalized[key] = id; normalized[key.replace(" ", "")] = id }
        }
        // channels that really carry programmes win the name slot
        for (id in channelIds) {
            val byName = GuideMatcher.normalize(displayNames[id] ?: id)
            if (byName.isNotEmpty()) { normalized[byName] = id; normalized[byName.replace(" ", "")] = id }
            val byId = GuideMatcher.normalize(id)
            if (byId.isNotEmpty() && byId != byName) normalized[byId] = id
        }
        val cleaned = HashMap<String, String>()
        for (id in channelIds) {
            val k = NameClean.key(displayNames[id] ?: id)
            if (k.isNotEmpty()) cleaned[k] = id
            val kId = NameClean.key(id)
            if (kId.isNotEmpty() && kId != k) cleaned[kId] = id
        }
        return Guide(channelIds.toList(), displayNames, programmes, normalized, cleaned)
    }

    private fun safeText(parser: XmlPullParser): String = try {
        (parser.nextText() ?: "").trim()
    } catch (t: Throwable) {
        ""
    }

    fun parseTime(value: String?): Long? {
        if (value.isNullOrBlank()) return null
        val v = value.trim()
        for (f in FORMATS) {
            try {
                val sdf = SimpleDateFormat(f, Locale.US)
                sdf.isLenient = false
                if (!f.endsWith("Z")) sdf.timeZone = TimeZone.getDefault()
                val d = sdf.parse(v)
                if (d != null) return d.time
            } catch (_: Exception) {
            }
        }
        return null
    }
}
