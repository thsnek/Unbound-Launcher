package com.android.launcher3.allapps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import android.widget.Toast
import com.android.launcher3.BubbleTextView
import com.android.launcher3.R
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.InflaterInputStream
import kotlin.math.min

/**
 * Temporary visual playback mode that renders compressed monochrome animation frames
 * directly through the existing app drawer icon grid without mutating any cached icons,
 * labels, preferences, or layout data.
 */
class DrawerEasterEgg(private val container: ActivityAllAppsContainerView<*>) {

    companion object {
        const val EXTRA_TRIGGER = "ub_drawer_easter_egg"
        const val FILLER_TAG = "ub_easter_egg_filler"
        private const val TOAST_MESSAGE = "Press the Home button 4 times to disable the Easter egg."
        private const val HOME_EXIT_PRESSES = 4
        private const val HOME_TIMEOUT_MS = 2500L
        private const val MAGIC = 0x55424131 // "UBA1"
    }

    private var active = false
    private var cols = 16
    private var rows = 12
    private var fps = 15
    private var totalFrames = 0
    private var bytesPerFrame = 24
    private var tilePx = 0
    private var iconPx = 0
    private var savedAppsPerRow = 4
    private var savedFastScrollerVisibility = View.VISIBLE

    private var whiteTile: Bitmap? = null
    private var blackTile: Bitmap? = null
    private var toast: Toast? = null

    private var startTimeMs = 0L
    private var decodedFrameIndex = -1
    private var currentFrame: ByteArray? = null
    private var renderedBits: ByteArray? = null

    private var homePressCount = 0
    private var lastHomePressMs = 0L

    private var decoderStop = AtomicBoolean(false)
    private var decoderThread: Thread? = null
    private var frameQueue: ArrayBlockingQueue<ByteArray>? = null
    private val eofSentinel = ByteArray(0)

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!active) return
            val elapsedMs = SystemClock.uptimeMillis() - startTimeMs
            val targetFrame = ((elapsedMs * fps) / 1000L).toInt()
            if (targetFrame >= totalFrames) {
                stop()
                return
            }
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
                }
            }
            currentFrame?.let { renderFrameToVisibleTiles(it) }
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
        cols = header.cols
        rows = header.rows
        fps = header.fps
        totalFrames = header.frameCount
        bytesPerFrame = (cols * rows + 7) / 8
        if (cols <= 0 || rows <= 0 || fps <= 0 || totalFrames <= 0) return false

        // Ensure we are on the main A-Z drawer grid (not search, not work tab).
        if (container.isSearching) {
            container.searchUiManager?.resetSearch()
        }
        if (container.isUsingTabs && !container.isPersonalTab) {
            container.switchToTab(ActivityAllAppsContainerView.AdapterHolder.MAIN)
        }

        val dp = container.mActivityContext.deviceProfile
        savedAppsPerRow = dp.numShownAllAppsColumns
        savedFastScrollerVisibility = container.mFastScroller.visibility

        computeTileMetrics(rv)
        rebuildTileBitmaps()

        val totalTiles = cols * rows
        renderedBits = ByteArray(totalTiles) { -1 }
        currentFrame = ByteArray(bytesPerFrame)
        decodedFrameIndex = -1
        homePressCount = 0
        lastHomePressMs = 0L

        active = true
        container.mFastScroller.visibility = View.INVISIBLE

        adapter.enterEasterEggMode(cols, totalTiles, tilePx, iconPx, this)
        rv.scrollToPosition(0)

        startDecoderStream(container.context.applicationContext)
        startTimeMs = SystemClock.uptimeMillis()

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
        val oldTilePx = tilePx
        computeTileMetrics(rv)
        if (tilePx != oldTilePx) {
            rebuildTileBitmaps()
            renderedBits?.fill(-1)
            adapter.updateEasterEggMetrics(tilePx, iconPx)
            currentFrame?.let { renderFrameToVisibleTiles(it) }
        }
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

        toast?.cancel()
        toast = null

        homePressCount = 0
        lastHomePressMs = 0L
        decodedFrameIndex = -1
        currentFrame = null
        renderedBits = null

        val mainHolder = container.mAH.getOrNull(ActivityAllAppsContainerView.AdapterHolder.MAIN)
        val rv = mainHolder?.mRecyclerView
        val adapter = mainHolder?.mAdapter
        val dp = container.mActivityContext.deviceProfile

        container.mFastScroller.visibility = savedFastScrollerVisibility

        if (adapter != null) {
            adapter.exitEasterEggMode(dp.numShownAllAppsColumns)
        }
        if (rv != null) {
            val normalHeight = dp.allAppsCellHeightPx
            for (i in 0 until rv.childCount) {
                val child = rv.getChildAt(i)
                if (child is BubbleTextView) {
                    child.clearEasterEggTile()
                    val lp = child.layoutParams
                    if (lp != null && lp.height != normalHeight) {
                        lp.height = normalHeight
                        child.layoutParams = lp
                    }
                }
            }
        }

        whiteTile?.recycle()
        whiteTile = null
        blackTile?.recycle()
        blackTile = null
    }

    fun bindTileForPosition(icon: BubbleTextView, position: Int) {
        val frame = currentFrame
        val isWhite = if (frame != null) getBit(frame, position) else false
        val bmp = if (isWhite) whiteTile else blackTile
        if (bmp != null && !bmp.isRecycled) {
            icon.applyEasterEggTile(bmp, iconPx)
        }
        renderedBits?.let { bits ->
            if (position in bits.indices) {
                bits[position] = if (isWhite) 1 else 0
            }
        }
    }

    private fun renderFrameToVisibleTiles(frame: ByteArray) {
        val mainHolder = container.mAH.getOrNull(ActivityAllAppsContainerView.AdapterHolder.MAIN) ?: return
        val rv = mainHolder.mRecyclerView ?: return
        val bits = renderedBits ?: return
        val wBmp = whiteTile ?: return
        val bBmp = blackTile ?: return
        if (wBmp.isRecycled || bBmp.isRecycled) return

        val totalTiles = cols * rows
        val childCount = rv.childCount
        for (i in 0 until childCount) {
            val child = rv.getChildAt(i) as? BubbleTextView ?: continue
            val pos = rv.getChildAdapterPosition(child)
            if (pos < 0 || pos >= totalTiles) continue
            val bitVal: Byte = if (getBit(frame, pos)) 1 else 0
            if (bits[pos] != bitVal) {
                bits[pos] = bitVal
                child.applyEasterEggTile(if (bitVal.toInt() == 1) wBmp else bBmp, iconPx)
            }
        }
    }

    private fun getBit(frame: ByteArray, pixelIndex: Int): Boolean {
        val byteIndex = pixelIndex ushr 3
        if (byteIndex >= frame.size) return false
        val bitMask = 1 shl (7 - (pixelIndex and 7))
        return (frame[byteIndex].toInt() and bitMask) != 0
    }

    private fun computeTileMetrics(rv: AllAppsRecyclerView) {
        val density = container.resources.displayMetrics.density
        val minTile = (12 * density).toInt().coerceAtLeast(16)
        val availW = (rv.width - rv.paddingLeft - rv.paddingRight)
            .takeIf { it > 0 } ?: (container.resources.displayMetrics.widthPixels - (32 * density).toInt())
        val availH = (rv.height - rv.paddingTop - rv.paddingBottom)
            .takeIf { it > 0 } ?: (container.resources.displayMetrics.heightPixels * 2 / 3)
        tilePx = min(availW / cols, availH / rows).coerceAtLeast(minTile)
        iconPx = (tilePx * 0.84f).toInt().coerceAtLeast((tilePx - 4).coerceAtLeast(10))
    }

    private fun rebuildTileBitmaps() {
        whiteTile?.recycle()
        blackTile?.recycle()
        whiteTile = createIconTile(iconPx, fillColor = Color.WHITE, strokeColor = 0x28000000)
        blackTile = createIconTile(iconPx, fillColor = 0xFF111115.toInt(), strokeColor = 0x28FFFFFF)
    }

    private fun createIconTile(size: Int, fillColor: Int, strokeColor: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val radius = size * 0.24f
        val rect = RectF(0.5f, 0.5f, size - 0.5f, size - 0.5f)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = fillColor
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = strokeColor
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        canvas.drawRoundRect(rect, radius, radius, strokePaint)
        return bmp
    }

    private data class Header(val cols: Int, val rows: Int, val fps: Int, val flags: Int, val frameCount: Int)

    private fun readHeader(context: Context): Header? {
        return runCatching {
            context.resources.openRawResource(R.raw.ub_ba_frames).use { raw ->
                val data = DataInputStream(BufferedInputStream(raw))
                val magic = data.readInt()
                if (magic != MAGIC) return null
                val c = data.readUnsignedByte()
                val r = data.readUnsignedByte()
                val f = data.readUnsignedByte()
                val flags = data.readUnsignedByte()
                val count = data.readInt()
                Header(c, r, f, flags, count)
            }
        }.getOrNull()
    }

    private fun startDecoderStream(appContext: Context) {
        val stopFlag = AtomicBoolean(false)
        decoderStop = stopFlag
        val queue = ArrayBlockingQueue<ByteArray>(24)
        frameQueue = queue
        val frameSize = bytesPerFrame
        val expectedFrames = totalFrames

        val thread = Thread({
            try {
                appContext.resources.openRawResource(R.raw.ub_ba_frames).use { raw ->
                    val data = DataInputStream(BufferedInputStream(raw, 8192))
                    if (data.readInt() != MAGIC) return@use
                    data.readUnsignedByte() // cols
                    data.readUnsignedByte() // rows
                    data.readUnsignedByte() // fps
                    val flags = data.readUnsignedByte()
                    data.readInt() // frameCount
                    val useDelta = (flags and 1) != 0

                    InflaterInputStream(data).use { inflater ->
                        val dis = DataInputStream(BufferedInputStream(inflater, 4096))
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
            } catch (_: Exception) {
                // Graceful stop on stream error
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
