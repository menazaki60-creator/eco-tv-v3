package com.navytv.player

import com.navytv.player.data.Channel
import com.navytv.player.data.LogoResolver
import com.navytv.player.data.NameClean
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class NamesAndLogosTest {

    @Test
    fun names() {
        val out = StringBuilder()
        val cases = listOf(
            "NM: beIN SPORTS 1 hevc" to "beIN Sports 1",
            "F: ALKASS 3 HD" to "Alkass 3",
            "Al Jadeed (1080p)" to "Al Jadeed",
            "MBC 1" to "MBC 1",
            "Al-Manar (576p) [Not 24/7]" to "Al-Manar",
            "LBC International" to "LBC International",
            "AR: AL ARABIYA HD" to "Al Arabiya"
        )
        for ((raw, want) in cases) {
            val got = NameClean.display(raw)
            out.append(if (got == want) "ok   " else "FAIL ").append(raw).append("  ->  ").append(got).append("   (want ").append(want).append(")\n")
        }

        val ctx = RuntimeEnvironment.getApplication()
        LogoResolver.warm(ctx)
        var waited = 0
        while (LogoResolver.version.value == 0 && waited < 20000) {
            Thread.sleep(200); waited += 200
        }
        out.append("index loaded in ${waited}ms\n")
        val samples = listOf(
            "NM: beIN SPORTS 1 hevc" to "رياضة | SPORTS",
            "F: ALKASS 3 HD" to "قطر | QATAR",
            "Al Jadeed (1080p)" to "لبنان | LEBANON",
            "Al-Manar (576p)" to "لبنان | LEBANON",
            "LBC International" to "لبنان | LEBANON",
            "Future TV" to "لبنان | LEBANON",
            "MBC 1" to "السعودية | SAUDI",
            "Al Mayadeen TV" to "لبنان | LEBANON",
            "Aghani Aghani TV" to "لبنان | LEBANON",
            "Al Ittihad TV" to "لبنان | LEBANON"
        )
        for ((name, group) in samples) {
            val ch = Channel("k", name, "", null, group, 1, null, null)
            out.append("logo  ").append(NameClean.display(name)).append("  ->  ")
                .append(LogoResolver.logo(name, com.navytv.player.data.ChannelMeta.iso(ch)) ?: "—").append("\n")
        }
        File("build/screenshots/names.txt").writeText(out.toString())
    }
}
