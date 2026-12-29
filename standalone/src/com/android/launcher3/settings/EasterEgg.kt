package com.android.launcher3.settings

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.os.SystemClock
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Fullscreen 10x14 tactile dot-matrix Easter egg for Unbound.
 *
 * - Tap to pulse ripples and unbind/rejoin the Unbound emblem.
 * - Drag to paint glowing trails and waves across the matrix.
 * - Double-tap to cycle visual modes (Emblem, Kinetic Loop, Matrix Waves).
 * - Long-press to toggle playable Dot-Matrix Snake (swipe to steer).
 */
class EasterEgg : Activity() {
    private lateinit var matrixView: DotMatrixView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setDecorFitsSystemWindows(false)
        matrixView = DotMatrixView(this)
        setContentView(matrixView)
        configureImmersiveWindow()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) configureImmersiveWindow()
    }

    override fun onResume() {
        super.onResume()
        matrixView.setRunning(true)
    }

    override fun onPause() {
        matrixView.setRunning(false)
        super.onPause()
    }

    private fun configureImmersiveWindow() {
        window.insetsController?.let { controller ->
            controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
            controller.systemBarsBehavior =
                WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}

private class DotMatrixView(context: Context) : View(context) {
    private companion object {
        const val COLS = 10
        const val ROWS = 14
        const val COUNT = COLS * ROWS

        const val BG_COLOR = 0xFF121218.toInt()
        const val UNLIT_COLOR = 0xFF2D2D37.toInt()
        const val WHITE_COLOR = 0xFFFFFFFF.toInt()
        const val PURPLE_COLOR = 0xFFA88CFF.toInt()

        const val UNLIT_RATIO = 0.484f
        const val LIT_RATIO = 0.806f
        const val UNLIT_CORNER = 0.25f
        const val LIT_CORNER = 0.20f

        const val MODE_EMBLEM = 0
        const val MODE_KINETIC = 1
        const val MODE_WAVES = 2
        const val MODE_SNAKE = 3

        val HERO = parsePattern(
            "..........",
            "..........",
            "..........",
            "..WW..PP..",
            ".WWWWPPPP.",
            "W........P",
            "W........P",
            "W........P",
            "WW..WP..PP",
            "..WWWPPP..",
            "..........",
            "..........",
            "..........",
            ".........."
        )

        val UNBOUND = parsePattern(
            "..........",
            "..........",
            "..........",
            "..........",
            ".WWW..PPP.",
            "WW......PP",
            "W........P",
            "W........P",
            "WW......PP",
            ".WWW..PPP.",
            "..........",
            "..........",
            "..........",
            ".........."
        )

        val RING = parsePattern(
            "..........",
            "..........",
            "..WW..PP..",
            ".W..WW..P.",
            "W........P",
            "W........P",
            "W........P",
            "W........P",
            "W........P",
            "W........P",
            ".W..WW..P.",
            "..WW..PP..",
            "..........",
            ".........."
        )

        fun parsePattern(vararg rows: String): ByteArray {
            val out = ByteArray(COUNT)
            for (r in 0 until ROWS) {
                val line = rows[r]
                for (c in 0 until COLS) {
                    out[r * COLS + c] = when (line[c]) {
                        'W' -> 1
                        'P' -> 2
                        else -> 0
                    }
                }
            }
            return out
        }
    }

    private data class Ripple(
        val cx: Float,
        val cy: Float,
        val startMs: Long,
        val speed: Float = 11.5f,
        val width: Float = 1.6f,
        val durationMs: Long = 1200L,
        val tint: Int = 0 // 0 = auto by column, 1 = white, 2 = purple
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rect = RectF()

    // Per-cell spring-smoothed display state
    private val level = FloatArray(COUNT)
    private val velocity = FloatArray(COUNT)
    private val tintMix = FloatArray(COUNT) // 0 = white, 1 = purple
    private val trail = FloatArray(COUNT)

    // Pre-allocated target buffers for each frame
    private val targetLevel = FloatArray(COUNT)
    private val targetTint = FloatArray(COUNT)

    private val ripples = ArrayList<Ripple>(8)

    private var pitch = 0f
    private var originX = 0f
    private var originY = 0f
    private var insetLeft = 0
    private var insetTop = 0
    private var insetRight = 0
    private var insetBottom = 0

    private var running = false
    private var lastFrameMs = 0L
    private var elapsedSec = 0f
    private var mode = MODE_EMBLEM
    private var unboundToggled = false
    private var lastTouchedCell = -1
    private var dragging = false

    // Snake state
    private val snake = ArrayDeque<Int>()
    private val dirQueue = ArrayDeque<Int>()
    private var snakeDir = 1 // 0=up, 1=right, 2=down, 3=left
    private var foodCell = -1
    private var snakeAccum = 0f
    private var snakeDeadTimer = 0f
    private var swipeStartX = 0f
    private var swipeStartY = 0f

    private val frameCallback = object : Runnable {
        override fun run() {
            if (!running) return
            val now = SystemClock.uptimeMillis()
            val dt = if (lastFrameMs == 0L) 1f / 60f
            else ((now - lastFrameMs) / 1000f).coerceIn(0.001f, 0.05f)
            lastFrameMs = now
            step(now, dt)
            invalidate()
            postOnAnimation(this)
        }
    }

    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            if (mode == MODE_SNAKE) return true
            val col = toCol(e.x)
            val row = toRow(e.y)
            addRipple(col, row, speed = 13f, width = 1.7f, durationMs = 1100L)
            if (mode == MODE_EMBLEM) {
                unboundToggled = !unboundToggled
            }
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            val col = toCol(e.x)
            val row = toRow(e.y)
            if (mode == MODE_SNAKE) {
                switchMode(MODE_EMBLEM, col, row)
            } else {
                switchMode((mode + 1) % 3, col, row)
            }
            performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            return true
        }

        override fun onLongPress(e: MotionEvent) {
            val col = toCol(e.x)
            val row = toRow(e.y)
            if (mode == MODE_SNAKE) {
                switchMode(MODE_EMBLEM, col, row)
            } else {
                startSnake(col, row)
            }
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    })

    init {
        setBackgroundColor(BG_COLOR)
        isHapticFeedbackEnabled = true
        for (i in 0 until COUNT) {
            tintMix[i] = if (i % COLS < COLS / 2) 0f else 1f
        }
        setOnApplyWindowInsetsListener { _, insets ->
            val safe = insets.getInsets(
                WindowInsets.Type.displayCutout() or WindowInsets.Type.systemBars()
            )
            insetLeft = safe.left
            insetTop = safe.top
            insetRight = safe.right
            insetBottom = safe.bottom
            computeGridBounds(width, height)
            insets
        }
        // Subtle entrance ignition ripple from center
        addRipple(
            cx = (COLS - 1) / 2f,
            cy = (ROWS - 1) / 2f,
            speed = 12f,
            width = 2.0f,
            durationMs = 1200L
        )
    }

    fun setRunning(active: Boolean) {
        if (running == active) return
        running = active
        removeCallbacks(frameCallback)
        if (active) {
            lastFrameMs = 0L
            postOnAnimation(frameCallback)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestApplyInsets()
        setRunning(true)
    }

    override fun onDetachedFromWindow() {
        setRunning(false)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeGridBounds(w, h)
    }

    private fun computeGridBounds(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val padX = w * 0.07f
        val padY = h * 0.08f
        val availW = max(1f, w - insetLeft - insetRight - padX * 2f)
        val availH = max(1f, h - insetTop - insetBottom - padY * 2f)
        pitch = min(availW / COLS, availH / ROWS)
        val gridW = pitch * COLS
        val gridH = pitch * ROWS
        originX = insetLeft + (w - insetLeft - insetRight - gridW) / 2f
        originY = insetTop + (h - insetTop - insetBottom - gridH) / 2f
    }

    private fun toCol(x: Float): Float =
        if (pitch > 0f) ((x - originX) / pitch - 0.5f).coerceIn(0f, (COLS - 1).toFloat())
        else (COLS - 1) / 2f

    private fun toRow(y: Float): Float =
        if (pitch > 0f) ((y - originY) / pitch - 0.5f).coerceIn(0f, (ROWS - 1).toFloat())
        else (ROWS - 1) / 2f

    private fun addRipple(
        cx: Float,
        cy: Float,
        speed: Float = 11.5f,
        width: Float = 1.6f,
        durationMs: Long = 1100L,
        tint: Int = 0
    ) {
        if (ripples.size >= 8) ripples.removeAt(0)
        ripples.add(Ripple(cx, cy, SystemClock.uptimeMillis(), speed, width, durationMs, tint))
    }

    private fun switchMode(newMode: Int, cx: Float, cy: Float) {
        mode = newMode
        unboundToggled = false
        trail.fill(0f)
        addRipple(cx, cy, speed = 15f, width = 2.1f, durationMs = 1000L)
    }

    private fun startSnake(cx: Float, cy: Float) {
        mode = MODE_SNAKE
        trail.fill(0f)
        snake.clear()
        dirQueue.clear()
        snakeDir = 1
        snakeAccum = 0f
        snakeDeadTimer = 0f
        val startRow = ROWS / 2
        snake.addFirst(startRow * COLS + 2)
        snake.addFirst(startRow * COLS + 3)
        snake.addFirst(startRow * COLS + 4)
        spawnFood()
        addRipple(cx, cy, speed = 15f, width = 1.8f, durationMs = 900L, tint = 2)
    }

    private fun spawnFood() {
        val occupied = BooleanArray(COUNT)
        for (cell in snake) occupied[cell] = true
        var free = 0
        for (i in 0 until COUNT) if (!occupied[i]) free++
        if (free == 0) {
            foodCell = -1
            return
        }
        var pick = Random.nextInt(free)
        for (i in 0 until COUNT) {
            if (!occupied[i]) {
                if (pick == 0) {
                    foodCell = i
                    return
                }
                pick--
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestures.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dragging = true
                swipeStartX = event.x
                swipeStartY = event.y
                lastTouchedCell = -1
                if (mode != MODE_SNAKE) paintTouchCell(event.x, event.y, haptic = false)
            }
            MotionEvent.ACTION_MOVE -> {
                if (mode == MODE_SNAKE) {
                    val dx = event.x - swipeStartX
                    val dy = event.y - swipeStartY
                    val threshold = max(24f, pitch * 0.65f)
                    if (abs(dx) >= threshold || abs(dy) >= threshold) {
                        val nextDir = if (abs(dx) > abs(dy)) {
                            if (dx > 0f) 1 else 3
                        } else {
                            if (dy > 0f) 2 else 0
                        }
                        queueSnakeDirection(nextDir)
                        swipeStartX = event.x
                        swipeStartY = event.y
                    }
                } else if (dragging) {
                    paintTouchCell(event.x, event.y, haptic = true)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                lastTouchedCell = -1
            }
        }
        return true
    }

    private fun queueSnakeDirection(nextDir: Int) {
        val reference = dirQueue.peekLast() ?: snakeDir
        // Disallow reversing directly into self or repeating current direction
        if (nextDir == reference || (nextDir + 2) % 4 == reference) return
        if (dirQueue.size < 2) {
            dirQueue.addLast(nextDir)
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    private fun paintTouchCell(x: Float, y: Float, haptic: Boolean) {
        if (pitch <= 0f) return
        val c = ((x - originX) / pitch).toInt()
        val r = ((y - originY) / pitch).toInt()
        if (c !in 0 until COLS || r !in 0 until ROWS) return
        val idx = r * COLS + c
        trail[idx] = 1f
        if (idx != lastTouchedCell) {
            lastTouchedCell = idx
            if (haptic) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            // Soft neighboring glow while dragging
            if (c > 0) trail[idx - 1] = max(trail[idx - 1], 0.45f)
            if (c + 1 < COLS) trail[idx + 1] = max(trail[idx + 1], 0.45f)
            if (r > 0) trail[idx - COLS] = max(trail[idx - COLS], 0.45f)
            if (r + 1 < ROWS) trail[idx + COLS] = max(trail[idx + COLS], 0.45f)
        }
    }

    private fun step(nowMs: Long, dt: Float) {
        elapsedSec += dt
        targetLevel.fill(0f)
        for (i in 0 until COUNT) {
            targetTint[i] = if (i % COLS < COLS / 2) 0f else 1f
        }

        // Decay finger paint trail
        val trailDecay = dt * 1.45f
        for (i in 0 until COUNT) {
            if (trail[i] > 0f) trail[i] = max(0f, trail[i] - trailDecay)
        }

        when (mode) {
            MODE_EMBLEM -> {
                val pattern = if (unboundToggled) UNBOUND else HERO
                applyPattern(pattern)
                // Gentle calm ambient shimmer across lit tiles
                for (i in 0 until COUNT) {
                    if (pattern[i] != 0.toByte()) {
                        val c = i % COLS
                        val r = i / COLS
                        val breath = 0.94f + 0.06f * sin(elapsedSec * 2.1f - (c + r) * 0.35f)
                        targetLevel[i] = breath
                    }
                }
            }
            MODE_KINETIC -> {
                val phase = (elapsedSec % 9f)
                val pattern = when {
                    phase < 3.0f -> HERO
                    phase < 6.0f -> UNBOUND
                    else -> RING
                }
                applyPattern(pattern)
                val scanRow = ((elapsedSec * 4.5f) % (ROWS + 4)) - 2f
                for (r in 0 until ROWS) {
                    val band = max(0f, 1f - abs(r - scanRow) * 0.7f)
                    if (band > 0.01f) {
                        for (c in 0 until COLS) {
                            val idx = r * COLS + c
                            if (pattern[idx] == 0.toByte()) {
                                targetLevel[idx] = max(targetLevel[idx], band * 0.38f)
                            }
                        }
                    }
                }
            }
            MODE_WAVES -> {
                for (r in 0 until ROWS) {
                    for (c in 0 until COLS) {
                        val idx = r * COLS + c
                        val nx = c - (COLS - 1) / 2f
                        val ny = r - (ROWS - 1) / 2f
                        val dist = hypot(nx, ny)
                        val w1 = sin(dist * 0.95f - elapsedSec * 3.4f)
                        val w2 = cos(nx * 0.7f + ny * 0.45f + elapsedSec * 2.1f)
                        val combined = (w1 + w2) * 0.5f
                        if (combined > 0.22f) {
                            targetLevel[idx] = ((combined - 0.22f) / 0.78f).coerceIn(0f, 1f)
                        }
                        targetTint[idx] = if (sin(nx * 0.45f - elapsedSec * 1.1f) >= 0f) 1f else 0f
                    }
                }
            }
            MODE_SNAKE -> stepSnake(dt)
        }

        // Overlay active ripples
        val it = ripples.iterator()
        while (it.hasNext()) {
            val rp = it.next()
            val age = nowMs - rp.startMs
            if (age >= rp.durationMs) {
                it.remove()
                continue
            }
            val progress = age / rp.durationMs.toFloat()
            val radius = (age / 1000f) * rp.speed
            val fade = (1f - progress) * (1f - progress)
            for (r in 0 until ROWS) {
                for (c in 0 until COLS) {
                    val d = hypot(c - rp.cx, r - rp.cy)
                    val delta = abs(d - radius)
                    if (delta < rp.width) {
                        val ring = cos((delta / rp.width) * (Math.PI.toFloat() * 0.5f)) * fade
                        val idx = r * COLS + c
                        if (ring > targetLevel[idx]) {
                            targetLevel[idx] = ring
                            if (rp.tint == 1) targetTint[idx] = 0f
                            else if (rp.tint == 2) targetTint[idx] = 1f
                        }
                    }
                }
            }
        }

        // Overlay interactive finger trail
        if (mode != MODE_SNAKE) {
            for (i in 0 until COUNT) {
                if (trail[i] > targetLevel[i]) {
                    targetLevel[i] = trail[i]
                }
            }
        }

        // Critically/slightly underdamped spring per cell for tactile pop
        val stiffness = 190f
        val damping = 21f
        val tintRate = min(1f, dt * 12f)
        for (i in 0 until COUNT) {
            val force = (targetLevel[i] - level[i]) * stiffness - velocity[i] * damping
            velocity[i] += force * dt
            level[i] = (level[i] + velocity[i] * dt).coerceIn(0f, 1.08f)
            tintMix[i] += (targetTint[i] - tintMix[i]) * tintRate
        }
    }

    private fun applyPattern(pattern: ByteArray) {
        for (i in 0 until COUNT) {
            when (pattern[i].toInt()) {
                1 -> {
                    targetLevel[i] = 1f
                    targetTint[i] = 0f
                }
                2 -> {
                    targetLevel[i] = 1f
                    targetTint[i] = 1f
                }
            }
        }
    }

    private fun stepSnake(dt: Float) {
        if (snakeDeadTimer > 0f) {
            snakeDeadTimer -= dt
            applyPattern(HERO)
            if (snakeDeadTimer <= 0f) {
                startSnake((COLS - 1) / 2f, (ROWS - 1) / 2f)
            }
            return
        }

        val stepInterval = max(0.115f, 0.21f - (snake.size - 3) * 0.004f)
        snakeAccum += dt
        while (snakeAccum >= stepInterval) {
            snakeAccum -= stepInterval
            if (dirQueue.isNotEmpty()) snakeDir = dirQueue.removeFirst()
            val head = snake.peekFirst() ?: break
            var hr = head / COLS
            var hc = head % COLS
            when (snakeDir) {
                0 -> hr = (hr - 1 + ROWS) % ROWS
                1 -> hc = (hc + 1) % COLS
                2 -> hr = (hr + 1) % ROWS
                3 -> hc = (hc - 1 + COLS) % COLS
            }
            val next = hr * COLS + hc
            val willEat = next == foodCell
            val tail = snake.peekLast()
            val hitSelf = snake.any { it == next && (willEat || it != tail) }
            if (hitSelf) {
                snakeDeadTimer = 1.15f
                addRipple(hc.toFloat(), hr.toFloat(), speed = 16f, width = 2.2f, durationMs = 1000L, tint = 2)
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                break
            }
            snake.addFirst(next)
            if (willEat) {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                addRipple(hc.toFloat(), hr.toFloat(), speed = 15f, width = 1.5f, durationMs = 750L, tint = 2)
                spawnFood()
            } else {
                snake.removeLast()
            }
        }

        // Render snake (white, with subtle lavender accent on tail fade) + pulsing lavender food
        var index = 0
        for (cell in snake) {
            targetLevel[cell] = if (index == 0) 1f else 0.92f
            targetTint[cell] = if (index == 0) 0f else 0.08f
            index++
        }
        if (foodCell in 0 until COUNT) {
            targetLevel[foodCell] = 0.88f + 0.12f * sin(elapsedSec * 7f)
            targetTint[foodCell] = 1f
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(BG_COLOR)
        if (pitch <= 0f) return

        val unlitSize = pitch * UNLIT_RATIO
        val litSize = pitch * LIT_RATIO

        for (r in 0 until ROWS) {
            val cy = originY + (r + 0.5f) * pitch
            val rowOffset = r * COLS
            for (c in 0 until COLS) {
                val idx = rowOffset + c
                val lv = level[idx]
                val clamped = lv.coerceIn(0f, 1f)
                val size = unlitSize + (litSize - unlitSize) * lv
                val half = size * 0.5f
                val corner = size * (UNLIT_CORNER + (LIT_CORNER - UNLIT_CORNER) * clamped)
                val cx = originX + (c + 0.5f) * pitch

                val litColor = blendColor(WHITE_COLOR, PURPLE_COLOR, tintMix[idx].coerceIn(0f, 1f))
                paint.color = blendColor(UNLIT_COLOR, litColor, clamped)

                rect.set(cx - half, cy - half, cx + half, cy + half)
                canvas.drawRoundRect(rect, corner, corner, paint)
            }
        }
    }

    private fun blendColor(from: Int, to: Int, t: Float): Int {
        if (t <= 0.001f) return from
        if (t >= 0.999f) return to
        val r = (Color.red(from) + (Color.red(to) - Color.red(from)) * t + 0.5f).toInt()
        val g = (Color.green(from) + (Color.green(to) - Color.green(from)) * t + 0.5f).toInt()
        val b = (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t + 0.5f).toInt()
        return Color.rgb(r, g, b)
    }
}
