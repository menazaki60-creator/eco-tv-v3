package com.navytv.player

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.navytv.player.data.Channel
import com.navytv.player.data.VodDetail
import com.navytv.player.ui.MainUi
import com.navytv.player.ui.Navy
import com.navytv.player.ui.Themes
import com.navytv.player.ui.VodRowsScreen
import com.navytv.player.ui.navyBackground
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Renders the poster grid the way the Movies tab draws it, so the layout can be looked at. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class GridRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/screenshots").apply { mkdirs() }

    private val titles = listOf(
        "الفيل الأزرق 2", "كازابلانكا", "ولاد رزق 3", "تراب الماس", "الأصليين",
        "الهيبة", "ما فيي", "ع الهوا", "كريمي", "بيروت ٦:٠٧", "نادي الرجال", "يوم الدين"
    )
    private val cats = listOf("أفلام عربية", "أفلام أجنبية", "أفلام هندية", "أفلام تركية")

    private fun movies(): List<Channel> = titles.mapIndexed { i, t ->
        val file = File("/tmp/posters/p$i.png")
        Channel(
            key = "vod:${100 + i}",
            name = t,
            url = "",
            logo = if (file.exists()) file.toURI().toString() else null,
            group = cats[i % cats.size],
            number = 0,
            tvgId = null,
            tvgName = t
        )
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun grid() {
        val list = movies()
        val base = MainUi(vod = list, vodDetail = null)
        var ui by mutableStateOf(base)
        rule.setContent {
            LaunchedEffect(Unit) { Navy.apply(Themes.ocean) }
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                VodRowsScreen(
                    ui = ui,
                    accent = Navy.accent,
                    series = false,
                    pageState = rememberLazyListState(),
                    onNeedData = {},
                    onPeek = {},
                    onOpen = {},
                    onPlay = {},
                    onEpisode = { _, _, _ -> }
                )
            }
        }
        settle()
        Thread.sleep(1500)
        settle()
        shoot("grid-movies")

        // two presses right, one down: focus travels along the row and between rows
        rule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        rule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        settle()
        Thread.sleep(400)
        settle()
        shoot("grid-focus-row")

        // a movie opened: the detail pane from the playlist's own info
        ui = base.copy(
            vodDetail = VodDetail(
                title = "ولاد رزق 3",
                plot = "يعود الأخوة إلى عالم الجريمة بعد سنوات، ويجدون أنفسهم أمام صفقة لا يمكن رفضها.",
                cast = "أحمد عز، عمرو يوسف، كريم قاسم",
                director = "طارق العريان",
                genre = "أكشن / جريمة",
                year = "2024",
                rating = "7.1",
                duration = "2س 05د",
                poster = File("/tmp/posters/p2.png").toURI().toString()
            )
        )
        settle()
        Thread.sleep(900)
        settle()
        shoot("grid-detail")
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
