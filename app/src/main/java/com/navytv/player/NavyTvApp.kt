package com.navytv.player

import android.app.Application
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.navytv.player.data.CrashLog

/**
 * The image loader is capped here instead of left at its default: a TV box has little memory, and
 * the poster rows ask for dozens of images at once. The cache is a fixed size, images decode off
 * the main thread, and Coil drops a request the moment its row leaves the screen.
 */
class NavyTvApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
    }

    override fun newImageLoader(): ImageLoader {
        val memory = (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(48L * 1024 * 1024)
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizeBytes(memory.toInt())
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(96L * 1024 * 1024)
                    .build()
            }
            .bitmapConfig(Bitmap.Config.ARGB_8888)
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }
}
