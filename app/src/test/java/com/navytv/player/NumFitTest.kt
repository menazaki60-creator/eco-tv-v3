package com.navytv.player

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.navytv.player.ui.MainUi
import com.navytv.player.ui.Navy
import com.navytv.player.ui.Themes
import com.navytv.player.ui.TvOsd
import com.navytv.player.ui.TvOsdUiState
import com.navytv.player.ui.fmt
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Checks the channel number's auto-fit for 1 to 5 digits against the arch it has to sit in. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-xhdpi")
class NumFitTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val shots = File("build/screenshots").apply { mkdirs() }

    @Test
    fun numberFits() {
        val frame = BitmapFactory.decodeFile("/downloads/live-mbc2.png").asImageBitmap()
        var num by mutableStateOf(7)
        rule.setContent {
            LaunchedEffect(Unit) { Navy.apply(Themes.black) }
            Box(Modifier.fillMaxSize()) {
                Image(frame, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                TvOsd(
                    TvOsdUiState(
                        channelNumber = num,
                        channelName = "MBC 2",
                        badge = "FHD",
                        satTag = "UAE",
                        programmeTitle = "My Spy",
                        timeRange = "21:00 - 22:35",
                        remaining = "23 min left",
                        progress = 0.42f,
                        videoLine = "H.264  \u00b7  1920x1080p  \u00b7  25 fps",
                        audioLine = "AAC  \u00b7  2.0  \u00b7  48 kHz",
                        bitrate = "2.79 Mb/s",
                        bitrateFraction = 0.23f,
                        bufferText = "2.1 s",
                        bufferFraction = 0.52f,
                        uptimeText = "2h 14m",
                        nextLine = "NEXT  22:35  \u00b7  Al Hayba",
                        ipAddress = "172.20.148.84",
                        clock = "17:38",
                        cpuTempC = 48f,
                        location = "Tripoli",
                        weatherTempC = 18,
                        weatherCondition = "Partly cloudy",
                        weatherCode = 2,
                        chips = listOf("FHD", "H.264", "AAC")
                    ),
                    Modifier.align(Alignment.BottomCenter),
                    Navy.accent
                )
            }
        }
        for (v in listOf(7, 97, 115, 1184, 11840)) {
            num = v
            repeat(5) { rule.waitForIdle(); Thread.sleep(300) }
            rule.waitForIdle()
            val view = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            FileOutputStream(File(shots, "numfit-$v.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
