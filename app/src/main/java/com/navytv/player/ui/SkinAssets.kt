package com.navytv.player.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.navytv.player.R

/** Image assets taken from the Thamer Navy Blue skin package. */
object Skin {
    val PANEL = R.drawable.skin_panel
    val ROW_SEL = R.drawable.skin_row_sel
    val BAR = R.drawable.skin_bar
    val CHIP = R.drawable.skin_chip
    val DOT = R.drawable.skin_dot
    val GOLD = R.drawable.skin_golddot
}

@Composable
fun SkinImage(@DrawableRes res: Int, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(res),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = modifier
    )
}

/** The skin's own weather icons, chosen from the WMO code. */
fun weatherDrawable(code: Int): Int = when (code) {
    0 -> R.drawable.skin_w_sun
    1, 2 -> R.drawable.skin_w_cloudsun
    3 -> R.drawable.skin_w_cloud
    45, 48 -> R.drawable.skin_w_fog
    in 51..57 -> R.drawable.skin_w_drizzle
    in 61..67 -> R.drawable.skin_w_rain
    in 71..77 -> R.drawable.skin_w_snow
    in 80..82 -> R.drawable.skin_w_rain
    85, 86 -> R.drawable.skin_w_snow
    in 95..99 -> R.drawable.skin_w_storm
    else -> R.drawable.skin_w_cloud
}
