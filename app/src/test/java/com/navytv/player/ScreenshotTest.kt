package com.navytv.player

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.navytv.player.data.Channel
import com.navytv.player.data.Programme
import com.navytv.player.ui.Accents
import com.navytv.player.ui.FullscreenPlayer
import com.navytv.player.ui.MainScreen
import com.navytv.player.ui.MainUi
import com.navytv.player.ui.PlayerStats
import com.navytv.player.ui.navyBackground
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-mdpi")
class ScreenshotTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val now = System.currentTimeMillis()

    private fun ch(number: Int, name: String, group: String) =
        Channel("k$number", name, "http://example.invalid/stream/$number", null, group, number, null, null)

    private fun demoUi(epg: Boolean = true): MainUi {
        val channels = listOf(
            ch(96, "AD Nat Geo HD", "Documentary Channels"),
            ch(97, "Al Jazeera Documentary HD", "Documentary Channels"),
            ch(98, "Asharq Discovery", "Documentary Channels"),
            ch(99, "Asharq Documentary", "Documentary Channels"),
            ch(100, "Wild TV", "Documentary Channels"),
            ch(101, "Yemen Documentary", "Documentary Channels"),
            ch(102, "5 Movies", "Movies Channels"),
            ch(103, "MBC 2", "Movies Channels"),
            ch(104, "MBC Action", "Movies Channels"),
            ch(105, "MBC Max", "Movies Channels")
        )
        val current = channels.first()
        val p1 = Programme(
            "k96",
            "Lost Cities with Albert Lin",
            "أعظم رحلات القطارات في العالم، من أعلى القمم إلى أعماق الوديان، مع صور حصرية عن أسرار المدن المفقودة.",
            now - 12 * 60_000L,
            now + 42 * 60_000L,
            null,
            "Documentary",
            "2019"
        )
        val p2 = Programme("k96", "الكاب.. مستحيل", "سكة حديد روكي ماونتن.", now + 42 * 60_000L, now + 96 * 60_000L, null, "Documentary", null)
        val p3 = Programme("k96", "الدفاع عن أوروبا", "أطلس الأماكن المعلومة.", now + 96 * 60_000L, now + 150 * 60_000L, null, "Documentary", null)
        val byChannel = if (epg) mapOf("k96" to p1, "k97" to p2, "k98" to p3, "k99" to p2) else emptyMap()
        return MainUi(
            channels = channels,
            groups = listOf("Documentary Channels", "Movies Channels"),
            favourites = setOf("k97"),
            current = current,
            now = if (epg) p1 else null,
            next = if (epg) listOf(p2, p3) else emptyList(),
            nowByChannel = byChannel,
            guideReady = epg,
            loading = false,
            stats = PlayerStats(
                resolution = "1280x720",
                fps = "50 fps",
                video = "H.264",
                audio = "AAC",
                bitrateKbps = 3226,
                bufferMs = 1800,
                state = "Playing"
            ),
            clock = "17:57",
            dateLine = "السبت 19 كانون الأول",
            remaining = "42 min left",
            progress = 0.22f,
            epgOn = epg
        )
    }

    @Test
    fun mainScreenWithGuide() {
        rule.setContent {
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                MainScreen(
                    ui = demoUi(true),
                    accent = Accents.red,
                    player = null,
                    forcedFocusKey = "k97",
                    onChannel = {},
                    onSettings = {},
                    onLinkGuide = {}
                )
            }
        }
        shoot("main")
    }

    @Test
    fun mainScreenGuideOff() {
        rule.setContent {
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                MainScreen(
                    ui = demoUi(false),
                    accent = Accents.red,
                    player = null,
                    forcedFocusKey = "k97",
                    onChannel = {},
                    onSettings = {},
                    onLinkGuide = {}
                )
            }
        }
        shoot("main-epg-off")
    }

    @Test
    fun playerOverlay() {
        rule.setContent {
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                FullscreenPlayer(ui = demoUi(true), accent = Accents.red, player = null, onExit = {})
            }
        }
        shoot("player-overlay")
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
        val dir = File("build/screenshots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT $name ${view.width}x${view.height}")
    }
}
