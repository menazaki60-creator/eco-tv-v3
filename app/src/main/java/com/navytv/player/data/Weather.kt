package com.navytv.player.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Keyless weather from Open-Meteo. Cached for an hour; hidden when the fetch fails. */
object Weather {

    data class Now(val tempC: Int, val code: Int, val city: String)

    private val GEO = "https://geocoding-api.open-meteo.com/v1/search"
    private val FORECAST = "https://api.open-meteo.com/v1/forecast"

    fun cached(prefs: Prefs): Now? {
        val temp = prefs.weatherTemp ?: return null
        if (System.currentTimeMillis() - prefs.weatherTs > 3L * 3600_000L) return null
        return Now(temp, prefs.weatherCode, prefs.city)
    }

    suspend fun refresh(prefs: Prefs, force: Boolean = false): Now? = withContext(Dispatchers.IO) {
        val fresh = System.currentTimeMillis() - prefs.weatherTs < 3600_000L
        if (!force && fresh) return@withContext cached(prefs)
        val city = prefs.city.ifBlank { "Beirut" }
        try {
            var lat = prefs.lat
            var lon = prefs.lon
            if (lat == null || lon == null) {
                val geo = Http.fetchText("$GEO?name=" + java.net.URLEncoder.encode(city, "UTF-8") + "&count=1&language=en&format=json")
                val la = Regex("\"latitude\"\\s*:\\s*(-?[0-9.]+)").find(geo)?.groupValues?.get(1)?.toDoubleOrNull()
                val lo = Regex("\"longitude\"\\s*:\\s*(-?[0-9.]+)").find(geo)?.groupValues?.get(1)?.toDoubleOrNull()
                if (la == null || lo == null) return@withContext cached(prefs)
                lat = la
                lon = lo
                prefs.lat = la
                prefs.lon = lo
            }
            val body = Http.fetchText("$FORECAST?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto")
            val temp = Regex("\"temperature_2m\"\\s*:\\s*(-?[0-9.]+)").find(body)?.groupValues?.get(1)?.toDoubleOrNull()
            val code = Regex("\"weather_code\"\\s*:\\s*([0-9]+)").find(body)?.groupValues?.get(1)?.toIntOrNull()
            if (temp == null || code == null) return@withContext cached(prefs)
            val rounded = Math.round(temp).toInt()
            prefs.weatherTemp = rounded
            prefs.weatherCode = code
            prefs.weatherTs = System.currentTimeMillis()
            Now(rounded, code, city)
        } catch (t: Throwable) {
            cached(prefs)
        }
    }

    fun label(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        in 51..57 -> "Drizzle"
        in 61..67 -> "Rain"
        in 71..77 -> "Snow"
        in 80..82 -> "Showers"
        85, 86 -> "Snow showers"
        in 95..99 -> "Thunderstorm"
        else -> ""
    }
}
