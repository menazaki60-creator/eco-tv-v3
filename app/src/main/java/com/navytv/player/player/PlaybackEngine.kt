package com.navytv.player.player

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import com.navytv.player.data.Channel

/**
 * The one and only player instance. Preview and fullscreen share it, and it is
 * released whenever the app leaves the foreground, because the line allows a
 * single connection.
 */
object PlaybackEngine {

    private var engine: ExoPlayer? = null

    fun peek(): ExoPlayer? = engine

    fun get(context: Context): ExoPlayer {
        engine?.let { return it }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(2000, 12000, 800, 1500)
            .build()
        val player = ExoPlayer.Builder(context.applicationContext)
            .setLoadControl(loadControl)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(30_000)
            .build()
        engine = player
        return player
    }

    fun play(context: Context, channel: Channel) {
        val player = get(context)
        // Strictly one connection at a time: close the previous stream before opening the next.
        player.stop()
        player.clearMediaItems()
        player.setMediaItem(MediaItem.Builder().setMediaId(channel.key).setUri(channel.url).build())
        player.prepare()
        player.playWhenReady = true
    }

    fun stop() {
        engine?.let { player ->
            player.stop()
            player.clearMediaItems()
        }
    }

    fun release() {
        engine?.let { player ->
            runCatching { player.stop() }
            runCatching { player.clearMediaItems() }
            runCatching { player.release() }
        }
        engine = null
    }

    fun isPlaying(): Boolean = engine?.isPlaying == true
}
