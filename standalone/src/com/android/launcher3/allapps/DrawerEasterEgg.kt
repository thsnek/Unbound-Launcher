package com.android.launcher3.allapps

import android.graphics.*
import android.graphics.drawable.Drawable
import android.media.*
import android.os.SystemClock
import android.util.Log
import android.view.*
import android.widget.Toast
import com.android.launcher3.BubbleTextView
import com.android.launcher3.R

/** A transient draw pass. Never modifies a drawable, a label, or the adapter data. */
class DrawerEasterEgg(private val container: ActivityAllAppsContainerView<*>) {
    companion object {
        const val EXTRA_TRIGGER = "ub_drawer_easter_egg"
        private const val TAG = "DrawerEasterEgg"
        private var armed = false
        private var guardUntil = 0L
        private var consuming = false
        @JvmStatic fun arm() {
            armed = true
            guardUntil = SystemClock.uptimeMillis() + ViewConfiguration.getDoubleTapTimeout()
        }
        @JvmStatic fun takeTrigger(): Boolean {
            val requested = armed
            armed = false
            return requested
        }
        @JvmStatic fun guard(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                consuming = event.downTime < guardUntil
                if (consuming) guardUntil = event.downTime + ViewConfiguration.getDoubleTapTimeout()
            }
            val blocked = consuming
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL)
                consuming = false
            return blocked
        }
    }

    private var active = false
    private var homes = 0
    private var lastHome = 0L
    private var media: MediaPlayer? = null
    private var frames: DrawerFrames? = null
    private val tick = object : Runnable {
        override fun run() {
            val player = media ?: return
            try {
                frames?.request(player.currentPosition)
                if (active) container.postOnAnimation(this)
            } catch (e: IllegalStateException) { fail("Playback interrupted",e) }
        }
    }
    private var focus: AudioFocusRequest? = null
    private val audio = container.context.getSystemService(AudioManager::class.java)
    private var toast: Toast? = null
    private var frame: Bitmap? = null
    private val bounds = Rect()
    private val clip = Rect()
    private val search = Rect()
    private val position = IntArray(2)
    private val area = RectF()
    private val video = RectF()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { blendMode = BlendMode.SRC_IN }
    private val icons = mutableSetOf<BubbleTextView>()
    private val timeout = Runnable { if (active && frame == null) fail("No frame received") }
    private val windowFocus = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
        if (focused && active) container.invalidate()
    }
    private val layout = ViewTreeObserver.OnPreDrawListener {
        if (active) updateLayout()
        true
    }

    fun isActive() = active

    fun start(): Boolean {
        if (active || !container.isAttachedToWindow) return false
        if (container.isSearching) container.searchUiManager.resetSearch()
        if (container.isUsingTabs && !container.isPersonalTab)
            container.switchToTab(ActivityAllAppsContainerView.AdapterHolder.MAIN)
        container.searchUiManager.editText?.clearFocus()
        guardUntil = SystemClock.uptimeMillis() + ViewConfiguration.getDoubleTapTimeout()
        active = true
        container.viewTreeObserver.addOnPreDrawListener(layout)
        container.viewTreeObserver.addOnWindowFocusChangeListener(windowFocus)
        container.invalidate()
        toast = Toast.makeText(container.context,
            "Press the Home button 4 times to disable the Easter egg.",Toast.LENGTH_LONG).also { it.show() }
        return true
    }

    fun onTouch(event: MotionEvent) {
        if (!active || event.actionMasked != MotionEvent.ACTION_DOWN) return
        if (container.searchView.getGlobalVisibleRect(search) &&
            search.contains(event.rawX.toInt(),event.rawY.toInt())) stop()
    }

    fun onHomeAction(): Boolean {
        if (!active) return false
        val now = SystemClock.uptimeMillis()
        if (now-lastHome > 3000) homes = 0
        lastHome = now
        if (++homes == 4) stop()
        return true
    }

    fun onConfigurationOrSizeChanged() { if (active) container.invalidate() }

    // All coordinates are window coordinates. The scrolled content extent never enters the fit.
    private fun updateLayout() {
        val rv = container.activeRecyclerView ?: return
        if (container.isSearching || container.searchUiManager.editText?.hasFocus() == true && container.isInTouchMode) { stop(); return }
        if (!rv.getGlobalVisibleRect(clip)) return
        val insets = container.rootWindowInsets?.getInsets(WindowInsets.Type.systemBars()
            or WindowInsets.Type.displayCutout()) ?: Insets.NONE
        val root = container.rootView
        if (!clip.intersect(insets.left,insets.top,root.width-insets.right,root.height-insets.bottom)) return
        val bar = container.searchView
        if (bar.getGlobalVisibleRect(search)) {
            if (search.centerY() < root.height/2) clip.top = maxOf(clip.top,search.bottom)
            else clip.bottom = minOf(clip.bottom,search.top)
        }
        area.setEmpty()
        for (i in 0 until rv.childCount) {
            val icon = rv.getChildAt(i) as? BubbleTextView ?: continue
            if (!icon.isShown || icon.icon == null) continue
            icon.getIconBounds(bounds)
            icon.getLocationInWindow(position)
            bounds.offset(position[0],position[1])
            if (!bounds.intersect(clip)) continue
            area.union(bounds.left.toFloat(),bounds.top.toFloat(),bounds.right.toFloat(),bounds.bottom.toFloat())
            icons.add(icon)
            icon.setDrawerMovie(this)
        }
        val iterator = icons.iterator()
        while (iterator.hasNext()) {
            val icon = iterator.next()
            if (icon.parent !== rv || !icon.isAttachedToWindow) {
                icon.setDrawerMovie(null)
                iterator.remove()
            }
        }
        if (area.isEmpty) return
        // Loading the app list and waiting for window focus can take longer than decoding.
        // Only enforce a decoder timeout once actual icons have been measured.
        if (media == null && container.hasWindowFocus()) {
            container.postDelayed(timeout,60000)
            prepare()
        }
        val bitmap = frame ?: return
        val scale = minOf(area.width()/bitmap.width,area.height()/bitmap.height)
        val w = bitmap.width*scale/2
        val h = bitmap.height*scale/2
        val x = area.centerX()
        val y = area.centerY()
        video.set(x-w,y-h,x+w,y+h)
    }

    /** Use the live drawable's alpha as a mask. Clamp padding to edge pixels, never paint gaps. */
    fun draw(view: BubbleTextView, canvas: Canvas, drawable: Drawable): Boolean {
        val bitmap = frame ?: return false
        if (!active || video.isEmpty) return false
        view.getIconBounds(bounds)
        view.getLocationInWindow(position)
        val layer = canvas.saveLayer(bounds.left.toFloat(),bounds.top.toFloat(),
            bounds.right.toFloat(),bounds.bottom.toFloat(),null)
        canvas.clipRect(bounds)
        canvas.save()
        canvas.translate((bounds.left-drawable.bounds.left).toFloat(),(bounds.top-drawable.bounds.top).toFloat())
        drawable.draw(canvas)
        canvas.restore()
        val dx = video.left-position[0]
        val dy = video.top-position[1]
        matrix.setScale(video.width()/bitmap.width,video.height()/bitmap.height)
        matrix.postTranslate(dx,dy)
        paint.shader?.setLocalMatrix(matrix)
        canvas.drawRect(bounds,paint)
        canvas.restoreToCount(layer)
        return true
    }

    private val matrix = Matrix()
    private val shaders = mutableMapOf<Bitmap,BitmapShader>()
    private fun prepare() {
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build()
        try {
            val player = MediaPlayer()
            media = player
            player.setAudioAttributes(attrs)
            container.resources.openRawResourceFd(R.raw.ub_track).use {
                player.setDataSource(it.fileDescriptor,it.startOffset,it.length)
            }
            player.setOnErrorListener { p,what,extra ->
                if (media === p) fail("Playback error $what/$extra")
                true
            }
            player.setOnCompletionListener { if (media === it) stop() }
            player.setOnPreparedListener { p ->
                if (media !== p) return@setOnPreparedListener
                val decoder = DrawerFrames(container.resources,{ image ->
                    if (media === p) {
                        val first = frame == null
                        frame = image
                        paint.shader = shaders.getOrPut(image) {
                            BitmapShader(image,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP)
                        }
                        for (icon in icons) icon.invalidate()
                        if (first) {
                            container.removeCallbacks(timeout)
                            Log.i(TAG,"First frame ${image.width}x${image.height}, ${icons.size} icons")
                            startAudio(p,attrs)
                        }
                    }
                }, { fail("Video decode failed",it) })
                frames = decoder
                decoder.request(0)
            }
            player.prepareAsync()
        } catch (e: Exception) { fail("Media unavailable",e) }
    }

    private fun startAudio(player: MediaPlayer, attrs: AudioAttributes) {
        try {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs).setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener {
                    if (it < 0 && media === player) stop()
                }.build()
            focus = request
            check(audio?.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
            player.start()
            container.postOnAnimation(tick)
        } catch (e: Exception) { fail("Cannot start playback",e) }
    }

    private fun fail(reason: String, error: Exception? = null) {
        Log.w(TAG,reason,error)
        stop()
        Toast.makeText(container.context,"Could not play video with audio",Toast.LENGTH_SHORT).show()
    }

    fun stop() {
        if (!active) return
        active = false
        guardUntil = 0L
        homes = 0
        lastHome = 0
        container.removeCallbacks(timeout)
        container.viewTreeObserver.removeOnPreDrawListener(layout)
        container.viewTreeObserver.removeOnWindowFocusChangeListener(windowFocus)
        toast?.cancel()
        toast = null
        val player = media
        media = null
        player?.release()
        focus?.let { audio?.abandonAudioFocusRequest(it) }
        focus = null
        container.removeCallbacks(tick)
        frames?.close()
        frames = null
        frame = null
        paint.shader = null
        shaders.clear()
        video.setEmpty()
        for (icon in icons) icon.setDrawerMovie(null)
        icons.clear()
    }
}
