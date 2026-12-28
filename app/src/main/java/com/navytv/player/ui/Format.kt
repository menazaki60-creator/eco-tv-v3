package com.navytv.player.ui

/** Clock label for the guide and the OSD: HH:mm in the device locale's 24h form. */
fun fmt(ms: Long): String =
    java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(ms))
