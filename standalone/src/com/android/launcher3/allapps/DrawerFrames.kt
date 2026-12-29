package com.android.launcher3.allapps

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import com.android.launcher3.R
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * Independently seekable full-resolution frames, indexed by presentation time.
 * Always sample the audio clock instead of counting ticks or playing stale queued frames.
 * See standalone/tools/pack_frames.py for the file layout.
 */
internal class DrawerFrames(
    private val resources: Resources,
    private val present: (Bitmap) -> Unit,
    private val failed: (Exception) -> Unit
) {
    private val thread = HandlerThread("Drawer frames").apply { start() }
    private val worker = Handler(thread.looper)
    private val main = Handler(Looper.getMainLooper())
    private var descriptor: android.content.res.AssetFileDescriptor? = null
    private var input: FileInputStream? = null
    private var start = 0L
    private lateinit var offsets: IntArray
    private lateinit var lengths: IntArray
    private lateinit var bytes: ByteBuffer
    private val options = BitmapFactory.Options().apply {
        inMutable = true
        inScaled = false
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    private val pool = arrayOfNulls<Bitmap>(3)
    private var slot = 0
    private var rate = 0
    private var previous = -1
    private var busy = false
    @Volatile private var closed = false

    private fun FileChannel.fill(buffer: ByteBuffer, offset: Long) {
        while (buffer.hasRemaining()) {
            check(read(buffer,offset+buffer.position()) > 0) { "Incomplete frame data" }
        }
        buffer.flip()
    }

    private fun initialize() {
        val file = resources.openRawResourceFd(R.raw.ub_frames)
        descriptor = file
        val stream = FileInputStream(file.fileDescriptor)
        input = stream
        val header = ByteBuffer.allocate(8)
        stream.channel.fill(header,file.startOffset)
        val count = header.int
        rate = header.int
        check(count in 1..100000 && rate in 1..120)
        val table = ByteBuffer.allocate(count*8)
        stream.channel.fill(table,file.startOffset+8)
        start = file.startOffset+8+table.capacity()
        lengths = IntArray(count)
        offsets = IntArray(count)
        for (i in 0 until count) {
            offsets[i] = table.int
            lengths[i] = table.int
        }
        bytes = ByteBuffer.allocate(lengths.maxOrNull()!!)
    }

    fun request(positionMs: Int) {
        if (closed || busy) return
        val index = if (rate == 0) 0 else (positionMs.toLong()*rate/1000)
            .coerceIn(0L,offsets.lastIndex.toLong()).toInt()
        if (index == previous) return
        if (previous >= 0 && offsets[index] == offsets[previous]) {
            previous = index
            return
        }
        busy = true
        worker.post {
            if (closed) return@post
            try {
                if (input == null) initialize()
                bytes.clear()
                bytes.limit(lengths[index])
                input!!.channel.fill(bytes,start+offsets[index])
                options.inBitmap = pool[slot]
                val bitmap = checkNotNull(BitmapFactory.decodeByteArray(bytes.array(),0,lengths[index],options))
                pool[slot] = bitmap
                slot = (slot+1)%pool.size
                main.post {
                    if (!closed) {
                        busy = false
                        previous = index
                        present(bitmap)
                    }
                }
            } catch (e: Exception) {
                main.post { if (!closed) failed(e) }
            }
        }
    }

    fun close() {
        closed = true
        worker.post {
            runCatching { input?.close() }
            runCatching { descriptor?.close() }
            thread.quitSafely()
        }
    }
}
