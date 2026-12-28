package com.navytv.player

import com.navytv.player.data.GuideMatcher
import com.navytv.player.data.M3uParser
import com.navytv.player.data.XmltvParser
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Times the pieces that run before the first frame, on a playlist and guide of real size. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class StartupBenchTest {

    @Test
    fun bench() {
        val playlistFile = File("/tmp/bench/playlist.m3u")
        val guideFile = File("/tmp/bench/guide.xml")
        if (!playlistFile.exists() || !guideFile.exists()) return
        val out = StringBuilder()

        var t = System.nanoTime()
        val parsed = M3uParser.parse(playlistFile.readText())
        out.append("m3u parse = ${(System.nanoTime() - t) / 1_000_000} ms (${parsed.channels.size} channels)\n")

        t = System.nanoTime()
        val guide = guideFile.inputStream().use { XmltvParser.parse(it, System.currentTimeMillis()) }
        out.append("xmltv parse = ${(System.nanoTime() - t) / 1_000_000} ms (${guide.programmes.values.sumOf { it.size }} programmes)\n")

        t = System.nanoTime()
        val ids = HashMap<String, String?>()
        for (c in parsed.channels) ids[c.key] = GuideMatcher.match(c, guide, emptyMap())
        out.append("rematch = ${(System.nanoTime() - t) / 1_000_000} ms\n")

        val nowMs = System.currentTimeMillis()
        t = System.nanoTime()
        val nowMap = HashMap<String, Any>()
        val nextMap = HashMap<String, Any>()
        for (c in parsed.channels) {
            val id = ids[c.key] ?: continue
            guide.now(id, nowMs)?.let { nowMap[c.key] = it }
            guide.next(id, nowMs, 1).firstOrNull()?.let { nextMap[c.key] = it }
        }
        out.append("refresh loop = ${(System.nanoTime() - t) / 1_000_000} ms (now=${nowMap.size} next=${nextMap.size})\n")

        // what a warm launch does instead: read the compact caches
        val chFast = com.navytv.player.data.FastCache.encodeChannels(parsed)
        t = System.nanoTime()
        val p2 = com.navytv.player.data.FastCache.decodeChannels(chFast)
        out.append("channels.fast decode = ${(System.nanoTime() - t) / 1_000_000} ms (${p2?.channels?.size} channels, ${chFast.length / 1024} KB)\n")

        val gFast = com.navytv.player.data.FastCache.encodeGuide(guide)
        t = System.nanoTime()
        val g3 = com.navytv.player.data.FastCache.decodeGuide(gFast)!!
        out.append("guide.fast decode = ${(System.nanoTime() - t) / 1_000_000} ms (${g3?.programmes?.values?.sumOf { it.size }} programmes, ${gFast.length / 1024} KB)\n")

        t = System.nanoTime()
        val now2 = System.currentTimeMillis()
        val ids2 = HashMap<String, String?>()
        for (c in p2!!.channels) ids2[c.key] = com.navytv.player.data.GuideMatcher.match(c, g3!!, emptyMap())
        for (c in p2.channels) {
            val id = ids2[c.key] ?: continue
            g3.now(id, now2)
            g3.next(id, now2, 1)
        }
        out.append("warm rematch + refresh loop = ${(System.nanoTime() - t) / 1_000_000} ms\n")

        t = System.nanoTime()
        val gz = File("/tmp/bench/guide.xml.gz")
        java.util.zip.GZIPOutputStream(gz.outputStream()).use { z ->
            guideFile.inputStream().use { it.copyTo(z) }
        }
        out.append("gzip = ${(System.nanoTime() - t) / 1_000_000} ms (${gz.length() / 1024} KB)\n")

        t = System.nanoTime()
        val g2 = java.util.zip.GZIPInputStream(gz.inputStream()).use { XmltvParser.parse(it, System.currentTimeMillis()) }
        out.append("gzip xmltv parse = ${(System.nanoTime() - t) / 1_000_000} ms (${g2.programmes.values.sumOf { it.size }})\n")

        File("build/screenshots/bench.txt").writeText(out.toString())
    }
}
