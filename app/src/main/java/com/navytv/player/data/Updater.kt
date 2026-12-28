package com.navytv.player.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * In-app update from a manifest the app owns. The check is one small request in the background and
 * a failed check is silent: a TV with no internet must still open and play.
 *
 * The manifest lives in his own Google Drive and is updated in place, so its URL never changes:
 *   { "versionCode": 26, "versionName": "1.10.0", "notes": "...", "size": 50528034,
 *     "sha256": "…", "parts": [ { "id": "<drive file id>", "size": 16000000 }, … ] }
 * Drive serves large binaries behind a "can't scan for viruses" page, so every download follows
 * that page once with its confirm token. Parts are joined and the whole file is checked against
 * the sha256 before anything is offered to the installer.
 */
object Updater {

    /** the repository the app's issue reports point at */
    const val OWNER = "menazaki60-creator"
    const val REPO = "eco-tv"

    /** the manifest file in his Drive; the id is stable because the file is updated, not replaced */
    const val MANIFEST_ID = "1RZOe39e6NuvvfRUAOxwnXRC-aOMX_XxR"
    private const val DRIVE = "https://drive.usercontent.google.com/download?id="

    /** where the last attempt stopped, and what came back instead of the file */
    @Volatile var lastStep: String? = null
    @Volatile var lastDetail: String? = null

    private fun firstLine(html: String): String =
        html.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }?.take(90) ?: "empty page"

    data class Release(
        val versionCode: Int,
        val version: String,
        val notes: String,
        val size: Long,
        val sha256: String,
        val parts: List<Pair<String, Long>>
    )

    /** true when [candidate] is newer than the version on the device */
    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").removePrefix("V")
            .split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val a = parts(candidate)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun readStream(
        conn: HttpURLConnection,
        onBytes: ((Long) -> Unit)? = null
    ): ByteArray {
        return conn.inputStream.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(32 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                out.write(buf, 0, n)
                total += n
                onBytes?.invoke(total)
            }
            out.toByteArray()
        }
    }

    /**
     * Drive answers a large binary with an HTML "can't scan this file" page that carries a confirm
     * token and a uuid. Read them and ask once more; a second HTML answer means a real failure.
     */
    private fun fetch(url: String, onBytes: ((Long) -> Unit)? = null): ByteArray {
        fun looksLikePage(b: ByteArray): Boolean {
            var i = 0
            while (i < b.size && (b[i] == ' '.code.toByte() || b[i] == '\n'.code.toByte() || b[i] == '\r'.code.toByte() || b[i] == '\t'.code.toByte())) i++
            return i < b.size && b[i] == '<'.code.toByte()
        }
        var conn = URL(url).openConnection() as HttpURLConnection
        var body: ByteArray
        try {
            conn.connectTimeout = 15000
            conn.readTimeout = 60000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "EcoTV")
            val code = runCatching { conn.responseCode }.getOrDefault(0)
            if (code !in 200..299) error("HTTP $code")
            body = readStream(conn, onBytes)
        } finally {
            runCatching { conn.disconnect() }
        }
        if (looksLikePage(body)) {
            val html = String(body, Charsets.UTF_8)
            val uuid = Regex("uuid=([0-9a-fA-F-]{8,})").find(html)?.groupValues?.get(1)
                ?: Regex("name=\"uuid\" value=\"([^\"]+)\"").find(html)?.groupValues?.get(1)
            val confirm = Regex("name=\"confirm\" value=\"([^\"]*)\"").find(html)?.groupValues?.get(1) ?: "t"
            val next = if (uuid != null) "$url&confirm=$confirm&uuid=$uuid" else "$url&confirm=$confirm"
            conn = URL(next).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15000
                conn.readTimeout = 60000
                conn.instanceFollowRedirects = true
                conn.setRequestProperty("User-Agent", "EcoTV")
                val code2 = runCatching { conn.responseCode }.getOrDefault(0)
                if (code2 !in 200..299) error("HTTP $code2")
                body = readStream(conn, onBytes)
            } finally {
                runCatching { conn.disconnect() }
            }
            if (looksLikePage(body)) error("page: " + firstLine(String(body, Charsets.UTF_8)))
        }
        return body
    }

    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        runCatching {
            lastStep = "manifest"; lastDetail = null
            val o = JSONObject(String(fetch(DRIVE + MANIFEST_ID + "&export=download"), Charsets.UTF_8))
            val partsArray = o.optJSONArray("parts") ?: return@runCatching null
            val ids = ArrayList<Pair<String, Long>>()
            for (i in 0 until partsArray.length()) {
                val o2 = partsArray.optJSONObject(i) ?: continue
                val id = o2.optString("id")
                if (id.isNotBlank()) ids.add(id to o2.optLong("size", 0L))
            }
            if (ids.isEmpty()) return@runCatching null
            Release(
                versionCode = o.optInt("versionCode", 0),
                version = o.optString("versionName"),
                notes = o.optString("notes"),
                size = o.optLong("size", 0),
                sha256 = o.optString("sha256"),
                parts = ids
            )
        }.getOrNull()
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Downloads every part to the app's own cacheDir, joins them, and only returns a file whose
     * sha256 matches the manifest. Any failure deletes everything it wrote, so a half download is
     * never left behind and never offered to the installer.
     */
    suspend fun download(
        release: Release,
        cacheDir: File = File(System.getProperty("java.io.tmpdir") ?: "/tmp"),
        onProgress: (Int) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val dir = File(cacheDir, "eco-update")
        dir.deleteRecursively()
        dir.mkdirs()
        val written = ArrayList<File>()
        val expectedTotal = release.size.takeIf { it > 0L }
            ?: release.parts.sumOf { it.second }.takeIf { it > 0L }
            ?: 0L
        var downloadedBefore = 0L
        try {
            release.parts.forEachIndexed { index, part ->
                lastStep = "part ${index + 1}/${release.parts.size}"; lastDetail = null
                val partFile = File(dir, "part%02d".format(index))
                var lastPct = -1
                val bytes = fetch(DRIVE + part.first + "&export=download") { partBytes ->
                    val pct = if (expectedTotal > 0L) {
                        (((downloadedBefore + partBytes) * 90L) / expectedTotal).toInt().coerceIn(0, 90)
                    } else {
                        ((index * 90) / release.parts.size).coerceIn(0, 90)
                    }
                    if (pct != lastPct) {
                        lastPct = pct
                        onProgress(pct)
                    }
                }
                if (part.second > 0 && bytes.size.toLong() != part.second)
                    error("bytes ${bytes.size} expected ${part.second}")
                partFile.writeBytes(bytes)
                written.add(partFile)
                downloadedBefore += bytes.size.toLong()
                onProgress((((index + 1) * 90) / release.parts.size).coerceIn(0, 90))
            }
            val apk = File(dir, "eco-${release.version}.apk")
            apk.outputStream().use { out ->
                written.forEach { part -> part.inputStream().use { it.copyTo(out, 64 * 1024) } }
            }
            if (release.sha256.isNotBlank()) {
                val digest = sha256(apk)
                if (!digest.equals(release.sha256, ignoreCase = true)) {
                    lastStep = "hash"
                    lastDetail = "got ${digest.take(12)} expected ${release.sha256.take(12)}"
                    dir.deleteRecursively()
                    return@withContext null
                }
            }
            written.forEach { runCatching { it.delete() } }
            onProgress(100)
            apk
        } catch (t: Throwable) {
            lastDetail = (t.message ?: t.javaClass.simpleName).take(120)
            runCatching { dir.deleteRecursively() }
            null
        }
    }

    /**
     * Hands the downloaded apk to the system installer through a session, so Android shows its one
     * confirmation and installs the update itself. Falls back to the plain view intent when the
     * session cannot be opened.
     */
    fun install(context: Context, apk: File) {
        val ok = runCatching {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = installer.createSession(params)
            val callback = PendingIntent.getBroadcast(
                context,
                sessionId,
                Intent("com.navytv.player.INSTALL_RESULT").setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            installer.openSession(sessionId).use { session ->
                session.openWrite("base.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out, 64 * 1024) }
                    session.fsync(out)
                }
                session.commit(callback.intentSender)
            }
            true
        }.getOrDefault(false)
        if (ok) return
        runCatching {
            val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".updates", apk)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
