package com.android.launcher3.allapps

import android.content.Context
import android.graphics.Rect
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
import androidx.recyclerview.widget.RecyclerView
import com.android.launcher3.BubbleTextView
import com.android.launcher3.R
import com.android.launcher3.icons.FastBitmapDrawable
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.EOFException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.InflaterInputStream
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Temporary visual playback mode that animates the actual installed application icons
 * inside the existing app drawer using non-destructive monochrome brightness tinting
 * synchronized with audio playback. Does not create fake tiles, alter grid dimensions,
 * change icon sizes/columns/spacing, or mutate cached icons or preferences.
 */
class DrawerEasterEgg(private val container: ActivityAllAppsContainerView<*>) {

    companion object {
        private const val TAG = "DrawerEasterEgg"
        const val EXTRA_TRIGGER = "ub_drawer_easter_egg"
        private const val TOAST_MESSAGE = "Press the Home button 4 times to disable the Easter egg."
        private const val HOME_EXIT_PRESSES = 4
        private const val HOME_TIMEOUT_MS = 3000L
        private const val MAGIC_UBA2 = 0x55424132 // "UBA2"
        private const val FLAG_XOR_DELTA = 1
        private const val FLAG_4BIT_GRAY = 2
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val tmpIconBounds = Rect()

    private var active = false
    private var frameW = 32
    private var frameH = 24
    private var fps = 15
    private var totalFrames = 0
    private var packedFrameBytes = 384

    private var toast: Toast? = null
    private var startTimeMs = 0L
    private var decodedFrameIndex = -1
    private var currentFrame: ByteArray? = null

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

    // Fitted video rectangle inside attachedRv coordinates (contain-fit, 4:3 preserved, no crop).
    private var fitLeft = 0f
    private var fitTop = 0f
    private var fitW = 1f
    private var fitH = 1f

    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
            if (!active) return
            val frame = currentFrame ?: return
            renderFrameToVisibleIcons(recyclerView, frame)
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
            val rv = attachedRv
            val frame = currentFrame
            if (rv != null && frame != null) {
                renderFrameToVisibleIcons(rv, frame)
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
        totalFrames = header.frameCount
        packedFrameBytes = (frameW * frameH + 1) / 2
        if (frameW <= 0 || frameH <= 0 || fps <= 0 || totalFrames <= 0) return false

        if (container.isSearching) {
            container.searchUiManager?.resetSearch()
        }
        if (container.isUsingTabs && !container.isPersonalTab) {
            container.switchToTab(ActivityAllAppsContainerView.AdapterHolder.MAIN)
        }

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

        // Apply initial frame state immediately so labels hide on the very first frame.
        currentFrame?.let { renderFrameToVisibleIcons(rv, it) }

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
        val frame = currentFrame ?: return
        renderFrameToVisibleIcons(rv, frame)
    }

    /**
     * Called from BaseAllAppsAdapter.onBindViewHolder while active so recycled icon views
     * immediately hide their labels and match the current frame without flashing.
     */
    fun bindView(icon: BubbleTextView) {
        if (!active) return
        val rv = attachedRv
        val frame = currentFrame
        if (rv == null || frame == null || rv.width <= 0 || rv.height <= 0) {
            icon.applyEasterEggBrightness(0)
            return
        }
        if (icon.width <= 0 || icon.height <= 0) {
            icon.applyEasterEggBrightness(0)
            return
        }
        updateFitRect(rv)
        icon.applyEasterEggBrightness(sampleLevelForIcon(icon, frame))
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

    private fun renderFrameToVisibleIcons(rv: RecyclerView, frame: ByteArray) {
        if (rv.width <= 0 || rv.height <= 0 || rv.childCount == 0) return
        updateFitRect(rv)
        for (i in 0 until rv.childCount) {
            val child = rv.getChildAt(i) as? BubbleTextView ?: continue
            val level = sampleLevelForIcon(child, frame)
            child.applyEasterEggBrightness(level)
        }
    }

    /**
     * Fits the original 4:3 animation rectangle proportionally inside the actual available
     * icon area (respecting search bar, status/nav insets, drawer padding, and small app counts)
     * without cropping or stretching.
     */
    private fun updateFitRect(rv: RecyclerView) {
        val contentLeft = rv.paddingLeft.toFloat()
        val contentRight = (rv.width - rv.paddingRight).toFloat()
        val availW = (contentRight - contentLeft).coerceAtLeast(1f)

        val viewportTop = rv.paddingTop.toFloat()
        val viewportBottom = (rv.height - rv.paddingBottom).toFloat()
        val viewportH = (viewportBottom - viewportTop).coerceAtLeast(1f)

        // When all icons fit on screen without scrolling (e.g., few installed apps), fit to the
        // actual vertical span occupied by the icons so small drawers still display the full frame.
        var areaTop = viewportTop
        var areaH = viewportH
        if (!rv.canScrollVertically(1) && !rv.canScrollVertically(-1)) {
            var minTop = Int.MAX_VALUE
            var maxBottom = Int.MIN_VALUE
            for (i in 0 until rv.childCount) {
                val child = rv.getChildAt(i)
                if (child is BubbleTextView) {
                    if (child.top < minTop) minTop = child.top
                    if (child.bottom > maxBottom) maxBottom = child.bottom
                }
            }
            if (minTop < maxBottom) {
                val spanH = (maxBottom - minTop).toFloat()
                if (spanH > 0f && spanH < viewportH) {
                    areaTop = minTop.toFloat()
                    areaH = spanH
                }
            }
        }

        val videoAspect = frameW.toFloat() / frameH.toFloat()
        val areaAspect = availW / areaH
        if (areaAspect > videoAspect) {
            fitH = areaH
            fitW = fitH * videoAspect
            fitLeft = contentLeft + (availW - fitW) * 0.5f
            fitTop = areaTop
        } else {
            fitW = availW
            fitH = fitW / videoAspect
            fitLeft = contentLeft
            fitTop = areaTop + (areaH - fitH) * 0.5f
        }
    }

    /**
     * Area-averages the 4-bit grayscale video pixels overlapping this real app icon's
     * actual on-screen icon bounds. Icons outside the proportionally fitted 4:3 rectangle
     * receive level 0 (dark letterbox/pillarbox) so the video is never cropped or stretched.
     */
    private fun sampleLevelForIcon(icon: BubbleTextView, frame: ByteArray): Int {
        icon.getIconBounds(tmpIconBounds)
        val iconLeft = icon.left + tmpIconBounds.left.toFloat()
        val iconTop = icon.top + tmpIconBounds.top.toFloat()
        val iconRight = icon.left + tmpIconBounds.right.toFloat()
        val iconBottom = icon.top + tmpIconBounds.bottom.toFloat()

        val u0 = (iconLeft - fitLeft) / fitW
        val u1 = (iconRight - fitLeft) / fitW
        val v0 = (iconTop - fitTop) / fitH
        val v1 = (iconBottom - fitTop) / fitH

        if (u1 <= 0f || u0 >= 1f || v1 <= 0f || v0 >= 1f) {
            return 0
        }

        val cu0 = u0.coerceIn(0f, 1f)
        val cu1 = u1.coerceIn(0f, 1f)
        val cv0 = v0.coerceIn(0f, 1f)
        val cv1 = v1.coerceIn(0f, 1f)

        val xStart = floor(cu0 * frameW).toInt().coerceIn(0, frameW - 1)
        val xEnd = max(xStart + 1, ceil(cu1 * frameW).toInt()).coerceIn(1, frameW)
        val yStart = floor(cv0 * frameH).toInt().coerceIn(0, frameH - 1)
        val yEnd = max(yStart + 1, ceil(cv1 * frameH).toInt()).coerceIn(1, frameH)

        var sum = 0
        var count = 0
        for (y in yStart until yEnd) {
            val rowOffset = y * frameW
            for (x in xStart until xEnd) {
                sum += readNibble(frame, rowOffset + x)
                count++
            }
        }
        if (count == 0) return 0

        // Average luminance in [0, 1] with gentle S-curve contrast so coarse grids stay crisp.
        val avg = sum / (count * 15f)
        val contrasted = ((avg - 0.5f) * 1.35f + 0.5f).coerceIn(0f, 1f)
        return (contrasted * (FastBitmapDrawable.EASTER_EGG_LEVELS - 1))
            .roundToInt()
            .coerceIn(0, FastBitmapDrawable.EASTER_EGG_LEVELS - 1)
    }

    private fun readNibble(frame: ByteArray, pixelIndex: Int): Int {
        val byteIndex = pixelIndex ushr 1
        if (byteIndex >= frame.size) return 0
        val b = frame[byteIndex].toInt() and 0xFF
        return if ((pixelIndex and 1) == 0) (b ushr 4) else (b and 0x0F)
    }

    private data class Header(val width: Int, val height: Int, val fps: Int, val flags: Int, val frameCount: Int)

    private fun readHeader(context: Context): Header? {
        return runCatching {
            context.resources.openRawResource(R.raw.ub_ba_frames).use { raw ->
                val data = DataInputStream(BufferedInputStream(raw))
                val magic = data.readInt()
                if (magic != MAGIC_UBA2) return null
                val w = data.readUnsignedByte()
                val h = data.readUnsignedByte()
                val f = data.readUnsignedByte()
                val flags = data.readUnsignedByte()
                val count = data.readInt()
                if ((flags and FLAG_4BIT_GRAY) == 0) return null
                Header(w, h, f, flags, count)
            }
        }.getOrNull()
    }

    private fun startDecoderStream(appContext: Context) {
        val stopFlag = AtomicBoolean(false)
        decoderStop = stopFlag
        val queue = ArrayBlockingQueue<ByteArray>(24)
        frameQueue = queue
        val frameSize = packedFrameBytes
        val expectedFrames = totalFrames

        val thread = Thread({
            try {
                appContext.resources.openRawResource(R.raw.ub_ba_frames).use { raw ->
                    val data = DataInputStream(BufferedInputStream(raw, 8192))
                    if (data.readInt() != MAGIC_UBA2) return@use
                    data.readUnsignedByte() // width
                    data.readUnsignedByte() // height
                    data.readUnsignedByte() // fps
                    val flags = data.readUnsignedByte()
                    data.readInt() // frameCount
                    val useDelta = (flags and FLAG_XOR_DELTA) != 0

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
