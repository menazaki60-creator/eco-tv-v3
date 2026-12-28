package com.navytv.player

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.navytv.player.data.Guide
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
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class BigRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/screenshots").apply { mkdirs() }

    private fun loadGuide(): Guide {
        val f = File("build/real-guide.xml")
        if (!f.exists()) {
            Http.download(
                "https://drive.usercontent.google.com/download?id=1TyyxqO8WiieSju59KnQVI2wxWqZQIl93&export=download",
                f
            )
        }
        return f.inputStream().use { raw ->
            val stream = if (Http.isGzip(f)) GZIPInputStream(raw, 1 shl 16) else raw
            XmltvParser.parse(stream, System.currentTimeMillis())
        }
    }

    @Test
    fun bigScreens() {
        val playlist = M3uParser.parse(File("/tmp/real/playlist.m3u").readText())
        val guide = loadGuide()
        val nowMs = System.currentTimeMillis()

        val lebanon = playlist.channels.filter { it.group.contains("LEBANON", true) }
        val mbc = playlist.channels.filter {
            Regex("^MBC\\s?[0-9]|^MBC Action|^MBC Drama|^MBC Masr|^MBC Max|^MBC Bollywood", RegexOption.IGNORE_CASE)
                .containsMatchIn(it.name)
        }
        val channels = (lebanon + mbc).distinctBy { it.key }

        val matches = HashMap<String, String?>()
        val nowMap = HashMap<String, Programme>()
        for (c in channels) {
            val id = GuideMatcher.match(c, guide, emptyMap())
            matches[c.key] = id
            guide.now(id, nowMs)?.let { nowMap[c.key] = it }
        }
        val current = channels.firstOrNull { it.name.startsWith("MBC 2") } ?: channels.first()
        val currentId = matches[current.key]

        val weather = try {
            val body = Http.fetchText("https://api.open-meteo.com/v1/forecast?latitude=33.89&longitude=35.50&current=temperature_2m,weather_code&timezone=auto")
            val t = body.substringAfterLast("temperature_2m", "").dropWhile { !it.isDigit() && it != '-' }.takeWhile { it.isDigit() || it == '-' || it == '.' }.toDoubleOrNull()
            val c = body.substringAfterLast("weather_code", "").dropWhile { !it.isDigit() }.takeWhile { it.isDigit() }.toIntOrNull()
            if (t != null && c != null) Pair(Math.round(t).toInt(), c) else null
        } catch (e: Throwable) { null }
        File(shots, "weather.txt").writeText("weather=" + weather)

        val ui = MainUi(
            channels = channels,
            groups = channels.map { it.group }.distinct(),
            favourites = setOf(channels[0].key, current.key),
            current = current,
            now = guide.now(currentId, nowMs),
            next = guide.next(currentId, nowMs, 2),
            nowByChannel = nowMap,
            guideReady = true,
            stats = PlayerStats("1920x1080", "25 fps", "H.264", "AAC", 2860, 2100, "Playing"),
            clock = fmt(nowMs),
            dateLine = SimpleDateFormat("EEEE d MMMM", Locale("ar")).format(Date(nowMs)),
            remaining = guide.now(currentId, nowMs)?.let { p ->
                val m = ((p.endMs - nowMs) / 60000L).toInt().coerceAtLeast(0)
                if (m >= 60) "${m / 60}h ${m % 60}min left" else "$m min left"
            } ?: "",
            progress = guide.now(currentId, nowMs)?.let { p ->
                ((nowMs - p.startMs).toFloat() / (p.endMs - p.startMs).toFloat()).coerceIn(0f, 1f)
            } ?: 0f,
            epgOn = true,
            weatherTemp = weather?.first,
            weatherCode = weather?.second ?: -1
        )
        File(shots, "big-report.txt").writeText(
            "channels=${channels.size} matched=${matches.count { it.value != null }} current=${current.name}->${currentId}\n" +
                channels.joinToString("\n") { "${it.number} ${it.name} [${it.group}] epg=${matches[it.key]}" }
        )

        var screen by mutableStateOf("on")
        rule.setContent {
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                when (screen) {
                    "on" -> MainScreen(ui, Accents.red, null, current.key, {}, {}, {})
                    "off" -> MainScreen(
                        ui.copy(epgOn = false, now = null, next = emptyList(), nowByChannel = emptyMap()),
                        Accents.red, null, current.key, {}, {}, {}
                    )
                    else -> FullscreenPlayer(ui, Accents.red, null, {})
                }
            }
        }
        settle()
        shoot("big-main")
        screen = "off"
        settle()
        shoot("big-epg-off")
        screen = "overlay"
        settle()
        shoot("big-overlay")
    }

    private fun settle() {
        repeat(6) {
            rule.waitForIdle()
            Thread.sleep(400)
        }
    }

    private fun shoot(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, 1920, 1080)
        }
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        FileOutputStream(File(shots, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT $name ${view.width}x${view.height}")
    }
}
