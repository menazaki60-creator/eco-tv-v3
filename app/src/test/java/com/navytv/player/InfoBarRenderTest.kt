package com.navytv.player

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.navytv.player.data.GuideMatcher
import com.navytv.player.data.M3uParser
import com.navytv.player.data.Programme
import com.navytv.player.data.XmltvParser
import com.navytv.player.ui.MainUi
import com.navytv.player.ui.Navy
import com.navytv.player.ui.PlayerStats
import com.navytv.player.ui.TvOsd
import com.navytv.player.ui.toOsd
import com.navytv.player.ui.Themes
import com.navytv.player.ui.fmt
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

/**
 * The InfoBar as the app draws it over the picture. The frame behind it is a real capture from
 * the free line (MBC 2), because this container has no decoder to play into the render.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class InfoBarRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/screenshots").apply { mkdirs() }

    @Test
    fun infoBars() {
        val playlist = M3uParser.parse(File("/tmp/real/playlist.m3u").readText())
        val nowMs = System.currentTimeMillis()
        val guide = XmltvParser.parse(File("/tmp/real/guide.xml").inputStream(), nowMs)
        val channels = playlist.channels
        val current = channels.firstOrNull { it.name.startsWith("MBC 2") } ?: channels.first()
        val id = GuideMatcher.match(current, guide, emptyMap())
        val now = guide.now(id, nowMs)
        val nowMap = HashMap<String, Programme>()
        now?.let { nowMap[current.key] = it }

        val ui = MainUi(
            channels = channels,
            current = current,
            now = now,
            next = guide.next(id, nowMs, 2),
            nowByChannel = nowMap,
            guideReady = true,
            stats = PlayerStats(
                resolution = "1920x1080",
                fps = "25 fps",
                video = "H.264",
                audio = "AAC",
                bitrateKbps = 2860,
                bufferMs = 2100,
                state = "Playing",
                tempC = 48f,
                ip = localIp(),
                audioDetail = "2.0  \u00b7  48 kHz",
                uptimeMs = 8_040_000L
            ),
            city = "Tripoli",
            clock = fmt(nowMs),
            dateLine = SimpleDateFormat("EEEE d MMMM", Locale("ar")).format(Date(nowMs)),
            remaining = now?.let {
                val m = ((it.endMs - nowMs) / 60000L).toInt().coerceAtLeast(0)
                if (m >= 60) "${m / 60}h ${m % 60}min left" else "$m min left"
            } ?: "",
            progress = now?.let { ((nowMs - it.startMs).toFloat() / (it.endMs - it.startMs).toFloat()).coerceIn(0f, 1f) } ?: 0f,
            weatherTemp = 18,
            weatherCode = 2
        )

        val brightChannels = channels.filter { it.name.startsWith("Al Jadeed") }
        val bright = brightChannels.firstOrNull() ?: current
        val brightId = GuideMatcher.match(bright, guide, emptyMap())
        val brightUi = ui.copy(
            current = bright,
            now = guide.now(brightId, nowMs),
            next = guide.next(brightId, nowMs, 2),
            nowByChannel = guide.now(brightId, nowMs)?.let { mapOf(bright.key to it) } ?: emptyMap()
        )

        val frame = BitmapFactory.decodeFile("/downloads/live-mbc2.png").asImageBitmap()
        val brightFrame = BitmapFactory.decodeFile("/downloads/live-al-jadeed.png").asImageBitmap()

        var themeId by mutableStateOf("black")
        rule.setContent {
            LaunchedEffect(themeId) { Navy.apply(Themes.of(themeId)) }
            Box(Modifier.fillMaxSize()) {
                Image(
                    bitmap = if (themeId == "bright") brightFrame else frame,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                TvOsd(
                    if (themeId == "bright") brightUi.toOsd() else ui.toOsd(),
                    Modifier.align(Alignment.BottomCenter),
                    if (themeId == "bright") Themes.black.let { Color(it.acc) } else Navy.accent
                )
            }
        }
        for (t in listOf("black", "navy", "emerald", "crimson", "bright")) {
            themeId = t
            settle()
            shoot("infobar-${t}")
        }
    }

    private fun localIp(): String = runCatching {
        java.net.NetworkInterface.getNetworkInterfaces().toList()
            .asSequence()
            .filter { it.isUp && !it.isLoopback && !it.name.startsWith("docker") }
            .flatMap { it.inetAddresses.toList().asSequence() }
            .firstOrNull { !it.isLoopbackAddress && it is java.net.Inet4Address }
            ?.hostAddress
    }.getOrNull() ?: ""

    private fun settle() {
        repeat(6) {
            rule.waitForIdle()
            Thread.sleep(350)
        }
    }

    private fun shoot(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        FileOutputStream(File(shots, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT $name ${view.width}x${view.height}")
    }
}
