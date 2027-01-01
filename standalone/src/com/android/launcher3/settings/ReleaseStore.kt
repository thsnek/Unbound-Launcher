package com.android.launcher3.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.CancellationException

class UpdateFiles : FileProvider()
class UpdateCleanup : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED)
            File(context.cacheDir,"updates").deleteRecursively()
    }
}

internal data class Release(val version: String, val code: Long, val bytes: Long,
                            val url: String, val digest: String, val notes: String)

internal const val REPO = "thsnek/Unbound-Launcher"
internal val ALLOWED_DOWNLOAD_PREFIXES = listOf(
    "https://github.com/$REPO/releases/download/",
    "https://github.com/thsnek/android_packages_apps_Trebuchet/releases/download/"
)

// Public release contract: one universal APK, version and Android versionCode in its name.
// A future build can append -minNN before the extension to raise the SDK floor.
internal fun latest(data: JSONArray, sdk: Int): Release? {
    val pattern = Regex("""Unbound-([0-9]+\.[0-9]+\.[0-9]+)-([0-9]+)(?:-min([0-9]+))?\.apk""")
    var best: Release? = null
    for (i in 0 until data.length()) {
        val r = data.getJSONObject(i)
        if (r.optBoolean("draft")) continue
        val tag = r.optString("tag_name")
        if (tag.startsWith("core-")) continue
        val assets = r.getJSONArray("assets")
        for (j in 0 until assets.length()) {
            val asset = assets.getJSONObject(j)
            val name = asset.optString("name")
            val (version,number,min) = pattern.matchEntire(name)?.destructured ?: continue
            val code = number.toLongOrNull() ?: continue
            if (code <= (best?.code ?: 0L) || (min.ifEmpty { "31" }.toIntOrNull() ?: continue) > sdk) continue
            val url = asset.optString("browser_download_url")
            val digest = asset.optString("digest")
            val bytes = asset.optLong("size")
            if (asset.optString("state") != "uploaded" || bytes <= 0 ||
                ALLOWED_DOWNLOAD_PREFIXES.none { url.startsWith(it) } ||
                !url.endsWith("/$name") || !digest.matches(Regex("sha256:[a-f0-9]{64}"))) continue
            best = Release(version,code,bytes,url,digest.substringAfter(':'),r.optString("body").orEmpty())
        }
    }
    return best
}

internal class ReleaseStore(private val app: Context) {
    private val dir = File(app.cacheDir,"updates")
    val apk = File(dir,"Unbound.apk")
    private val part = File(dir,"download.part")
    private val pm = app.packageManager
    private val current = pm.getPackageInfo(app.packageName,PackageManager.GET_SIGNING_CERTIFICATES)
    val version = current.versionName
    val code = current.longVersionCode
    @Volatile private var aborted = false
    fun cancel() { aborted = true }
    private fun ensureActive() {
        if (aborted || Thread.currentThread().isInterrupted) throw CancellationException()
    }

    private fun <T> read(url: String, block: (java.io.InputStream) -> T): T {
        ensureActive()
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 12000
            connection.readTimeout = 15000
            connection.setRequestProperty("User-Agent","Unbound/$version")
            connection.useCaches = false
            if (connection.responseCode != 200) throw IOException("GitHub returned HTTP ${connection.responseCode}")
            return connection.inputStream.use(block)
        } finally { connection.disconnect() }
    }

    fun check(): Release? {
        part.delete()
        var page = 1
        var best: Release? = null
        do {
            val items = read("https://api.github.com/repos/$REPO/releases?per_page=30&page=$page") {
                JSONArray(it.bufferedReader().readText())
            }
            val release = latest(items,Build.VERSION.SDK_INT)
            if (release != null && release.code > (best?.code ?: 0L)) best = release
            page++
        } while (items.length() == 30)
        if (best == null || best.code <= code || apk.length() != best.bytes) apk.delete()
        return best
    }

    fun download(r: Release, progress: (Long) -> Unit) {
        if (apk.exists() && runCatching { verify(apk,r) }.isSuccess) return
        ensureActive()
        apk.delete()
        dir.mkdirs()
        if (dir.usableSpace < r.bytes + 4194304L) throw IOException("Free storage space and retry")
        try {
            read(r.url) { input ->
                part.outputStream().use { out ->
                    val buffer = ByteArray(65536)
                    var size = 0L
                    var next = 0L
                    while (true) {
                        ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        size += count
                        if (size > r.bytes) throw IOException("Unexpected download size")
                        out.write(buffer,0,count)
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (now >= next || size == r.bytes) {
                            progress(size)
                            next = now + 150
                        }
                    }
                }
            }
            verify(part,r)
            ensureActive()
            if (!part.renameTo(apk)) throw IOException("Could not save update")
        } finally { part.delete() }
    }

    fun verify(file: File, r: Release) {
        val sha = MessageDigest.getInstance("SHA-256")
        file.inputStream().use {
            val buffer = ByteArray(65536)
            while (true) {
                ensureActive()
                val count = it.read(buffer)
                if (count < 0) break
                sha.update(buffer,0,count)
            }
        }
        if (file.length() != r.bytes || sha.digest().joinToString("") { "%02x".format(it) } != r.digest)
            throw IOException("APK integrity check failed")
        val info = pm.getPackageArchiveInfo(file.path,PackageManager.GET_SIGNING_CERTIFICATES)
        val signers = current.signingInfo?.apkContentsSigners?.toSet()
        if (info == null || info.packageName != app.packageName || info.longVersionCode != r.code ||
            info.versionName != r.version || r.code <= code ||
            (info.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE) > Build.VERSION.SDK_INT ||
            signers.isNullOrEmpty() || signers != info.signingInfo?.apkContentsSigners?.toSet())
            throw IOException("Incompatible APK or unexpected signing certificate")
    }
}
