package com.navytv.player.data

import androidx.compose.runtime.mutableStateOf

/**
 * Two switches he owns: whether the playlist's machine names are tidied on screen, and whether
 * channels get logos at all. Both are on by default, both apply the moment they change - nothing
 * is re-imported, and the raw name stays on the channel for search and diagnostics.
 */
object DisplayOptions {
    val cleanNames = mutableStateOf(true)
    val autoLogos = mutableStateOf(true)
}
