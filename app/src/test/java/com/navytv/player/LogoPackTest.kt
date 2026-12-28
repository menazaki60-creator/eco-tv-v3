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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.navytv.player.data.Channel
import com.navytv.player.data.LogoResolver
import com.navytv.player.ui.ChannelListScreen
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

/** The tree and the list with the bundled logo pack in place: does it stay instant? */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class LogoPackTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/screenshots").apply { mkdirs() }

    private val lebanese = listOf(
        "Aghani Aghani TV", "Al Ittihad TV", "Al Jadeed", "Al Mayadeen TV", "Al-Iman TV",
        "Al-Manar", "ALWifak News TV", "Arabica TV", "Charity TV", "Future TV", "Lana TV",
        "LBC International", "MTV Lebanon", "NBN", "OTV", "Tele Liban"
    )

    private fun channels(): List<Channel> =
        (0 until 900).map { i ->
            Channel(
                key = "k$i",
                name = "NM: " + lebanese[i % lebanese.size].uppercase() + " HD",
                url = "",
                logo = null,
                group = "لبنان | LEBANON",
                number = i + 1,
                tvgId = null,
                tvgName = null
            )
        }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun pack() {
        LogoResolver.warm(RuntimeEnvironment.getApplication())
        var waited = 0
        while (LogoResolver.version.value < 2 && waited < 20000) { Thread.sleep(100); waited += 100 }
        val list = channels()
        val out = StringBuilder()
        out.append("index in ${waited}ms, bundled names=${LogoResolver.bundledCount()}\n")
        var withLogo = 0
        for (c in list) if (LogoResolver.forChannel(c) != null) withLogo++
        out.append("playlist rows with a logo: $withLogo of ${list.size}\n")

        // the tree, with the pack
        val ui = MainUi(channels = list, groups = listOf("لبنان | LEBANON"), current = list[2])
        rule.setContent {
            LaunchedEffect(Unit) { Navy.apply(Themes.black) }
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                ChannelTreeOverlay(ui = ui, accent = Navy.accent, onPick = {}, onClose = {}, initialStage = 1)
            }
        }
        repeat(8) { rule.waitForIdle(); Thread.sleep(40) }
        rule.waitForIdle()
        Thread.sleep(2500)
        rule.waitForIdle()
        shoot("tree-logos")

        File(shots, "logo-pack.txt").writeText(out.toString())
    }

    private fun settle() { repeat(6) { rule.waitForIdle(); Thread.sleep(30) }; rule.waitForIdle() }

    private fun shoot(name: String) {
        val view: View = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        FileOutputStream(File(shots, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
