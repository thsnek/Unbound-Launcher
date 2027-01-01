package com.android.launcher3

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.FontStyle
import android.graphics.fonts.SystemFonts
import android.util.LruCache
import androidx.compose.ui.text.font.Font as ComposeFont
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle as ComposeFontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID

/**
 * Unified font catalog & loader for Unbound:
 * - Roboto Flex as the default launcher-wide font
 * - 27 bundled offline Google Fonts in assets/fonts/
 * - Live Google Fonts API catalog (1,900+ fonts) with live per-row previews & one-tap .ttf download
 * - All OEM/ROM device fonts discovered via Android's SystemFonts API
 * - Custom .ttf / .otf file import and direct URL download
 */
object Fonts {
    const val DEFAULT_FONT_ID = "asset:fonts/roboto_flex.ttf"
    const val DEFAULT_FONT_NAME = "Roboto Flex"

    enum class Source {
        SYSTEM,
        BUNDLED,
        DOWNLOADED,
        GOOGLE_ONLINE,
        DEVICE,
        CUSTOM,
    }

    data class FontEntry(
        val id: String,
        val name: String,
        val category: String,
        val source: Source,
        val assetPath: String? = null,
        val filePath: String? = null,
        val popularity: Int = Int.MAX_VALUE,
    )

    val CATEGORIES = listOf("All", "Installed", "Sans Serif", "Serif", "Display", "Handwriting", "Monospace", "Device")

    val BUNDLED: List<FontEntry> = listOf(
        FontEntry(DEFAULT_FONT_ID, DEFAULT_FONT_NAME, "Sans Serif", Source.BUNDLED, assetPath = "fonts/roboto_flex.ttf", popularity = 0),
        FontEntry("asset:fonts/inter.ttf", "Inter", "Sans Serif", Source.BUNDLED, assetPath = "fonts/inter.ttf", popularity = 1),
        FontEntry("asset:fonts/poppins.ttf", "Poppins", "Sans Serif", Source.BUNDLED, assetPath = "fonts/poppins.ttf", popularity = 2),
        FontEntry("asset:fonts/plus_jakarta_sans.ttf", "Plus Jakarta Sans", "Sans Serif", Source.BUNDLED, assetPath = "fonts/plus_jakarta_sans.ttf", popularity = 3),
        FontEntry("asset:fonts/outfit.ttf", "Outfit", "Sans Serif", Source.BUNDLED, assetPath = "fonts/outfit.ttf", popularity = 4),
        FontEntry("asset:fonts/dm_sans.ttf", "DM Sans", "Sans Serif", Source.BUNDLED, assetPath = "fonts/dm_sans.ttf", popularity = 5),
        FontEntry("asset:fonts/montserrat.ttf", "Montserrat", "Sans Serif", Source.BUNDLED, assetPath = "fonts/montserrat.ttf", popularity = 6),
        FontEntry("asset:fonts/nunito.ttf", "Nunito", "Sans Serif", Source.BUNDLED, assetPath = "fonts/nunito.ttf", popularity = 7),
        FontEntry("asset:fonts/rubik.ttf", "Rubik", "Sans Serif", Source.BUNDLED, assetPath = "fonts/rubik.ttf", popularity = 8),
        FontEntry("asset:fonts/manrope.ttf", "Manrope", "Sans Serif", Source.BUNDLED, assetPath = "fonts/manrope.ttf", popularity = 9),
        FontEntry("asset:fonts/space_grotesk.ttf", "Space Grotesk", "Sans Serif", Source.BUNDLED, assetPath = "fonts/space_grotesk.ttf", popularity = 10),
        FontEntry("asset:fonts/lexend.ttf", "Lexend", "Sans Serif", Source.BUNDLED, assetPath = "fonts/lexend.ttf", popularity = 11),
        FontEntry("asset:fonts/urbanist.ttf", "Urbanist", "Sans Serif", Source.BUNDLED, assetPath = "fonts/urbanist.ttf", popularity = 12),
        FontEntry("asset:fonts/raleway.ttf", "Raleway", "Sans Serif", Source.BUNDLED, assetPath = "fonts/raleway.ttf", popularity = 13),
        FontEntry("asset:fonts/work_sans.ttf", "Work Sans", "Sans Serif", Source.BUNDLED, assetPath = "fonts/work_sans.ttf", popularity = 14),
        FontEntry("asset:fonts/fredoka.ttf", "Fredoka", "Display", Source.BUNDLED, assetPath = "fonts/fredoka.ttf", popularity = 15),
        FontEntry("asset:fonts/oswald.ttf", "Oswald", "Display", Source.BUNDLED, assetPath = "fonts/oswald.ttf", popularity = 16),
        FontEntry("asset:fonts/righteous.ttf", "Righteous", "Display", Source.BUNDLED, assetPath = "fonts/righteous.ttf", popularity = 17),
        FontEntry("asset:fonts/orbitron.ttf", "Orbitron", "Display", Source.BUNDLED, assetPath = "fonts/orbitron.ttf", popularity = 18),
        FontEntry("asset:fonts/playfair_display.ttf", "Playfair Display", "Serif", Source.BUNDLED, assetPath = "fonts/playfair_display.ttf", popularity = 19),
        FontEntry("asset:fonts/lora.ttf", "Lora", "Serif", Source.BUNDLED, assetPath = "fonts/lora.ttf", popularity = 20),
        FontEntry("asset:fonts/roboto_slab.otf", "Roboto Slab", "Serif", Source.BUNDLED, assetPath = "fonts/roboto_slab.otf", popularity = 21),
        FontEntry("asset:fonts/jetbrains_mono.ttf", "JetBrains Mono", "Monospace", Source.BUNDLED, assetPath = "fonts/jetbrains_mono.ttf", popularity = 22),
        FontEntry("asset:fonts/fira_code.ttf", "Fira Code", "Monospace", Source.BUNDLED, assetPath = "fonts/fira_code.ttf", popularity = 23),
        FontEntry("asset:fonts/google_sans_code.ttf", "Google Sans Code", "Monospace", Source.BUNDLED, assetPath = "fonts/google_sans_code.ttf", popularity = 24),
        FontEntry("asset:fonts/caveat.ttf", "Caveat", "Handwriting", Source.BUNDLED, assetPath = "fonts/caveat.ttf", popularity = 25),
        FontEntry("asset:fonts/pacifico.ttf", "Pacifico", "Handwriting", Source.BUNDLED, assetPath = "fonts/pacifico.ttf", popularity = 26),
    )

    val SYSTEM_STYLES: List<FontEntry> = listOf(
        FontEntry("System", "System default", "Sans Serif", Source.SYSTEM, popularity = 0),
        FontEntry("Medium", "System Medium", "Sans Serif", Source.SYSTEM, popularity = 1),
        FontEntry("Condensed", "System Condensed", "Sans Serif", Source.SYSTEM, popularity = 2),
        FontEntry("Light", "System Light", "Sans Serif", Source.SYSTEM, popularity = 3),
        FontEntry("Serif", "System Serif", "Serif", Source.SYSTEM, popularity = 4),
        FontEntry("Monospace", "System Monospace", "Monospace", Source.SYSTEM, popularity = 5),
    )

    private const val METADATA_URL = "https://fonts.google.com/metadata/fonts"
    private const val CATALOG_CACHE_FILE = "google_fonts_catalog_v1.json"
    private const val CATALOG_TTL_MS = 24L * 60L * 60L * 1000L
    private const val DOWNLOADED_DIR = "downloaded_fonts"
    private const val PREVIEW_DIR = "font_previews"
    private const val MAX_FONT_BYTES = 10 * 1024 * 1024
    private const val TTF_UA = "Unbound/1.0"

    private val FONT_URL_REGEX = Regex("""url\((['"]?)(https://fonts\.gstatic\.com/[^)'"\s]+\.(?:ttf|otf))\1\)""")
    private val previewCache = LruCache<String, Typeface>(96)

    @Volatile private var cachedCatalog: List<FontEntry>? = null
    @Volatile private var cachedDeviceFonts: List<FontEntry>? = null

    fun slug(family: String): String =
        family.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "font" }

    private fun downloadedDir(c: Context): File = File(c.applicationContext.filesDir, DOWNLOADED_DIR).apply { mkdirs() }
    private fun previewDir(c: Context): File = File(c.applicationContext.cacheDir, PREVIEW_DIR).apply { mkdirs() }

    fun downloadedFontFile(c: Context, family: String): File = File(downloadedDir(c), "${slug(family)}.ttf")

    fun listDownloaded(c: Context): List<FontEntry> {
        val dir = downloadedDir(c)
        val metaFile = File(dir, "index.json")
        val names = runCatching {
            if (metaFile.isFile) JSONObject(metaFile.readText()) else JSONObject()
        }.getOrDefault(JSONObject())
        return (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && (it.name.endsWith(".ttf") || it.name.endsWith(".otf")) && it.length() > 64 }
            .sortedBy { it.name }
            .map { file ->
                val s = file.nameWithoutExtension
                val info = names.optJSONObject(s)
                val displayName = info?.optString("name")?.takeIf { it.isNotBlank() }
                    ?: s.split('_').joinToString(" ") { part -> part.replaceFirstChar { it.uppercaseChar() } }
                val cat = info?.optString("category")?.takeIf { it.isNotBlank() } ?: "Sans Serif"
                FontEntry(
                    id = "downloaded:$s",
                    name = displayName,
                    category = cat,
                    source = Source.DOWNLOADED,
                    filePath = file.absolutePath,
                )
            }
    }

    private fun recordDownloadedMeta(c: Context, slugKey: String, name: String, category: String) {
        val metaFile = File(downloadedDir(c), "index.json")
        val root = runCatching {
            if (metaFile.isFile) JSONObject(metaFile.readText()) else JSONObject()
        }.getOrDefault(JSONObject())
        root.put(slugKey, JSONObject().put("name", name).put("category", category))
        runCatching { metaFile.writeText(root.toString()) }
    }

    /** Discovers all usable upright Regular/Medium font files installed on the Android device/ROM. */
    fun loadDeviceFonts(): List<FontEntry> {
        cachedDeviceFonts?.let { return it }
        val skipPrefixes = listOf(
            "noto", "droidsansfallback", "android", "clock", "emoji", "symbol",
            "cjk", "han", "hebrew", "arabic", "devanagari", "bengali", "tamil",
            "telugu", "kannada", "malayalam", "thai", "myanmar", "khmer", "lao",
            "sinhala", "gujarati", "gurmukhi", "oriya", "ethiopic", "georgian",
            "armenian", "cherokee", "tibetan", "naskh", "nastaliq", "color"
        )
        val byName = linkedMapOf<String, FontEntry>()
        runCatching {
            for (font in SystemFonts.getAvailableFonts()) {
                val file = font.file ?: continue
                if (!file.isFile || !file.canRead()) continue
                val style = font.style
                if (style.slant != FontStyle.FONT_SLANT_UPRIGHT) continue
                if (style.weight !in 300..550) continue
                val raw = file.nameWithoutExtension
                val lower = raw.lowercase(Locale.US)
                if (skipPrefixes.any { lower.contains(it) }) continue
                if (lower.endsWith("italic") || lower.endsWith("bold") || lower.endsWith("thin") || lower.endsWith("black")) continue
                val pretty = raw
                    .replace(Regex("-(Regular|Normal|Book|Roman|400|VF|Variable|Static)$", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")
                    .replace('_', ' ')
                    .replace('-', ' ')
                    .replace(Regex("\\s+"), " ")
                    .trim()
                if (pretty.length < 2) continue
                if (!byName.containsKey(pretty.lowercase(Locale.US))) {
                    byName[pretty.lowercase(Locale.US)] = FontEntry(
                        id = "device:${file.absolutePath}",
                        name = pretty,
                        category = "Device",
                        source = Source.DEVICE,
                        filePath = file.absolutePath,
                    )
                }
            }
        }
        val sorted = byName.values.sortedBy { it.name.lowercase(Locale.US) }
        cachedDeviceFonts = sorted
        return sorted
    }

    /**
     * Fetches the live Google Fonts directory (~1,960+ families) from fonts.google.com/metadata/fonts.
     * Caches compactly on disk for 24h so subsequent opens are instant.
     */
    fun fetchGoogleCatalog(c: Context, forceRefresh: Boolean = false): List<FontEntry> {
        if (!forceRefresh) cachedCatalog?.let { return it }
        val app = c.applicationContext
        val cacheFile = File(app.filesDir, CATALOG_CACHE_FILE)

        if (!forceRefresh && cacheFile.isFile && (System.currentTimeMillis() - cacheFile.lastModified()) < CATALOG_TTL_MS) {
            val parsed = runCatching { parseCompactCache(cacheFile.readText()) }.getOrNull()
            if (!parsed.isNullOrEmpty()) {
                cachedCatalog = parsed
                return parsed
            }
        }

        val fresh = runCatching {
            val conn = (URL(METADATA_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", TTF_UA)
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val jsonStart = raw.indexOf('{')
                if (jsonStart < 0) return@runCatching null
                val root = JSONObject(raw.substring(jsonStart))
                val arr = root.optJSONArray("familyMetadataList") ?: return@runCatching null
                val list = ArrayList<FontEntry>(arr.length())
                val compact = JSONArray()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val family = obj.optString("family").trim()
                    if (family.isEmpty()) continue
                    val category = normalizeCategory(obj.optString("category"))
                    val pop = obj.optInt("popularity", i + 1)
                    list.add(
                        FontEntry(
                            id = "google:$family",
                            name = family,
                            category = category,
                            source = Source.GOOGLE_ONLINE,
                            popularity = pop,
                        )
                    )
                    compact.put(JSONObject().put("f", family).put("c", category).put("p", pop))
                }
                list.sortBy { it.popularity }
                runCatching { cacheFile.writeText(compact.toString()) }
                list
            } finally {
                conn.disconnect()
            }
        }.getOrNull()

        if (!fresh.isNullOrEmpty()) {
            cachedCatalog = fresh
            return fresh
        }

        // Fall back to stale disk cache if offline
        if (cacheFile.isFile) {
            val stale = runCatching { parseCompactCache(cacheFile.readText()) }.getOrNull()
            if (!stale.isNullOrEmpty()) {
                cachedCatalog = stale
                return stale
            }
        }
        return emptyList()
    }

    private fun parseCompactCache(text: String): List<FontEntry> {
        val arr = JSONArray(text)
        val out = ArrayList<FontEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val family = o.optString("f")
            if (family.isEmpty()) continue
            out.add(
                FontEntry(
                    id = "google:$family",
                    name = family,
                    category = o.optString("c", "Sans Serif"),
                    source = Source.GOOGLE_ONLINE,
                    popularity = o.optInt("p", i + 1),
                )
            )
        }
        out.sortBy { it.popularity }
        return out
    }

    private fun normalizeCategory(raw: String): String = when (raw.lowercase(Locale.US).replace('_', ' ').replace('-', ' ').trim()) {
        "sans serif" -> "Sans Serif"
        "serif" -> "Serif"
        "display" -> "Display"
        "handwriting" -> "Handwriting"
        "monospace" -> "Monospace"
        else -> "Sans Serif"
    }

    /** Resolves a Google Font family to its direct fonts.gstatic.com .ttf/.otf URL via CSS API. */
    private fun resolveGoogleFontTtfUrl(family: String, previewText: String? = null): String? {
        val encodedFamily = URLEncoder.encode(family, "UTF-8")
        val textParam = previewText?.let { "&text=${URLEncoder.encode(it, "UTF-8")}" }.orEmpty()
        val urls = listOf(
            "https://fonts.googleapis.com/css2?family=$encodedFamily$textParam",
            "https://fonts.googleapis.com/css?family=$encodedFamily$textParam",
        )
        for (cssUrl in urls) {
            val css = runCatching {
                val conn = (URL(cssUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8_000
                    readTimeout = 10_000
                    setRequestProperty("User-Agent", TTF_UA)
                }
                try {
                    if (conn.responseCode !in 200..299) null
                    else conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull() ?: continue

            // Prefer normal / 400 weight block if multiple @font-face blocks are returned
            val blocks = css.split("@font-face")
            val preferred = blocks.firstOrNull {
                it.contains("font-style: normal") && (it.contains("font-weight: 400") || !it.contains("font-weight:"))
            } ?: css
            val match = FONT_URL_REGEX.find(preferred) ?: FONT_URL_REGEX.find(css)
            if (match != null) return match.groupValues[2]
        }
        return null
    }

    private fun downloadBinaryToFile(urlStr: String, target: File): Boolean {
        val tmp = File(target.parentFile, "${target.name}.${UUID.randomUUID()}.tmp")
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", TTF_UA)
            }
            try {
                if (conn.responseCode !in 200..299) return false
                conn.inputStream.use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > MAX_FONT_BYTES) return false
                            out.write(buf, 0, n)
                        }
                        if (total < 128) return false
                    }
                }
            } finally {
                conn.disconnect()
            }
            // Verify Android can actually parse this font
            val parsed = Typeface.createFromFile(tmp)
            if (parsed == null) return false
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        } catch (_: Throwable) {
            false
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    /** Downloads a full Google Font .ttf into permanent storage and activates it across Unbound. */
    fun downloadAndApplyGoogleFont(c: Context, family: String, category: String = "Sans Serif"): Boolean {
        val app = c.applicationContext
        val slugKey = slug(family)
        val target = File(downloadedDir(app), "$slugKey.ttf")
        if (!target.isFile || target.length() < 128) {
            val ttfUrl = resolveGoogleFontTtfUrl(family) ?: return false
            if (!downloadBinaryToFile(ttfUrl, target)) return false
        }
        recordDownloadedMeta(app, slugKey, family, category)
        applyFont(app, id = "downloaded:$slugKey", displayName = family, relFile = "$DOWNLOADED_DIR/$slugKey.ttf")
        return true
    }

    /** Downloads any direct https://... .ttf or .otf font URL and activates it across Unbound. */
    fun downloadAndApplyDirectUrl(c: Context, urlString: String): Boolean {
        val trimmed = urlString.trim()
        if (!trimmed.startsWith("https://")) return false
        val app = c.applicationContext
        val rawName = trimmed.substringAfterLast('/').substringBefore('?').substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9 _-]"), " ").trim().take(40).ifEmpty { "Web font" }
        val slugKey = "url_${slug(rawName)}_${UUID.randomUUID().toString().take(6)}"
        val target = File(downloadedDir(app), "$slugKey.ttf")
        if (!downloadBinaryToFile(trimmed, target)) return false
        recordDownloadedMeta(app, slugKey, rawName, "Custom")
        applyFont(app, id = "downloaded:$slugKey", displayName = rawName, relFile = "$DOWNLOADED_DIR/$slugKey.ttf")
        return true
    }

    fun applyFont(c: Context, id: String, displayName: String, relFile: String? = null) {
        val edit = Custom.prefs(c).edit()
            .putString("ub_font", id)
            .putString("ub_font_name", displayName)
        if (relFile != null) edit.putString("ub_font_file", relFile)
        else if (id != "Custom") edit.remove("ub_font_file")
        edit.apply()
        Custom.clearFontCache()
        Custom.changed(c)
    }

    /**
     * Loads a lightweight preview Typeface for any font row (cached in memory & disk).
     * For online Google Fonts, fetches a ~2-4 KB subset containing just the font's display name.
     */
    fun loadPreviewTypeface(c: Context, entry: FontEntry): Typeface? {
        previewCache.get(entry.id)?.let { return it }
        val app = c.applicationContext
        val tf: Typeface? = when (entry.source) {
            Source.SYSTEM -> when (entry.id) {
                "Medium" -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
                "Condensed" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
                "Light" -> Typeface.create("sans-serif-light", Typeface.NORMAL)
                "Serif" -> Typeface.SERIF
                "Monospace" -> Typeface.MONOSPACE
                else -> Typeface.DEFAULT
            }
            Source.BUNDLED -> entry.assetPath?.let {
                runCatching { Typeface.createFromAsset(app.assets, it) }.getOrNull()
            }
            Source.DOWNLOADED, Source.DEVICE, Source.CUSTOM -> entry.filePath?.let { path ->
                val f = File(path)
                if (f.isFile) runCatching { Typeface.createFromFile(f) }.getOrNull() else null
            }
            Source.GOOGLE_ONLINE -> {
                val fullFile = downloadedFontFile(app, entry.name)
                if (fullFile.isFile) {
                    runCatching { Typeface.createFromFile(fullFile) }.getOrNull()
                } else {
                    val previewFile = File(previewDir(app), "${slug(entry.name)}.ttf")
                    if (!previewFile.isFile) {
                        val subsetText = "${entry.name} AaBbCc 123"
                        val url = resolveGoogleFontTtfUrl(entry.name, subsetText)
                        if (url != null) downloadBinaryToFile(url, previewFile)
                    }
                    if (previewFile.isFile) runCatching { Typeface.createFromFile(previewFile) }.getOrNull() else null
                }
            }
        }
        if (tf != null) previewCache.put(entry.id, tf)
        return tf
    }

    /** Resolves the currently active launcher-wide Typeface from SharedPreferences. */
    fun resolveActiveTypeface(c: Context, choice: String, fileName: String): Typeface? {
        val app = c.applicationContext
        return when {
            choice == "System" -> null
            choice == "Sans" -> Typeface.SANS_SERIF
            choice == "Medium" -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            choice == "Condensed" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
            choice == "Light" -> Typeface.create("sans-serif-light", Typeface.NORMAL)
            choice == "Serif" -> Typeface.SERIF
            choice == "Monospace" -> Typeface.MONOSPACE
            choice.startsWith("asset:") -> {
                val assetPath = choice.removePrefix("asset:")
                runCatching { Typeface.createFromAsset(app.assets, assetPath) }.getOrNull()
            }
            choice.startsWith("device:") -> {
                val abs = choice.removePrefix("device:")
                val f = File(abs)
                if (f.isFile) runCatching { Typeface.createFromFile(f) }.getOrNull() else null
            }
            choice.startsWith("downloaded:") -> {
                val slugKey = choice.removePrefix("downloaded:")
                val f = if (fileName.isNotEmpty()) File(app.filesDir, fileName)
                else File(downloadedDir(app), "$slugKey.ttf")
                if (f.isFile) runCatching { Typeface.createFromFile(f) }.getOrNull() else null
            }
            choice == "Custom" -> {
                val f = if (fileName.isNotEmpty()) File(app.filesDir, fileName) else null
                if (f != null && f.isFile) runCatching { Typeface.createFromFile(f) }.getOrNull() else null
            }
            else -> null
        }
    }

    private val COMPOSE_WEIGHTS = listOf(
        FontWeight.Light to 300,
        FontWeight.Normal to 400,
        FontWeight.Medium to 500,
        FontWeight.SemiBold to 600,
        FontWeight.Bold to 700,
        FontWeight.ExtraBold to 800,
    )

    /** Builds a multi-weight Compose FontFamily so variable fonts like Roboto Flex render crisp weights across M3 Expressive typography. */
    fun composeFontFamily(c: Context): FontFamily? {
        val app = c.applicationContext
        val p = Custom.prefs(app)
        val choice = p.getString("ub_font", DEFAULT_FONT_ID) ?: DEFAULT_FONT_ID
        if (choice == "System") return null
        val fileName = p.getString("ub_font_file", null).orEmpty()

        return when {
            choice.startsWith("asset:") -> {
                val assetPath = choice.removePrefix("asset:")
                runCatching {
                    FontFamily(
                        COMPOSE_WEIGHTS.map { (weight, wVal) ->
                            ComposeFont(
                                path = assetPath,
                                assetManager = app.assets,
                                weight = weight,
                                style = ComposeFontStyle.Normal,
                                variationSettings = FontVariation.Settings(FontVariation.weight(wVal)),
                            )
                        }
                    )
                }.getOrElse { Custom.typeface(app)?.let { FontFamily(it) } }
            }
            choice.startsWith("device:") || choice.startsWith("downloaded:") || choice == "Custom" -> {
                val file = when {
                    choice.startsWith("device:") -> File(choice.removePrefix("device:"))
                    choice.startsWith("downloaded:") -> {
                        val slugKey = choice.removePrefix("downloaded:")
                        if (fileName.isNotEmpty()) File(app.filesDir, fileName)
                        else File(downloadedDir(app), "$slugKey.ttf")
                    }
                    else -> if (fileName.isNotEmpty()) File(app.filesDir, fileName) else null
                }
                if (file != null && file.isFile) {
                    runCatching {
                        FontFamily(
                            COMPOSE_WEIGHTS.map { (weight, wVal) ->
                                ComposeFont(
                                    file = file,
                                    weight = weight,
                                    style = ComposeFontStyle.Normal,
                                    variationSettings = FontVariation.Settings(FontVariation.weight(wVal)),
                                )
                            }
                        )
                    }.getOrElse { Custom.typeface(app)?.let { FontFamily(it) } }
                } else {
                    Custom.typeface(app)?.let { FontFamily(it) }
                }
            }
            else -> Custom.typeface(app)?.let { FontFamily(it) }
        }
    }

    fun activeDisplayName(c: Context): String {
        val p = Custom.prefs(c)
        val choice = p.getString("ub_font", DEFAULT_FONT_ID) ?: DEFAULT_FONT_ID
        if (choice == "System") return "System default"
        p.getString("ub_font_name", null)?.takeIf { it.isNotBlank() }?.let { return it }
        BUNDLED.firstOrNull { it.id == choice }?.let { return it.name }
        SYSTEM_STYLES.firstOrNull { it.id == choice }?.let { return it.name }
        return choice
    }
}
