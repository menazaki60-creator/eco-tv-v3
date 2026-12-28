package com.navytv.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * The design space the skin was measured in: 960 x 540 dp, which is a 1080p TV at 2 px per dp.
 * Every position in the app is a coordinate in that space, so the screen has to fill it exactly.
 *
 * A TV reports whatever density its firmware decides on, so the layout is pinned to this space
 * instead of trusting it: 1 dp is always screenWidth/960 px, the font scale is ignored, and the
 * same build then looks the same on a 720p box, a 1080p box and a 4K panel.
 */
const val TV_W_DP = 960f
const val TV_H_DP = 540f

@Composable
fun TvScale(content: @Composable () -> Unit) {
    val cfg = LocalConfiguration.current
    val base = LocalDensity.current
    val wPx = cfg.screenWidthDp * base.density
    val hPx = cfg.screenHeightDp * base.density
    val d = if (wPx > 0f && hPx > 0f) minOf(wPx / TV_W_DP, hPx / TV_H_DP) else base.density
    CompositionLocalProvider(LocalDensity provides Density(density = d, fontScale = 1f)) {
        content()
    }
}
