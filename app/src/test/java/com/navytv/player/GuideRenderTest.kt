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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class GuideRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/screenshots").apply { mkdirs() }

    @Test
    fun guideList() {
        val playlist = M3uParser.parse(File("/tmp/real/playlist.m3u").readText())
        val nowMs = System.currentTimeMillis()
        val guide = XmltvParser.parse(File("/tmp/real/guide.xml").inputStream(), nowMs)
        val channel = playlist.channels.firstOrNull { it.name.startsWith("MBC 2") } ?: playlist.channels.first()
        val id = GuideMatcher.match(channel, guide, emptyMap())
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val dayStart = cal.timeInMillis
        val day: List<Programme> = guide.day(id, dayStart, dayStart + 24L * 3600_000L)

        var ui by mutableStateOf(
            MainUi(
                channels = playlist.channels,
                groups = playlist.groups,
                current = channel,
                guideReady = true,
                clock = "19:55",
                guideChannel = channel,
                guideProgrammes = day
            )
        )
        rule.setContent {
            LaunchedEffect(Unit) { Navy.apply(Themes.black) }
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                ChannelListScreen(
                    ui = ui,
                    accent = Navy.accent,
                    player = null,
                    focusedKey = null,
                    onChannel = {},
                    onSettings = {},
                    onLinkGuide = {},
                    onGuideChannel = { c ->
                        val i = GuideMatcher.match(c, guide, emptyMap())
                        ui = ui.copy(guideChannel = c, guideProgrammes = guide.day(i, dayStart, dayStart + 24L * 3600_000L))
                    },
                    onCloseGuide = { ui = ui.copy(guideChannel = null, guideProgrammes = emptyList()) }
                )
            }
        }
        rule.onNodeWithText("Guide").performClick()
        settle()
        shoot("guide-list")
        File(shots, "guide-report.txt").writeText("channel=${channel.name} id=$id rows=${day.size}\n")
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
