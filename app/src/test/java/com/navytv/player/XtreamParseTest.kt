package com.navytv.player

import com.navytv.player.data.Xtream
import com.navytv.player.data.XtreamParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Offline checks of the panel parsing. No network, no real login. */
@RunWith(RobolectricTestRunner::class)
class XtreamParseTest {

    private val cats = """
        [{"category_id":"12","category_name":"Lebanon","parent_id":0},
         {"category_id":"7","category_name":"Sports","parent_id":0}]
    """.trimIndent()

    private val streams = """
        [{"num":3,"name":"LBC HD","stream_type":"live","stream_id":9101,
          "stream_icon":"http://img/lbc.png","epg_channel_id":"lbc.tv","category_id":"12"},
         {"num":1,"name":"MBC 2","stream_type":"live","stream_id":9102,
          "stream_icon":"","epg_channel_id":"","category_id":"7"},
         {"num":2,"name":"Al Jadeed","stream_type":"live","stream_id":9103,
          "stream_icon":"http://img/aj.png","epg_channel_id":"aj.tv","category_id":"12"}]
    """.trimIndent()

    @Test
    fun liveListIsGroupedAndLinked() {
        val xt = Xtream("ninja.example:8080", "user1", "pa ss")
        val pl = XtreamParser.liveChannels(streams, cats, xt)

        assertEquals(3, pl.channels.size)
        assertEquals(listOf("Lebanon", "Sports"), pl.groups)

        val lbc = pl.channels.first { it.name == "LBC HD" }
        assertEquals("Lebanon", lbc.group)
        assertEquals("xt:9101", lbc.key)
        assertEquals("http://ninja.example:8080/live/user1/pa+ss/9101.m3u8", lbc.url)
        assertEquals("lbc.tv", lbc.tvgId)
        assertEquals("http://img/lbc.png", lbc.logo)

        val mbc = pl.channels.first { it.name == "MBC 2" }
        assertNull(mbc.logo)
        assertNull(mbc.tvgId)

        // grouped order, then the panel's own numbering inside a group
        val lebanon = pl.channels.filter { it.group == "Lebanon" }.map { it.name }
        assertEquals(listOf("Al Jadeed", "LBC HD"), lebanon)
    }

    @Test
    fun pastedPanelLinkKeepsOnlyTheHost() {
        assertEquals("http://example.tv", Xtream.normalize("http://example.tv/player_api.php?username=a&password=b"))
        assertEquals("http://example.tv", Xtream.normalize("example.tv"))
        assertEquals("https://x.tv:8443", Xtream.normalize("https://x.tv:8443/get.php?username=u"))
    }

    @Test
    fun loginIsChecked() {
        assertTrue(XtreamParser.accepted("""{"user_info":{"auth":1,"status":"Active"}}"""))
        assertTrue(!XtreamParser.accepted("""{"user_info":{"auth":0}}"""))
        assertTrue(XtreamParser.accepted("not json at all"))
    }

    @Test
    fun cacheRoundTrip() {
        val xt = Xtream("host.tv", "u", "p")
        val pl = XtreamParser.liveChannels(streams, cats, xt)
        val again = XtreamParser.decode(XtreamParser.encode(pl, xt), xt)!!
        assertEquals(pl.channels.size, again.channels.size)
        assertEquals(pl.channels.map { it.key }, again.channels.map { it.key })
        assertEquals(pl.channels.map { it.url }, again.channels.map { it.url })
        assertEquals(pl.groups, again.groups)
    }
}
