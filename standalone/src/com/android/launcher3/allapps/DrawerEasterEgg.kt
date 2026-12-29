package com.android.launcher3.allapps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.android.launcher3.BubbleTextView
import com.android.launcher3.Custom
import com.android.launcher3.R
import com.android.launcher3.graphics.IconShape
import com.android.launcher3.icons.FastBitmapDrawable
import com.android.launcher3.icons.GraphicsUtils
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.util.WeakHashMap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.InflaterInputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Temporary per-icon video playback mode for the app drawer.
 *
 * Uses a single shared background frame decoder, a single shared GPU-sampled frame bitmap
 * with a 1-pixel black border, and normalized drawer grid coordinates so physical spacing
 * between icons never consumes video content. Each icon renders its assigned frame section
 * clipped to the user's exact selected icon shape without modifying grid layout, icon size,
 * spacing, icon caches, or preferences.
 */
class DrawerEasterEgg(private val container: ActivityAllAppsContainerView<*>) {

    companion object {
        private const val TAG = "DrawerEasterEgg"
        const val EXTRA_TRIGGER = "ub_drawer_easter_egg"
        private const val TOAST_MESSAGE = "Press the Home button 4 times to disable the Easter egg."
        private const val HOME_EXIT_PRESSES = 4
        private const val HOME_TIMEOUT_MS = 3000L

        private const val MAGIC_UBA3 = 0x55424133 // "UBA3"
        private const val FLAG_XOR_DELTA = 1
        private const val FLAG_4BIT_GRAY = 2
        private const val FLAG_2BIT_GRAY = 4

        private val LUT_2BIT = intArrayOf(
            0xFF000000.toInt(),
            0xFF555555.toInt(),
            0xFFAAAAAA.toInt(),
            0xFFFFFFFF.toInt(),
        )
        private val LUT_4BIT = IntArray(16) { idx ->
            val v = idx * 17
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    private var active = false
    private var frameW = 160
    private var frameH = 120
    private var fps = 15
    private var streamFlags = FLAG_XOR_DELTA or FLAG_2BIT_GRAY
    private var totalFrames = 0
    private var packedFrameBytes = 4800

    private var toast: Toast? = null
    private var startTimeMs = 0L
    private var decodedFrameIndex = -1
    private var currentFrame: ByteArray? = null

    // Single shared GPU texture bitmap with a 1-pixel solid black border on all four sides
    // so Shader.TileMode.CLAMP seamlessly renders pure black in letterbox/pillarbox regions.
    private var sharedBitmap: Bitmap? = null
    private var pixelBuffer: IntArray? = null
    private var frameShader: BitmapShader? = null

    private val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }
    private val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val shaderMatrix = Matrix()

    // Cached icon shape path matching the user's selected shape & bounds.
    private var cachedShapePref = "System"
    private var cachedBoundsLeft = Int.MIN_VALUE
    private var cachedBoundsTop = Int.MIN_VALUE
    private var cachedBoundsWidth = -1
    private var cachedBoundsHeight = -1
    private val cachedShapePath = Path()
    private val cachedShapeRect = RectF()
    private var systemMask100: Path? = null
    private var systemNormScale = 0.92f

    // Normalized packed-grid projection (grid cells are 1x1, independent of physical icon gaps).
    private var gridCols = 5
    private var gridRows = 1
    private var firstVisibleAppRow = 0
    private var fitX0 = 0f
    private var fitY0 = 0f
    private var fitW = 1f
    private var fitH = 1f

    // Pooled per-view drawer instances (zero per-frame allocations).
    private val cellDrawers = WeakHashMap<BubbleTextView, CellDrawer>()

    private var homePressCount = 0
    private var lastHomePressMs = 0L

    private var decoderStop = AtomicBoolean(false)
    private var decoderThread: Thread? = null
    private var frameQueue: ArrayBlockingQueue<ByteArray>? = null
    private val eofSentinel = ByteArray(0)

    private var mediaPlayer: MediaPlayer? = null
    private var audioStarted = false
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private var attachedRv: AllAppsRecyclerView? = null
    private var attachedAdapter: BaseAllAppsAdapter<*>? = null

    private inner class CellDrawer : FastBitmapDrawable.EasterEggDrawer {
        var u0 = 0f
        var v0 = 0f
        var u1 = 0f
        var v1 = 0f

        override fun draw(canvas: Canvas, bounds: Rect) {
            if (bounds.width() <= 0 || bounds.height() <= 0) return
            ensureShapePath(bounds)
            val shader = frameShader
            if (shader == null || u1 <= 0f || u0 >= 1f || v1 <= 0f || v0 >= 1f) {
                canvas.drawPath(cachedShapePath, blackPaint)
                return
            }
            val srcX0 = 1f + u0 * frameW
            val srcX1 = 1f + u1 * frameW
            val srcY0 = 1f + v0 * frameH
            val srcY1 = 1f + v1 * frameH
            val srcW = srcX1 - srcX0
            val srcH = srcY1 - srcY0
            if (srcW <= 0f || srcH <= 0f) {
                canvas.drawPath(cachedShapePath, blackPaint)
                return
            }
            val sx = cachedShapeRect.width() / srcW
            val sy = cachedShapeRect.height() / srcH
            val tx = cachedShapeRect.left - srcX0 * sx
            val ty = cachedShapeRect.top - srcY0 * sy
            shaderMatrix.setScale(sx, sy)
            shaderMatrix.postTranslate(tx, ty)
            shader.setLocalMatrix(shaderMatrix)
            shaderPaint.shader = shader
            canvas.drawPath(cachedShapePath, shaderPaint)
        }
    }

    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
            if (!active) return
            updateVisibleIcons(recyclerView)
        }
    }

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        mainHandler.post {
            if (!active) return@post
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> stop()
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    runCatching { mediaPlayer?.setVolume(1.0f, 1.0f) }
                }
            }
        }
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!active) return
            val elapsedMs = currentPlaybackPositionMs()
            val targetFrame = ((elapsedMs * fps) / 1000L).toInt()
            if (targetFrame >= totalFrames) {
                stop()
                return
            }
            var advanced = false
            val queue = frameQueue
            if (queue != null) {
                while (decodedFrameIndex < targetFrame) {
                    val next = queue.poll() ?: break
                    if (next === eofSentinel) {
                        stop()
                        return
                    }
                    currentFrame = next
                    decodedFrameIndex++
                    advanced = true
                }
            }
            if (advanced) {
                currentFrame?.let { uploadFrameToBitmap(it) }
            }
            val rv = attachedRv
            if (rv != null && (advanced || frameShader == null)) {
                updateVisibleIcons(rv)
            }
            if (active) {
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    fun isActive(): Boolean = active

    fun start(): Boolean {
        if (active) return false
        val mainHolder = container.mAH.getOrNull(ActivityAllAppsContainerView.AdapterHolder.MAIN) ?: return false
        val rv = mainHolder.mRecyclerView ?: return false
        val adapter = mainHolder.mAdapter ?: return false

        val header = readHeader(container.context) ?: return false
        frameW = header.width
        frameH = header.height
        fps = header.fps
        streamFlags = header.flags
        totalFrames = header.frameCount
        val is2Bit = (streamFlags and FLAG_2BIT_GRAY) != 0
        packedFrameBytes = if (is2Bit) (frameW * frameH + 3) / 4 else (frameW * frameH + 1) / 2
        if (frameW <= 0 || frameH <= 0 || fps <= 0 || totalFrames <= 0) return false

        if (container.isSearching) {
            container.searchUiManager?.resetSearch()
        }
        if (container.isUsingTabs && !container.isPersonalTab) {
            container.switchToTab(ActivityAllAppsContainerView.AdapterHolder.MAIN)
        }

        val bmpW = frameW + 2
        val bmpH = frameH + 2
        pixelBuffer = IntArray(bmpW * bmpH) { Color.BLACK }
        sharedBitmap?.recycle()
        sharedBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLACK)
        }
        frameShader = BitmapShader(sharedBitmap!!, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)

        refreshUserShapeConfig(container.context)

        currentFrame = ByteArray(packedFrameBytes)
        decodedFrameIndex = -1
        homePressCount = 0
        lastHomePressMs = 0L

        active = true
        attachedRv = rv
        attachedAdapter = adapter
        adapter.setEasterEgg(this)
        rv.addOnScrollListener(scrollListener)

        startDecoderStream(container.context.applicationContext)
        startTimeMs = SystemClock.uptimeMillis()
        startSynchronizedAudio(container.context)

        // Apply initial frame state immediately so labels hide and icons start cleanly.
        updateVisibleIcons(rv)

        toast?.cancel()
        toast = Toast.makeText(container.context, TOAST_MESSAGE, Toast.LENGTH_LONG).also { it.show() }

        Choreographer.getInstance().removeFrameCallback(frameCallback)
        Choreographer.getInstance().postFrameCallback(frameCallback)
        return true
    }

    /**
     * Handles a Launcher HOME intent while playback is active.
     * Keeps playback running for presses 1..3 and immediately disables & restores on press 4.
     */
    fun onHomeAction(): Boolean {
        if (!active) return false
        val now = SystemClock.uptimeMillis()
        if (now - lastHomePressMs > HOME_TIMEOUT_MS) {
            homePressCount = 0
        }
        lastHomePressMs = now
        homePressCount++
        if (homePressCount >= HOME_EXIT_PRESSES) {
            stop()
        }
        return true
    }

    fun onConfigurationOrSizeChanged() {
        if (!active) return
        val mainHolder = container.mAH.getOrNull(ActivityAllAppsContainerView.AdapterHolder.MAIN) ?: return
        val rv = mainHolder.mRecyclerView ?: return
        val adapter = mainHolder.mAdapter ?: return
        if (rv !== attachedRv) {
            attachedRv?.removeOnScrollListener(scrollListener)
            attachedRv = rv
            rv.addOnScrollListener(scrollListener)
        }
        if (adapter !== attachedAdapter) {
            attachedAdapter?.setEasterEgg(null)
            attachedAdapter = adapter
            adapter.setEasterEgg(this)
        }
        refreshUserShapeConfig(container.context)
        updateVisibleIcons(rv)
    }

    /**
     * Called from BaseAllAppsAdapter.onBindViewHolder while active so recycled icon views
     * immediately hide their labels and attach to the shared renderer without flashing.
     */
    fun bindView(icon: BubbleTextView) {
        if (!active) return
        val drawer = cellDrawers.getOrPut(icon) { CellDrawer() }
        val rv = attachedRv
        if (rv != null) {
            updateGridMetrics(rv)
            assignNormalizedSection(rv, icon, drawer)
        } else {
            drawer.u0 = -1f
            drawer.u1 = -1f
            drawer.v0 = -1f
            drawer.v1 = -1f
        }
        icon.setEasterEggDrawer(drawer)
    }

    fun stop() {
        if (!active) return
        active = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)

        decoderStop.set(true)
        decoderThread?.interrupt()
        decoderThread = null
        frameQueue?.clear()
        frameQueue = null

        stopAndReleaseAudio()

        toast?.cancel()
        toast = null

        homePressCount = 0
        lastHomePressMs = 0L
        decodedFrameIndex = -1
        currentFrame = null

        attachedAdapter?.setEasterEgg(null)
        attachedAdapter = null

        val rv = attachedRv
        attachedRv = null
        if (rv != null) {
            rv.removeOnScrollListener(scrollListener)
            for (i in 0 until rv.childCount) {
                val child = rv.getChildAt(i)
                if (child is BubbleTextView) {
                    child.clearEasterEggEffect()
                }
            }
        }
        cellDrawers.clear()
        shaderPaint.shader = null
        frameShader = null
        sharedBitmap?.recycle()
        sharedBitmap = null
        pixelBuffer = null
    }

    private fun refreshUserShapeConfig(context: Context) {
        cachedShapePref = Custom.prefs(context).getString("ub_shape", "System") ?: "System"
        cachedBoundsWidth = -1
        cachedBoundsHeight = -1
        if (cachedShapePref == "System") {
            systemMask100 = runCatching { GraphicsUtils.getShapePath(context, 100) }.getOrNull()
            systemNormScale = runCatching { IconShape.INSTANCE.get(context).normalizationScale }
                .getOrDefault(0.92f)
        } else {
            systemMask100 = null
        }
    }

    private fun ensureShapePath(bounds: Rect) {
        val w = bounds.width()
        val h = bounds.height()
        if (bounds.left == cachedBoundsLeft &&
            bounds.top == cachedBoundsTop &&
            w == cachedBoundsWidth &&
            h == cachedBoundsHeight
        ) {
            return
        }
        cachedBoundsLeft = bounds.left
        cachedBoundsTop = bounds.top
        cachedBoundsWidth = w
        cachedBoundsHeight = h
        cachedShapePath.reset()

        when (cachedShapePref) {
            "Circle" -> {
                cachedShapeRect.set(bounds)
                cachedShapePath.addOval(cachedShapeRect, Path.Direction.CW)
            }
            "Rounded square" -> {
                cachedShapeRect.set(bounds)
                val r = min(w, h) * 0.22f
                cachedShapePath.addRoundRect(cachedShapeRect, r, r, Path.Direction.CW)
            }
            "Square" -> {
                cachedShapeRect.set(bounds)
                cachedShapePath.addRect(cachedShapeRect, Path.Direction.CW)
            }
            else -> {
                // "System": match Android's actual adaptive icon mask and Launcher3 normalization scale.
                val scale = systemNormScale.coerceIn(0.75f, 1.0f)
                val insetX = w * (1f - scale) * 0.5f
                val insetY = h * (1f - scale) * 0.5f
                cachedShapeRect.set(
                    bounds.left + insetX,
                    bounds.top + insetY,
                    bounds.right - insetX,
                    bounds.bottom - insetY,
                )
                val mask = systemMask100
                if (mask != null) {
                    val m = Matrix()
                    m.setScale(cachedShapeRect.width() / 100f, cachedShapeRect.height() / 100f)
                    m.postTranslate(cachedShapeRect.left, cachedShapeRect.top)
                    mask.transform(m, cachedShapePath)
                } else {
                    cachedShapePath.addOval(cachedShapeRect, Path.Direction.CW)
                }
            }
        }
    }

    private fun uploadFrameToBitmap(packed: ByteArray) {
        val bmp = sharedBitmap ?: return
        val pixels = pixelBuffer ?: return
        val w = frameW
        val h = frameH
        val stride = w + 2
        val is2Bit = (streamFlags and FLAG_2BIT_GRAY) != 0

        if (is2Bit) {
            val lut = LUT_2BIT
            var srcIdx = 0
            for (y in 0 until h) {
                var dst = (y + 1) * stride + 1
                var x = 0
                while (x + 3 < w) {
                    val b = packed[srcIdx++].toInt() and 0xFF
                    pixels[dst++] = lut[(b ushr 6) and 0x03]
                    pixels[dst++] = lut[(b ushr 4) and 0x03]
                    pixels[dst++] = lut[(b ushr 2) and 0x03]
                    pixels[dst++] = lut[b and 0x03]
                    x += 4
                }
                if (x < w) {
                    val b = packed[srcIdx++].toInt() and 0xFF
                    var shift = 6
                    while (x < w) {
                        pixels[dst++] = lut[(b ushr shift) and 0x03]
                        shift -= 2
                        x++
                    }
                }
            }
        } else {
            val lut = LUT_4BIT
            var srcIdx = 0
            for (y in 0 until h) {
                var dst = (y + 1) * stride + 1
                var x = 0
                while (x + 1 < w) {
                    val b = packed[srcIdx++].toInt() and 0xFF
                    pixels[dst++] = lut[(b ushr 4) and 0x0F]
                    pixels[dst++] = lut[b and 0x0F]
                    x += 2
                }
                if (x < w) {
                    val b = packed[srcIdx++].toInt() and 0xFF
                    pixels[dst] = lut[(b ushr 4) and 0x0F]
                }
            }
        }

        bmp.setPixels(pixels, 0, stride, 0, 0, stride, h + 2)
        frameShader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }

    private fun updateVisibleIcons(rv: RecyclerView) {
        if (rv.childCount == 0) return
        updateGridMetrics(rv)
        for (i in 0 until rv.childCount) {
            val child = rv.getChildAt(i) as? BubbleTextView ?: continue
            val drawer = cellDrawers.getOrPut(child) { CellDrawer() }
            assignNormalizedSection(rv, child, drawer)
            child.setEasterEggDrawer(drawer)
        }
    }

    /**
     * Computes the normalized grid layout (cols x visibleRows) from the actual drawer adapter
     * and viewport, and proportionally fits the video's aspect ratio into packed grid units
     * (1x1 per icon, completely ignoring physical gaps between icons).
     */
    private fun updateGridMetrics(rv: RecyclerView) {
        val lm = rv.layoutManager as? GridLayoutManager
        val cols = max(1, lm?.spanCount ?: container.mActivityContext.deviceProfile.numShownAllAppsColumns)
        gridCols = cols

        val adapterItems = attachedAdapter?.mApps?.adapterItems
        var minAppRow = Int.MAX_VALUE
        var maxAppRow = Int.MIN_VALUE
        if (adapterItems != null) {
            for (i in 0 until adapterItems.size) {
                val item = adapterItems[i]
                if (item.viewType == BaseAllAppsAdapter.VIEW_TYPE_ICON) {
                    if (item.rowIndex < minAppRow) minAppRow = item.rowIndex
                    if (item.rowIndex > maxAppRow) maxAppRow = item.rowIndex
                }
            }
        }
        val totalAppRows = if (minAppRow <= maxAppRow) (maxAppRow - minAppRow + 1) else 1

        // Find the first visible app row and actual cell row height from real visible icons.
        var firstVisRow = Int.MAX_VALUE
        var sampleCellH = 0
        for (i in 0 until rv.childCount) {
            val child = rv.getChildAt(i) as? BubbleTextView ?: continue
            if (sampleCellH <= 0 && child.height > 0) {
                sampleCellH = child.height
            }
            val pos = rv.getChildAdapterPosition(child)
            if (adapterItems != null && pos in adapterItems.indices) {
                val item = adapterItems[pos]
                if (item.viewType == BaseAllAppsAdapter.VIEW_TYPE_ICON && item.rowIndex < firstVisRow) {
                    firstVisRow = item.rowIndex
                }
            }
        }
        firstVisibleAppRow = if (firstVisRow != Int.MAX_VALUE) firstVisRow else max(0, minAppRow)

        val cellH = if (sampleCellH > 0) {
            sampleCellH
        } else {
            max(1, container.mActivityContext.deviceProfile.allAppsCellHeightPx)
        }
        val viewportH = max(cellH, rv.height - rv.paddingTop - rv.paddingBottom)
        val maxVisibleRows = max(1, viewportH / cellH)
        val visibleRows = min(totalAppRows, maxVisibleRows)
        gridRows = max(1, visibleRows)

        // Contain-fit the video's native aspect ratio inside packed [0..cols] x [0..gridRows] space
        // so there is zero stretching, zero cropping, and zero pixels lost to gaps between icons.
        val videoAspect = frameW.toFloat() / frameH.toFloat()
        val gridAspect = gridCols.toFloat() / gridRows.toFloat()
        if (gridAspect > videoAspect) {
            fitH = gridRows.toFloat()
            fitW = fitH * videoAspect
            fitX0 = (gridCols - fitW) * 0.5f
            fitY0 = 0f
        } else {
            fitW = gridCols.toFloat()
            fitH = fitW / videoAspect
            fitX0 = 0f
            fitY0 = (gridRows - fitH) * 0.5f
        }
    }

    /**
     * Maps this icon's normalized grid cell [col, col+1] x [localRow, localRow+1] directly
     * into video UV space [u0, u1] x [v0, v1] without sampling screen coordinates.
     */
    private fun assignNormalizedSection(rv: RecyclerView, icon: BubbleTextView, drawer: CellDrawer) {
        val pos = rv.getChildAdapterPosition(icon)
        val adapterItems = attachedAdapter?.mApps?.adapterItems
        val col: Int
        val row: Int
        if (adapterItems != null && pos in adapterItems.indices &&
            adapterItems[pos].viewType == BaseAllAppsAdapter.VIEW_TYPE_ICON
        ) {
            val item = adapterItems[pos]
            col = item.rowAppIndex.coerceIn(0, gridCols - 1)
            row = item.rowIndex
        } else {
            val lp = icon.layoutParams as? GridLayoutManager.LayoutParams
            val fallbackIndex = max(0, pos)
            col = (lp?.spanIndex ?: (fallbackIndex % gridCols)).coerceIn(0, gridCols - 1)
            row = fallbackIndex / gridCols
        }

        val localRow = row - firstVisibleAppRow
        if (localRow < 0 || localRow >= gridRows) {
            drawer.u0 = -1f
            drawer.u1 = -1f
            drawer.v0 = -1f
            drawer.v1 = -1f
            return
        }

        drawer.u0 = (col - fitX0) / fitW
        drawer.u1 = (col + 1 - fitX0) / fitW
        drawer.v0 = (localRow - fitY0) / fitH
        drawer.v1 = (localRow + 1 - fitY0) / fitH
    }

    private fun currentPlaybackPositionMs(): Long {
        val mp = mediaPlayer
        if (audioStarted && mp != null) {
            try {
                if (mp.isPlaying) {
                    val pos = mp.currentPosition.toLong()
                    if (pos >= 0L) return pos
                }
            } catch (_: IllegalStateException) {
                // Fall back to monotonic clock below.
            }
        }
        return (SystemClock.uptimeMillis() - startTimeMs).coerceAtLeast(0L)
    }

    private fun startSynchronizedAudio(context: Context) {
        audioStarted = false
        val am = context.getSystemService(AudioManager::class.java)
        audioManager = am
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        if (am != null) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener(audioFocusListener, mainHandler)
                .build()
            audioFocusRequest = req
            val focusResult = am.requestAudioFocus(req)
            if (focusResult != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                Log.w(TAG, "Audio focus not granted ($focusResult); running visual playback without audio.")
                return
            }
        }

        try {
            val afd = context.resources.openRawResourceFd(R.raw.ub_ba_audio) ?: return
            val mp = MediaPlayer()
            mp.setAudioAttributes(attrs)
            afd.use { fd ->
                mp.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
            }
            mp.setOnCompletionListener {
                mainHandler.post { if (active) stop() }
            }
            mp.setOnErrorListener { _, what, extra ->
                Log.w(TAG, "Audio playback error ($what/$extra); continuing visual playback.")
                audioStarted = false
                true
            }
            mp.prepare()
            mp.start()
            mediaPlayer = mp
            audioStarted = true
            startTimeMs = SystemClock.uptimeMillis()
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start synchronized audio; falling back to visual clock.", e)
            stopAndReleaseAudio()
        }
    }

    private fun stopAndReleaseAudio() {
        audioStarted = false
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.reset() }
            runCatching { mp.release() }
        }
        val am = audioManager
        val req = audioFocusRequest
        audioManager = null
        audioFocusRequest = null
        if (am != null && req != null) {
            runCatching { am.abandonAudioFocusRequest(req) }
        }
    }

    private data class Header(val width: Int, val height: Int, val fps: Int, val flags: Int, val frameCount: Int)

    private fun readHeader(context: Context): Header? {
        return runCatching {
            context.resources.openRawResource(R.raw.ub_ba_frames).use { raw ->
                val data = DataInputStream(BufferedInputStream(raw))
                val magic = data.readInt()
                if (magic != MAGIC_UBA3) return null
                val w = data.readUnsignedShort()
                val h = data.readUnsignedShort()
                val f = data.readUnsignedByte()
                val flags = data.readUnsignedByte()
                val count = data.readInt()
                if ((flags and (FLAG_2BIT_GRAY or FLAG_4BIT_GRAY)) == 0) return null
                Header(w, h, f, flags, count)
            }
        }.getOrNull()
    }

    private fun startDecoderStream(appContext: Context) {
        val stopFlag = AtomicBoolean(false)
        decoderStop = stopFlag
        val queue = ArrayBlockingQueue<ByteArray>(20)
        frameQueue = queue
        val frameSize = packedFrameBytes
        val expectedFrames = totalFrames

        val thread = Thread({
            try {
                appContext.resources.openRawResource(R.raw.ub_ba_frames).use { raw ->
                    val data = DataInputStream(BufferedInputStream(raw, 16384))
                    if (data.readInt() != MAGIC_UBA3) return@use
                    data.readUnsignedShort() // width
                    data.readUnsignedShort() // height
                    data.readUnsignedByte() // fps
                    val flags = data.readUnsignedByte()
                    data.readInt() // frameCount
                    val useDelta = (flags and FLAG_XOR_DELTA) != 0

                    InflaterInputStream(data).use { inflater ->
                        val dis = DataInputStream(BufferedInputStream(inflater, 16384))
                        val prev = ByteArray(frameSize)
                        val delta = ByteArray(frameSize)
                        for (idx in 0 until expectedFrames) {
                            if (stopFlag.get() || Thread.currentThread().isInterrupted) break
                            try {
                                dis.readFully(delta)
                            } catch (_: EOFException) {
                                break
                            }
                            val frame = ByteArray(frameSize)
                            if (useDelta) {
                                for (b in 0 until frameSize) {
                                    val v = (prev[b].toInt() xor delta[b].toInt()).toByte()
                                    prev[b] = v
                                    frame[b] = v
                                }
                            } else {
                                System.arraycopy(delta, 0, frame, 0, frameSize)
                            }
                            queue.put(frame)
                        }
                    }
                }
            } catch (_: InterruptedException) {
                // Stopped cleanly
            } catch (e: Exception) {
                Log.w(TAG, "Frame decoder ended early", e)
            } finally {
                if (!stopFlag.get()) {
                    queue.offer(eofSentinel)
                }
            }
        }, "UnboundDrawerAnim").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
            start()
        }
        decoderThread = thread
    }
}
