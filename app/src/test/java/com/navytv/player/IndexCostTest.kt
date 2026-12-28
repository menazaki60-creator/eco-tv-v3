package com.navytv.player

import com.navytv.player.data.Channel
import com.navytv.player.data.LogoResolver
import com.navytv.player.data.Memo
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
class IndexCostTest {

    private fun used(): Long {
        val rt = Runtime.getRuntime()
        return (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
    }

    @Test
    fun cost() {
        val out = StringBuilder()
        val before = used()
        val t = System.nanoTime()
        LogoResolver.warm(RuntimeEnvironment.getApplication())
        var waited = 0
        while (LogoResolver.version.value == 0 && waited < 15000) { Thread.sleep(50); waited += 50 }
        val after = used()
        out.append("index load: ${waited}ms, heap ${before}MB -> ${after}MB (delta ${after - before}MB)\n")

        val list = (0 until 920).map {
            Channel("k$it", "NM: AL JADEED $it HD", "", null, "لبنان | LEBANON", it + 1, null, null)
        }
        val t2 = System.nanoTime()
        Memo.warm(list)
        out.append("memo warm 920 channels: ${(System.nanoTime() - t2) / 1_000_000}ms, heap ${used()}MB\n")

        val t3 = System.nanoTime()
        repeat(2000) { Memo.label("NM: AL JADEED 5 HD"); Memo.logo(list[5]) }
        out.append("2000 cached row lookups: ${(System.nanoTime() - t3) / 1_000_000}ms\n")
        out.append("bundled names=${LogoResolver.bundledCount()}\n")
        File("build/screenshots/index-cost.txt").writeText(out.toString())
    }
}
