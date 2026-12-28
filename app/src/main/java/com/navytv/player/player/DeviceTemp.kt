package com.navytv.player.player

import java.io.File

/** Reads a thermal zone when the box exposes one. Returns null when it does not. */
object DeviceTemp {

    private val ZONES = listOf(
        "/sys/class/thermal/thermal_zone0/temp",
        "/sys/class/thermal/thermal_zone1/temp",
        "/sys/class/thermal/thermal_zone2/temp"
    )

    fun celsius(): Float? {
        for (path in ZONES) {
            try {
                val file = File(path)
                if (!file.canRead()) continue
                val raw = file.readText().trim().toFloatOrNull() ?: continue
                if (raw <= 0f) continue
                val value = if (raw > 1000f) raw / 1000f else raw
                if (value in 5f..120f) return value
            } catch (_: Throwable) {
            }
        }
        return null
    }
}
