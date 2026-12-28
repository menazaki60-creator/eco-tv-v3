package com.navytv.player.data

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/** Small HTTP helper. Error messages never include the URL: it can carry credentials. */
object Http {

    private const val UA =
        "Mozilla/5.0 (Linux; Android 11; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36 EcoTV/1.4"

    fun open(url: String, timeoutMs: Int = 30000): InputStream {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", "*/*")
            setRequestProperty("Accept-Encoding", "gzip")
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            conn.disconnect()
            throw IOException("HTTP $code from ${hostOf(url)}")
        }
        val raw = conn.inputStream
        val gz = conn.contentEncoding?.contains("gzip", ignoreCase = true) == true
        return if (gz) GZIPInputStream(raw) else raw
    }

    fun fetchText(url: String): String {
        open(url).use { input ->
            val bytes = readAll(input)
            val decoded = if (isGzip(bytes)) gunzip(bytes) else bytes
            return String(decoded, Charsets.UTF_8)
        }
    }

    fun download(url: String, target: File) {
        target.parentFile?.mkdirs()
        open(url).use { input ->
            val head = ByteArray(2)
            val buffered = java.io.BufferedInputStream(input, 64 * 1024)
            buffered.mark(2)
            val n = buffered.read(head, 0, 2)
            buffered.reset()
            val stream: InputStream =
                if (n == 2 && (head[0].toInt() and 0xff) == 0x1f && (head[1].toInt() and 0xff) == 0x8b) {
                    GZIPInputStream(buffered, 64 * 1024)
                } else buffered
            target.outputStream().use { out -> stream.copyTo(out, 64 * 1024) }
        }
    }

    fun isGzip(bytes: ByteArray): Boolean =
        bytes.size > 2 && (bytes[0].toInt() and 0xff) == 0x1f && (bytes[1].toInt() and 0xff) == 0x8b

    fun isGzip(file: File): Boolean {
        if (!file.exists() || file.length() < 2) return false
        return file.inputStream().use { input ->
            val b = ByteArray(2)
            input.read(b) == 2 && (b[0].toInt() and 0xff) == 0x1f && (b[1].toInt() and 0xff) == 0x8b
        }
    }

    private fun gunzip(bytes: ByteArray): ByteArray =
        GZIPInputStream(bytes.inputStream()).use { it.readBytes() }

    private fun readAll(input: InputStream): ByteArray = input.use { it.readBytes() }

    private fun hostOf(url: String): String = try {
        URL(url).host ?: "server"
    } catch (t: Throwable) {
        "server"
    }
}
