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
import androidx.compose.ui.test.onAllNodesWithText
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
class ListRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/screenshots").apply { mkdirs() }

    @Test
    fun listScreens() {
        val playlist = M3uParser.parse(File("/tmp/real/playlist.m3u").readText())
        val nowMs = System.currentTimeMillis()
        val guide = XmltvParser.parse(File("/tmp/real/guide.xml").inputStream(), nowMs)

        val channels = playlist.channels
        val nowMap = HashMap<String, Programme>()
        val ids = HashMap<String, String?>()
        for (c in channels) {
            val id = GuideMatcher.match(c, guide, emptyMap())
            ids[c.key] = id
            guide.now(id, nowMs)?.let { nowMap[c.key] = it }
        }
        val current = channels.firstOrNull { it.name.startsWith("MBC 2") } ?: channels.first()
        val currentId = ids[current.key]
        val now = guide.now(currentId, nowMs)
        val remaining = now?.let {
            val m = ((it.endMs - nowMs) / 60000L).toInt().coerceAtLeast(0)
            if (m >= 60) "${m / 60}h ${m % 60}min left" else "$m min left"
        } ?: ""

        val ui = MainUi(
            channels = channels,
            groups = channels.map { it.group }.distinct(),
            favourites = setOf(channels.getOrNull(0)?.key ?: "", current.key),
            current = current,
            now = now,
            next = guide.next(currentId, nowMs, 3),
            nowByChannel = nowMap,
            guideReady = true,
            stats = PlayerStats(
                resolution = "1920x1080",
                fps = "25 fps",
                video = "H.264",
                audio = "AAC",
                bitrateKbps = 2860,
                bufferMs = 1200,
                state = "Playing",
                tempC = 48f,
                audioDetail = "2.0  \u00b7  48 kHz",
                uptimeMs = 5_400_000L
            ),
            clock = fmt(nowMs),
            dateLine = SimpleDateFormat("EEEE d MMMM", Locale("ar")).format(Date(nowMs)),
            remaining = remaining,
            progress = now?.let { ((nowMs - it.startMs).toFloat() / (it.endMs - it.startMs).toFloat()).coerceIn(0f, 1f) } ?: 0f,
            epgOn = true,
            weatherTemp = 18,
            weatherCode = 2
        )

        var themeId by mutableStateOf("black")
        rule.setContent {
            LaunchedEffect(themeId) { Navy.apply(Themes.of(themeId)) }
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                ChannelListScreen(ui = ui, accent = Navy.accent, player = null, onChannel = {}, onSettings = {}, onLinkGuide = {})
            }
        }
        for (t in Themes.all) {
            themeId = t.id
            settle()
            shoot("list-${t.id}")
        }
        File(shots, "list-report.txt").writeText(
            "channels=${channels.size} matched=${ids.count { it.value != null }} current=${current.name} now=${now?.title}\n"
        )
    }

    @Test
    fun settingsScreen() {
        var themeId by mutableStateOf("black")
        rule.setContent {
            LaunchedEffect(themeId) { Navy.apply(Themes.of(themeId)) }
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                com.navytv.player.ui.SetupScreen(
                    mode = "m3u",
                    xtHost = "",
                    xtUser = "",
                    xtPass = "",
                    playlistUrl = "https://example.com/playlist.m3u",
                    guideUrl = "https://example.com/guide.xml.gz",
                    themeId = themeId,
                    epgEnabled = true,
                    city = "Tripoli",
                    busy = false,
                    error = null,
                    canCancel = true,
                    onSave = { },
                    onTheme = { themeId = it },
                    onEpg = {},
                    onCity = {},
                    onCancel = {}
                )
            }
        }
        settle()
        shoot("list-settings")
    }

    private fun settle() {
        repeat(6) {
            rule.waitForIdle()
            Thread.sleep(350)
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

    @Test
    fun groupsTabView() {
        val playlist = M3uParser.parse(File("/tmp/real/playlist.m3u").readText())
        val nowMs = System.currentTimeMillis()
        val guide = XmltvParser.parse(File("/tmp/real/guide.xml").inputStream(), nowMs)
        val channels = playlist.channels
        val nowMap = HashMap<String, Programme>()
        for (c in channels) {
            val id = GuideMatcher.match(c, guide, emptyMap())
            guide.now(id, nowMs)?.let { nowMap[c.key] = it }
        }
        val current = channels.firstOrNull { it.name.startsWith("MBC 2") } ?: channels.first()
        val ui = MainUi(
            channels = channels,
            groups = channels.map { it.group }.distinct(),
            favourites = setOf(current.key),
            current = null,
            nowByChannel = nowMap,
            guideReady = true,
            clock = fmt(nowMs)
        )
        var themeId by mutableStateOf("black")
        rule.setContent {
            LaunchedEffect(themeId) { Navy.apply(Themes.of(themeId)) }
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                ChannelListScreen(ui = ui, accent = Navy.accent, player = null, onChannel = {}, onSettings = {}, onLinkGuide = {})
            }
        }
        rule.onNodeWithText("Groups").performClick()
        settle()
        shoot("list-groups")
        runCatching {
            val firstGroup = channels.first().group.uppercase()
            rule.onAllNodesWithText(firstGroup)[0].performClick()
            settle()
            shoot("list-group-open")
        }
    }
}
