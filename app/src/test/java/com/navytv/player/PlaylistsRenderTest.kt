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
import com.navytv.player.data.SavedPlaylist
import com.navytv.player.ui.Navy
import com.navytv.player.ui.PlaylistsScreen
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

/** Renders Settings → Playlists: the saved list, the test line and the add form. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class PlaylistsRenderTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/screenshots").apply { mkdirs() }

    @Test
    fun screen() {
        val saved = listOf(
            SavedPlaylist("p1", "قنواتي", "xtream", host = "http://panel.example.tv:8080", user = "mena", pass = "x"),
            SavedPlaylist("p2", "M3U الاحتياطية", "m3u", url = "https://example.com/list.m3u")
        )
        rule.setContent {
            LaunchedEffect(Unit) { Navy.apply(Themes.ocean) }
            Box(Modifier.fillMaxSize().background(navyBackground())) {
                PlaylistsScreen(
                    playlists = saved,
                    activeId = "p1",
                    busyId = null,
                    message = "p1" to "تمام  ·  920 قناة",
                    onTest = {},
                    onActivate = {},
                    onToggle = { _, _ -> },
                    onDelete = {},
                    onSave = {},
                    onClose = {}
                )
            }
        }
        repeat(8) { rule.waitForIdle(); Thread.sleep(40) }
        rule.waitForIdle()
        Thread.sleep(900)
        val view: View = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        FileOutputStream(File(shots, "playlists.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
