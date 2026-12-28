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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.navytv.player.data.Channel
import com.navytv.player.data.LogoResolver
import com.navytv.player.ui.ChannelTreeOverlay
import com.navytv.player.ui.MainUi
import com.navytv.player.ui.Navy
import com.navytv.player.ui.Themes
import com.navytv.player.ui.navyBackground
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class TreeDrillTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()
    private val shots = File("build/screenshots").apply { mkdirs() }

    private fun ch(i: Int, group: String, pl: String) = Channel(
        "k$i", "NM: " + listOf("AL JADEED", "AL MANAR", "LBC INTERNATIONAL", "FUTURE TV", "MTV LEBANON")[i % 5] + " HD",
        "", null, group, i + 1, null, null, playlist = pl
    )

    @Test
    fun drill() {
        LogoResolver.warm(RuntimeEnvironment.getApplication())
        var waited = 0
        while (LogoResolver.version.value == 0 && waited < 15000) { Thread.sleep(50); waited += 50 }
        val list = ArrayList<Channel>()
        var i = 0
        for (pl in listOf("قنواتي", "M3U الاحتياطية")) {
            for (g in listOf("لبنان | LEBANON", "رياضة | SPORTS", "مصر | EGYPT")) {
                repeat(6) { list.add(ch(i++, g, pl)) }
            }
        }
        val ui = MainUi(channels = list, groups = list.map { it.group }.distinct(), current = list[2])
        var stage by androidx.compose.runtime.mutableStateOf(0)
        rule.setContent {
            LaunchedEffect(Unit) { Navy.apply(Themes.black) }
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                ChannelTreeOverlay(ui = ui, accent = Navy.accent, onPick = {}, onClose = {}, initialStage = stage)
            }
        }
        for ((s0, name) in listOf(0 to "tree-playlists", 1 to "tree-groups", 2 to "tree-channels")) {
            stage = s0
            repeat(8) { rule.waitForIdle(); Thread.sleep(40) }
            rule.waitForIdle()
            Thread.sleep(1200)
            rule.waitForIdle()
            shoot(name)
        }
    }

    private fun shoot(name: String) {
        val view: View = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        FileOutputStream(File(shots, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
