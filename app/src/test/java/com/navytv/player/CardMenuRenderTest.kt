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
import com.navytv.player.ui.CardMenuOverlay
import com.navytv.player.ui.Navy
import com.navytv.player.ui.Themes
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
class CardMenuRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun menu() {
        rule.setContent {
            LaunchedEffect(Unit) { Navy.apply(Themes.black) }
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF1B2A3A))) {
                CardMenuOverlay(
                    accent = Navy.accent,
                    onTv = {}, onMovies = {}, onShows = {}, onSettings = {}, onClose = {}
                )
            }
        }
        repeat(8) { rule.waitForIdle(); Thread.sleep(40) }
        rule.waitForIdle()
        val view: View = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/screenshots").apply { mkdirs() }
        FileOutputStream(File(dir, "card-menu.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
