package com.navytv.player

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.navytv.player.data.Channel
import com.navytv.player.data.Programme
import com.navytv.player.ui.ChannelListScreen
import com.navytv.player.ui.MainUi
import com.navytv.player.ui.Navy
import com.navytv.player.ui.PlayerStats
import com.navytv.player.ui.Themes
import com.navytv.player.ui.navyBackground
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Renders the Live screen's right pane: the programme block and the channel block. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class LivePaneRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/screenshots").apply { mkdirs() }

    private val names = listOf(
        "Aghani Aghani TV", "Al Ittihad TV", "Al Jadeed", "Al Mayadeen TV", "Al-Iman TV",
        "Al-Manar", "ALWifak News TV", "Arabica TV", "Charity TV", "Future TV", "Lana TV",
        "LBC International"
    )

    private fun channels(): List<Channel> = names.mapIndexed { i, n ->
        Channel(
            key = "k$i",
            name = "$n (1080p)",
            url = "",
            logo = File("/tmp/posters/p${i % 12}.png").takeIf { it.exists() }?.toURI()?.toString(),
            group = "لبنان | LEBANON",
            number = i + 1,
            tvgId = null,
            tvgName = n
        )
    }

    private fun now(): Programme {
        val start = System.currentTimeMillis() - 22 * 60_000L
        return Programme(
            channelId = "AlJadeed.lb@SD",
            title = "نشرة الأخبار المسائية",
            desc = "آخر التطورات في لبنان والمنطقة، تقارير ميدانية ومقابلات مع المراسلين، " +
                "إضافة إلى نشرة الطقس والرياضة.",
            startMs = start,
            endMs = start + 60 * 60_000L,
            icon = null,
            category = "أخبار",
            year = null
        )
    }

    @Test
    fun pane() {
        val list = channels()
        val programme = now()
        val next = Programme(
            channelId = "AlJadeed.lb@SD",
            title = "Concert",
            desc = null,
            startMs = programme.endMs,
            endMs = programme.endMs + 45 * 60_000L,
            icon = null,
            category = null,
            year = null
        )
        val ui = MainUi(
            channels = list,
            groups = listOf("لبنان | LEBANON"),
            current = null,
            now = programme,
            next = listOf(next),
            channelInfoName = list[2].name,
            channelDesc = "قناة لبنانية عامة تبث الأخبار والبرامج السياسية والترفيهية.",
            stats = PlayerStats(),
            clock = "19:52",
            epgOn = true
        )
        rule.setContent {
            LaunchedEffect(Unit) { Navy.apply(Themes.ocean) }
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                ChannelListScreen(
                    ui = ui,
                    accent = Navy.accent,
                    player = null,
                    focusState = androidx.compose.runtime.mutableStateOf(
                        com.navytv.player.ui.FocusInfo(list[2], programme, next)
                    ),
                    onChannel = {},
                    onSettings = {},
                    onLinkGuide = {}
                )
            }
        }
        settle()
        Thread.sleep(1500)
        settle()
        shoot("live-pane-nothing-playing")
    }

    /** a channel the guide knows nothing about and Wikipedia has nothing for: one line, no box */
    @Test
    fun noInfo() {
        val list = channels()
        val ui = MainUi(
            channels = list,
            groups = listOf("لبنان | LEBANON"),
            current = null,
            now = null,
            next = emptyList(),
            channelInfoName = null,
            channelDesc = null,
            stats = PlayerStats(),
            clock = "19:52",
            epgOn = true
        )
        rule.setContent {
            LaunchedEffect(Unit) { Navy.apply(Themes.ocean) }
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                ChannelListScreen(
                    ui = ui,
                    accent = Navy.accent,
                    player = null,
                    focusState = androidx.compose.runtime.mutableStateOf(
                        com.navytv.player.ui.FocusInfo(list[2], null, null)
                    ),
                    onChannel = {},
                    onSettings = {},
                    onLinkGuide = {}
                )
            }
        }
        settle()
        Thread.sleep(1200)
        settle()
        shoot("live-pane-no-info")
    }

    private fun settle() {
        repeat(8) { rule.waitForIdle(); Thread.sleep(40) }
        rule.waitForIdle()
    }

    private fun shoot(name: String) {
        val view: View = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        FileOutputStream(File(shots, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
