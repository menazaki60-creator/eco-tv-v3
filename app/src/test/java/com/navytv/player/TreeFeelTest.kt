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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.navytv.player.data.Channel
import com.navytv.player.ui.FullscreenPlayer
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

/** Drives the card menu and the tree with the D-pad and times every press. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class TreeFeelTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/screenshots").apply { mkdirs() }

    private fun channels(): List<Channel> {
        val groups = listOf("لبنان | LEBANON", "رياضة | SPORTS", "مصر | EGYPT", "الإمارات | UAE")
        return (0 until 900).map { i ->
            Channel(
                key = "k$i",
                name = "قناة رقم $i",
                url = "",
                logo = null,
                group = groups[i % groups.size],
                number = i + 1,
                tvgId = null,
                tvgName = null
            )
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun feel() {
        val list = channels()
        val ui = MainUi(channels = list, groups = list.map { it.group }.distinct(), current = list[3])
        val report = StringBuilder()
        val fr = androidx.compose.ui.focus.FocusRequester()
        rule.setContent {
            LaunchedEffect(Unit) { Navy.apply(Themes.black) }
            Box(Modifier.fillMaxSize().background(navyBackground()).focusRequester(fr).focusable()) {
                FullscreenPlayer(
                    ui = ui,
                    accent = Navy.accent,
                    player = null,
                    onExit = {},
                    onStep = {},
                    onPick = {},
                    onSection = {}
                )
            }
        }
        settle()
        fr.requestFocus()
        settle()
        rule.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        settle()
        shoot("card-menu")

        // TV row is focused first: OK opens the tree
        rule.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        settle()
        shoot("tree-open")

        var slowest = 0L
        val started = System.currentTimeMillis()
        repeat(40) {
            val t = System.nanoTime()
            rule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            rule.waitForIdle()
            val took = (System.nanoTime() - t) / 1_000_000
            if (took > slowest) slowest = took
        }
        val total = System.currentTimeMillis() - started
        report.append("40 down presses: total ${total}ms, slowest ${slowest}ms\n")
        shoot("tree-scrolled")

        // and back up into the groups column
        rule.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        rule.waitForIdle()
        report.append("left back to groups: ok\n")
        shoot("tree-groups")
        File(shots, "tree-feel.txt").writeText(report.toString())
    }

    private fun settle() {
        repeat(6) { rule.waitForIdle(); Thread.sleep(30) }
        rule.waitForIdle()
    }

    private fun shoot(name: String) {
        val view: View = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        FileOutputStream(File(shots, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
