package com.navytv.player

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.navytv.player.data.Channel
import com.navytv.player.data.GuideMatcher
import com.navytv.player.data.Http
import com.navytv.player.data.M3uParser
import com.navytv.player.data.Programme
import com.navytv.player.data.XmltvParser
import com.navytv.player.ui.Accents
import com.navytv.player.ui.FullscreenPlayer
import com.navytv.player.ui.MainScreen
import com.navytv.player.ui.MainUi
import com.navytv.player.ui.PlayerStats
import com.navytv.player.ui.fmt
import com.navytv.player.ui.navyBackground
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.GZIPInputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-mdpi")
class RealDataTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val playlistUrl =
        "https://drive.usercontent.google.com/download?id=1TQFfgJa_ezfKlLFPvi_hmc62N9BC8w6P&export=download"
    private val guideUrl =
        "https://drive.usercontent.google.com/download?id=1TyyxqO8WiieSju59KnQVI2wxWqZQIl93&export=download"

    private val out = StringBuilder()
    private val shots = File("build/screenshots").apply { mkdirs() }

    private fun log(line: String) {
        out.append(line).append('\n')
    }

    @Test
    fun realDataRun() {
        val started = System.currentTimeMillis()
        val playlistText = try {
            Http.fetchText(playlistUrl).also { log("playlist: downloaded ${it.length} chars") }
        } catch (t: Throwable) {
            log("playlist: download failed (${t.javaClass.simpleName}: ${t.message}), using local copy")
            File("/tmp/real/playlist.m3u").readText()
        }
        val playlist = M3uParser.parse(playlistText)
        log("playlist: ${playlist.channels.size} channels, ${playlist.groups.size} groups")
        log("playlist: groups = " + playlist.groups.joinToString(" | "))
        log("playlist: channels with logo = ${playlist.channels.count { !it.logo.isNullOrBlank() }}")
        log("playlist: channels with tvg-id = ${playlist.channels.count { !it.tvgId.isNullOrBlank() }}")
        log("playlist: first 3 = " + playlist.channels.take(3).joinToString(" ; ") { "${it.number}.${it.name} [${it.group}]" })

        val guideFile = File("build/real-guide.xml")
        try {
            Http.download(guideUrl, guideFile)
            log("guide: downloaded ${guideFile.length()} bytes, gzip=${Http.isGzip(guideFile)}")
        } catch (t: Throwable) {
            log("guide: download failed (${t.javaClass.simpleName}: ${t.message}), using local copy")
            File("/tmp/real/guide.bin").copyTo(guideFile, true)
        }
        val nowMs = System.currentTimeMillis()
        val guide = guideFile.inputStream().use { raw ->
            val stream = if (Http.isGzip(guideFile)) GZIPInputStream(raw, 1 shl 16) else raw
            XmltvParser.parse(stream, nowMs)
        }
        log("guide: ${guide.channelIds.size} channels with programmes, ${guide.programmes.values.sumOf { it.size }} programmes in the window, ${guide.displayNames.size} display names")

        var exact = 0
        var byName = 0
        var none = 0
        val matched = LinkedHashMap<String, String>()
        for (channel in playlist.channels) {
            val id = GuideMatcher.match(channel, guide, emptyMap())
            if (id == null) {
                none++
            } else {
                matched[channel.key] = id
                if (channel.tvgId == id) exact++ else byName++
            }
        }
        log("match: exact tvg-id = $exact, by normalized name = $byName, unmatched = $none")
        log("match: coverage = ${"%.0f".format(matched.size * 100.0 / playlist.channels.size)}%")

        val withIcon = guide.programmes.values.flatten().count { !it.icon.isNullOrBlank() }
        val channelsWithIcon = guide.programmes.count { (_, list) -> list.any { !it.icon.isNullOrBlank() } }
        log("artwork coverage: $withIcon programmes carry an <icon>, across $channelsWithIcon of ${guide.programmes.size} guide channels")
        log("artwork sample: " + guide.programmes.values.flatten().firstOrNull { !it.icon.isNullOrBlank() }?.let { "${it.channelId} -> ${it.icon}" })

        val nowMap = HashMap<String, Programme>()
        for (channel in playlist.channels) {
            val id = matched[channel.key] ?: continue
            guide.now(id, nowMs)?.let { nowMap[channel.key] = it }
        }
        log("now/next: channels with a current programme = ${nowMap.size}")
        log("now/next: sample")
        playlist.channels.filter { matched.containsKey(it.key) }.take(6).forEach { channel ->
            val id = matched[channel.key]
            val now = guide.now(id, nowMs)
            val next = guide.next(id, nowMs, 2)
            log("  - ${channel.number} ${channel.name} [${channel.group}] -> ${id}")
            log("      now: ${now?.let { "${fmt(it.startMs)}-${fmt(it.endMs)} ${it.title}" } ?: "none"}")
            next.forEach { log("      next: ${fmt(it.startMs)} ${it.title}") }
            if (now?.desc != null) log("      desc: ${now!!.desc!!.take(90)}")
        }
        val zone = SimpleDateFormat("Z", Locale.US).format(Date(nowMs))
        log("local time: device offset $zone, clock sample ${fmt(nowMs)}, day ${SimpleDateFormat("EEEE d MMMM", Locale("ar")).format(Date(nowMs))}")

        // unmatched examples, to judge the matcher
        log("unmatched: sample = " + playlist.channels.filter { !matched.containsKey(it.key) }.take(8)
            .joinToString(" ; ") { "${it.name} [${it.group}]" })
        log("elapsed ms = ${System.currentTimeMillis() - started}")

        val current = playlist.channels.first { matched.containsKey(it.key) && nowMap.containsKey(it.key) }
        val currentId = matched[current.key]
        val realUi = MainUi(
            channels = playlist.channels,
            groups = playlist.groups,
            favourites = setOf(current.key),
            current = current,
            now = guide.now(currentId, nowMs),
            next = guide.next(currentId, nowMs, 3),
            nowByChannel = nowMap,
            guideReady = true,
            stats = PlayerStats(
                resolution = "1920x1080",
                fps = "25 fps",
                video = "H.264",
                audio = "AAC",
                bitrateKbps = 2860,
                bufferMs = 2100,
                state = "Playing"
            ),
            clock = fmt(nowMs),
            dateLine = SimpleDateFormat("EEEE d MMMM", Locale("ar")).format(Date(nowMs)),
            remaining = guide.now(currentId, nowMs)?.let { p ->
                val mins = ((p.endMs - nowMs) / 60000L).toInt().coerceAtLeast(0)
                if (mins >= 60) "${mins / 60}h ${mins % 60}min left" else "$mins min left"
            } ?: "",
            progress = guide.now(currentId, nowMs)?.let { p ->
                ((nowMs - p.startMs).toFloat() / (p.endMs - p.startMs).toFloat()).coerceIn(0f, 1f)
            } ?: 0f,
            epgOn = true
        )

        var screen by mutableStateOf("main")
        rule.setContent {
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                when (screen) {
                    "main" -> MainScreen(realUi, Accents.red, null, current.key, {}, {}, {})
                    "off" -> MainScreen(
                        realUi.copy(epgOn = false, now = null, next = emptyList(), nowByChannel = emptyMap()),
                        Accents.red, null, current.key, {}, {}, {}
                    )
                    else -> FullscreenPlayer(realUi, Accents.red, null, {})
                }
            }
        }
        shoot("real-main")
        screen = "off"
        shoot("real-epg-off")
        screen = "overlay"
        shoot("real-overlay")

        File(shots, "report.txt").writeText(out.toString())
        println(out.toString())
    }

    private fun shoot(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(
                View.MeasureSpec.makeMeasureSpec(960, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(540, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, 960, 540)
        }
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        FileOutputStream(File(shots, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
