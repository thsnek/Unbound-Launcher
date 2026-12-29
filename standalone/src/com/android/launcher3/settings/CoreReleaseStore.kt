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
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            File(context.cacheDir, "updates").deleteRecursively()
        }
    }
}

internal data class CoreRelease(
    val tag: String,
    val version: String,
    val code: Long,
    val bytes: Long,
    val url: String,
    val digest: String,
    val notes: String,
)

internal const val CORE_REPO = "thsnek/Unbound-Launcher"
private val ALLOWED_DOWNLOAD_PREFIXES = listOf(
    "https://github.com/thsnek/Unbound-Launcher/releases/download/",
    "https://github.com/thsnek/android_packages_apps_Trebuchet/releases/download/",
)

// Core release contract:
// - Release tag must start with "core-v" (e.g. "core-v0.1.0", "core-v0.1.1-beta1").
// - Universal APK asset named "Unbound-Core-<major>.<minor>.<patch>-<versionCode>[-min<sdk>].apk".
// Regular Unbound releases use "v<version>" tags and "Unbound-<version>-<code>.apk" assets, so
// neither edition's updater can ever detect or offer the other edition's builds.
internal val CORE_TAG_PATTERN = Regex("""core-v[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z.-]+)?""")
internal val CORE_APK_PATTERN = Regex("""Unbound-Core-([0-9]+\.[0-9]+\.[0-9]+)-([0-9]+)(?:-min([0-9]+))?\.apk""")

internal fun latestCoreRelease(data: JSONArray, sdk: Int): CoreRelease? {
    var best: CoreRelease? = null
    for (i in 0 until data.length()) {
        val r = data.getJSONObject(i)
        if (r.optBoolean("draft")) continue
        val tag = r.optString("tag_name")
        if (!CORE_TAG_PATTERN.matches(tag)) continue
        val assets = r.optJSONArray("assets") ?: continue
        for (j in 0 until assets.length()) {
            val asset = assets.getJSONObject(j)
            val name = asset.optString("name")
            val match = CORE_APK_PATTERN.matchEntire(name) ?: continue
            val (version, number, min) = match.destructured
            val code = number.toLongOrNull() ?: continue
            val minSdk = min.ifEmpty { "31" }.toIntOrNull() ?: continue
            if (code <= (best?.code ?: 0L) || minSdk > sdk) continue
            val url = asset.optString("browser_download_url")
            val digest = asset.optString("digest")
            val bytes = asset.optLong("size")
            val validHost = ALLOWED_DOWNLOAD_PREFIXES.any { url.startsWith(it) }
            if (asset.optString("state") != "uploaded" ||
                bytes <= 0 ||
                !validHost ||
                !url.endsWith("/$name") ||
                !digest.matches(Regex("sha256:[a-f0-9]{64}"))
            ) {
                continue
            }
            best = CoreRelease(
                tag = tag,
                version = version,
                code = code,
                bytes = bytes,
                url = url,
                digest = digest.substringAfter(':'),
                notes = r.optString("body").orEmpty(),
            )
        }
    }
    return best
}

internal class CoreReleaseStore(private val app: Context) {
    private val dir = File(app.cacheDir, "updates")
    val apk = File(dir, "Unbound-Core.apk")
    private val part = File(dir, "download.part")
    private val pm = app.packageManager
    private val current = pm.getPackageInfo(app.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
    val version: String = current.versionName.orEmpty()
    val code: Long = current.longVersionCode

    @Volatile
    private var aborted = false

    fun cancel() {
        aborted = true
    }

    private fun ensureActive() {
        if (aborted || Thread.currentThread().isInterrupted) throw CancellationException()
    }

    private fun <T> read(url: String, block: (java.io.InputStream) -> T): T {
        ensureActive()
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 12000
            connection.readTimeout = 15000
            connection.setRequestProperty("User-Agent", "UnboundCore/$version")
            connection.useCaches = false
            if (connection.responseCode != 200) {
                throw IOException("GitHub returned HTTP ${connection.responseCode}")
            }
            return connection.inputStream.use(block)
        } finally {
            connection.disconnect()
        }
    }

    fun check(): CoreRelease? {
        part.delete()
        var page = 1
        var best: CoreRelease? = null
        do {
            val items = read("https://api.github.com/repos/$CORE_REPO/releases?per_page=30&page=$page") {
                JSONArray(it.bufferedReader().readText())
            }
            val release = latestCoreRelease(items, Build.VERSION.SDK_INT)
            if (release != null && release.code > (best?.code ?: 0L)) {
                best = release
            }
            page++
        } while (items.length() == 30)
        if (best == null || best.code <= code || apk.length() != best.bytes) {
            apk.delete()
        }
        return best
    }

    fun download(r: CoreRelease, progress: (Long) -> Unit) {
        if (apk.exists() && runCatching { verify(apk, r) }.isSuccess) return
        ensureActive()
        apk.delete()
        dir.mkdirs()
        if (dir.usableSpace < r.bytes + 4194304L) {
            throw IOException("Free storage space and retry")
        }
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
                        out.write(buffer, 0, count)
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (now >= next || size == r.bytes) {
                            progress(size)
                            next = now + 150
                        }
                    }
                }
            }
            verify(part, r)
            ensureActive()
            if (!part.renameTo(apk)) throw IOException("Could not save update")
        } finally {
            part.delete()
        }
    }

    fun verify(file: File, r: CoreRelease) {
        val sha = MessageDigest.getInstance("SHA-256")
        file.inputStream().use {
            val buffer = ByteArray(65536)
            while (true) {
                ensureActive()
                val count = it.read(buffer)
                if (count < 0) break
                sha.update(buffer, 0, count)
            }
        }
        if (file.length() != r.bytes ||
            sha.digest().joinToString("") { "%02x".format(it) } != r.digest
        ) {
            throw IOException("APK integrity check failed")
        }
        val info = pm.getPackageArchiveInfo(file.path, PackageManager.GET_SIGNING_CERTIFICATES)
        val signers = current.signingInfo?.apkContentsSigners?.toSet()
        if (info == null ||
            info.packageName != app.packageName ||
            info.longVersionCode != r.code ||
            info.versionName != r.version ||
            r.code <= code ||
            (info.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE) > Build.VERSION.SDK_INT ||
            signers.isNullOrEmpty() ||
            signers != info.signingInfo?.apkContentsSigners?.toSet()
        ) {
            throw IOException("Incompatible APK or unexpected signing certificate")
        }
    }
}
