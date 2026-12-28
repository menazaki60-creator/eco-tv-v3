package com.navytv.player

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.navytv.player.data.GuideMatcher
import com.navytv.player.data.M3uParser
import com.navytv.player.data.Programme
import com.navytv.player.data.XmltvParser
import com.navytv.player.ui.ChannelListScreen
import com.navytv.player.ui.MainUi
import com.navytv.player.ui.Navy
import com.navytv.player.ui.PlayerStats
import com.navytv.player.ui.Themes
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class LayoutRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/screenshots").apply { mkdirs() }

    @Test
    fun layout() {
        val playlist = M3uParser.parse(File("/tmp/real/playlist.m3u").readText())
        val nowMs = System.currentTimeMillis()
        val guide = XmltvParser.parse(File("/tmp/real/guide.xml").inputStream(), nowMs)
        val channels = playlist.channels
        val nowMap = HashMap<String, Programme>()
        for (c in channels) {
            val id = GuideMatcher.match(c, guide, emptyMap())
            guide.now(id, nowMs)?.let { nowMap[c.key] = it }
        }
        val withEpg = channels.firstOrNull { nowMap.containsKey(it.key) } ?: channels.first()
        val id = GuideMatcher.match(withEpg, guide, emptyMap())
        val now = guide.now(id, nowMs)
        val noEpg = channels.firstOrNull { !nowMap.containsKey(it.key) } ?: channels.last()

        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }
        val dayStart = cal.timeInMillis
        val base = MainUi(
            channels = channels,
            groups = playlist.groups,
            favourites = setOf(withEpg.key),
            current = withEpg,
            now = now,
            next = guide.next(id, nowMs, 3),
            nowByChannel = nowMap,
            guideReady = true,
            stats = PlayerStats(
                resolution = "1920x1080", fps = "25 fps", video = "H.264", audio = "AAC",
                bitrateKbps = 2860, bufferMs = 1200, state = "Playing", tempC = 48f,
                audioDetail = "2.0 · 48 kHz", uptimeMs = 5_400_000L
            ),
            clock = fmt(nowMs),
            dateLine = SimpleDateFormat("EEEE d MMMM", Locale("ar")).format(Date(nowMs)),
            remaining = "",
            progress = now?.let { ((nowMs - it.startMs).toFloat() / (it.endMs - it.startMs).toFloat()).coerceIn(0f, 1f) } ?: 0f,
            epgOn = true,
            weatherTemp = 18,
            weatherCode = 2,
            currentDay = guide.day(id, dayStart, dayStart + 24L * 3600_000L)
        )

        var ui by mutableStateOf(base)
        var menu by mutableStateOf(false)
        rule.setContent {
            LaunchedEffect(Unit) { Navy.apply(Themes.ocean) }
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                ChannelListScreen(
                    ui = ui,
                    accent = Navy.accent,
                    player = null,
                    focusedKey = ui.current?.key,
                    onChannel = {},
                    onSettings = {},
                    onLinkGuide = {},
                    initialMenuOpen = menu
                )
            }
        }
        settle()
        Thread.sleep(600)
        settle()
        shoot("tm-epg")

        // the same channel without guide data: the programme card collapses, the picture grows
        Thread.sleep(600)
        ui = base.copy(current = noEpg, now = null, next = emptyList(), progress = 0f, canLinkGuide = true, currentDay = emptyList())
        settle()
        Thread.sleep(600)
        settle()
        shoot("tm-no-epg")

        menu = true
        settle()
        Thread.sleep(600)
        settle()
        shoot("tm-menu")
    }

    private fun settle() {
        repeat(8) { rule.waitForIdle(); Thread.sleep(40) }
        rule.waitForIdle()
    }

    private fun shoot(name: String) {
        val view: View = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        rule.runOnUiThread { view.draw(canvas) }
        FileOutputStream(File(shots, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
