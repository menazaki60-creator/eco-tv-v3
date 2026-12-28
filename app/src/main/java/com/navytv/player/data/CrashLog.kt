package com.navytv.player.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A small log of what went wrong on the TV: a crash, or the main thread standing still for longer
 * than a few seconds (which is what a hang looks like from the sofa). It is a plain text file in
 * the app's own folder, capped in size, and it can be read and copied from Settings → سجل الأعطال
 * so he can send it. Nothing about his playlist, his login or his channels is written here.
 */
object CrashLog {

    private const val MAX_BYTES = 96 * 1024
    private const val BLOCK_MS = 6_000L

    private var file: File? = null
    private val stamp = SimpleDateFormat("dd/MM HH:mm:ss", Locale.US)

    fun install(context: Context) {
        if (file != null) return
        val f = File(context.filesDir, "crash.log")
        file = f
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { append("CRASH ${thread.name}: ${error.javaClass.simpleName}: ${error.message}\n" + stack(error)) }
            previous?.uncaughtException(thread, error)
        }
        watchdog()
    }

    /** the main thread beats every two seconds; a long silence is written down with its stack */
    private fun watchdog() {
        val main = Looper.getMainLooper()
        var lastBeat = System.currentTimeMillis()
        var reported = false
        Thread({
            while (true) {
                val sent = System.currentTimeMillis()
                Handler(main).post {
                    lastBeat = System.currentTimeMillis()
                    reported = false
                }
                try {
                    Thread.sleep(2_000)
                } catch (_: InterruptedException) {
                    return@Thread
                }
                val late = System.currentTimeMillis() - lastBeat
                if (late > BLOCK_MS && !reported && System.currentTimeMillis() - sent > BLOCK_MS) {
                    reported = true
                    val mainThread = main.thread
                    val trace = mainThread.stackTrace.take(12).joinToString("\n") { "    at $it" }
                    append("HANG ${late / 1000}s on the main thread\n$trace\n")
                }
            }
        }, "crash-log-watchdog").apply { isDaemon = true }.start()
    }

    private fun stack(error: Throwable): String =
        error.stackTrace.take(14).joinToString("\n") { "    at $it" }

    @Synchronized
    private fun append(text: String) {
        val f = file ?: return
        runCatching {
            if (f.exists() && f.length() > MAX_BYTES) {
                val kept = f.readLines().takeLast(200)
                f.writeText(kept.joinToString("\n"))
            }
            f.appendText("${stamp.format(Date())}  $text\n")
        }
    }

    /** called by the app itself when it catches something instead of dying */
    fun note(what: String) = append(what)

    fun read(): String {
        val f = file ?: return ""
        return runCatching { f.readText().trim() }.getOrDefault("")
    }

    fun clear() {
        val f = file ?: return
        runCatching { f.writeText("") }
    }
}
