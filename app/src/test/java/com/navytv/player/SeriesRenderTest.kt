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
import com.navytv.player.data.Channel
import com.navytv.player.data.Episode
import com.navytv.player.data.SeriesDetail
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
class SeriesRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/screenshots").apply { mkdirs() }

    private val series = listOf(
        Triple("دراما عربية", "الهيبة", "https://upload.wikimedia.org/wikipedia/en/thumb/8/8a/Al_Hayba_poster.jpg/180px-Al_Hayba_poster.jpg"),
        Triple("دراما عربية", "ما فيي", null),
        Triple("دراما عربية", "ع الهوا", null),
        Triple("دراما عربية", "كريمي", null),
        Triple("دراما عربية", "لعبة الموت", null),
        Triple("دراما عربية", "سنتري", null),
        Triple("مدبلج", "بيكي بلايندرز", null),
        Triple("مدبلج", "لوست", null),
        Triple("مدبلج", "بريكنغ باد", null),
        Triple("مدبلج", "ذا بلاك ليست", null),
        Triple("مدبلج", "فريندز", null),
        Triple("مدبلج", "شيرنوبل", null)
    ).mapIndexed { i, (g, n, logo) -> Channel("ser:${1000 + i}", n, "", logo, g, 0, null, n) }

    private fun detailOf(name: String): SeriesDetail {
        val seasons = listOf(1, 2, 3)
        val map = HashMap<Int, List<Episode>>()
        for (s in seasons) {
            map[s] = (1..9).map {
                Episode(5000 + s * 100 + it, s, it, "الحلقة $it", "mp4")
            }
        }
        return SeriesDetail(name, seasons, map, null, null)
    }

    @Test
    fun seriesFlow() {
        var ui by mutableStateOf(
            MainUi(
                series = series,
                clock = "19:48",
                seriesDetail = null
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
                    onNeedSeries = {},
                    onSeries = { s -> ui = ui.copy(seriesDetail = detailOf(s.name)) },
                    onCloseSeries = { ui = ui.copy(seriesDetail = null) },
                    onEpisode = { _, _, _ -> }
                )
            }
        }
        rule.onNodeWithText("Series").performClick()
        settle()
        shoot("series-list")

        rule.onAllNodesWithText("الهيبة")[0].performClick()
        settle()
        shoot("series-detail")

        rule.onAllNodesWithText("الحلقة 4")[0].performClick()
        settle()
        shoot("series-episode-focused")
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
