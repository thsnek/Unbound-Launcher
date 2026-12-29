package com.android.launcher3.allapps

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14.*
import android.opengl.EGLConfig
import android.opengl.GLES11Ext.GL_TEXTURE_EXTERNAL_OES
import android.opengl.GLES20.*
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** MediaPlayer schedules both tracks. Drain the latest video buffer on a private GL thread.
 * No window, TextureView or additional visible layer. Only one delivery can be pending. */
internal class FrameSurface(
    private val ready: (Surface) -> Unit,
    private val present: (Bitmap) -> Unit,
    private val failure: (Exception) -> Unit
) {
    private val thread = HandlerThread("Drawer frames").apply { start() }
    private val worker = Handler(thread.looper)
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var closed = false
    @Volatile private var pending = false
    private var display = EGL_NO_DISPLAY
    private var context = EGL_NO_CONTEXT
    private var target = EGL_NO_SURFACE
    private var texture: SurfaceTexture? = null
    private var output: Surface? = null

    fun start(width: Int, height: Int) {
        worker.post {
            try {
                if (!closed) setup(width,height)
            } catch (e: Exception) { errorOnMain(e) }
        }
    }

    private fun errorOnMain(e: Exception) {
        main.post { if (!closed) failure(e) }
    }

    private fun shader(type: Int, code: String) = glCreateShader(type).also {
        glShaderSource(it,code)
        glCompileShader(it)
        val result = IntArray(1)
        glGetShaderiv(it,GL_COMPILE_STATUS,result,0)
        check(result[0] == GL_TRUE) { glGetShaderInfoLog(it) }
    }

    private fun setup(w: Int, h: Int) {
        display = eglGetDisplay(EGL_DEFAULT_DISPLAY)
        check(eglInitialize(display, null,0,null,0))
        val configs = arrayOfNulls<EGLConfig>(1)
        val attributes = intArrayOf(EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,
            EGL_OPENGL_ES2_BIT,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_NONE)
        check(eglChooseConfig(display,attributes,0,configs,0,1,IntArray(1),0))
        val config = checkNotNull(configs[0])
        context = eglCreateContext(display,config,EGL_NO_CONTEXT,
            intArrayOf(EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE),0)
        target = eglCreatePbufferSurface(display,config,intArrayOf(EGL_WIDTH,w,EGL_HEIGHT,h,EGL_NONE),0)
        check(eglMakeCurrent(display,target,target,context))
        val program = glCreateProgram()
        glAttachShader(program,shader(GL_VERTEX_SHADER,"""
            attribute vec2 pos;
            uniform mat4 transform;
            varying vec2 uv;
            void main() {
                gl_Position = vec4(pos,0.,1.);
                uv = (transform * vec4(pos.x * .5 + .5, .5 - pos.y * .5, 0., 1.)).xy;
            }
        """))
        glAttachShader(program,shader(GL_FRAGMENT_SHADER,"""#extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 uv;
            uniform samplerExternalOES frame;
            void main() { gl_FragColor = vec4(texture2D(frame,uv).rgb,1.); }
        """))
        glLinkProgram(program)
        val id = IntArray(1)
        glGetProgramiv(program,GL_LINK_STATUS,id,0)
        check(id[0] == GL_TRUE) { glGetProgramInfoLog(program) }
        glUseProgram(program)
        val matrix = glGetUniformLocation(program,"transform")
        val attr = glGetAttribLocation(program,"pos")
        val vertices = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vertices.put(floatArrayOf(-1f,-1f,1f,-1f,-1f,1f,1f,1f)).rewind()
        glVertexAttribPointer(attr,2,GL_FLOAT,false,0,vertices)
        glEnableVertexAttribArray(attr)
        glViewport(0,0,w,h)
        glGenTextures(1,id,0)
        glBindTexture(GL_TEXTURE_EXTERNAL_OES,id[0])
        glTexParameteri(GL_TEXTURE_EXTERNAL_OES,GL_TEXTURE_MIN_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_EXTERNAL_OES,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
        val surfaceTexture = SurfaceTexture(id[0])
        texture = surfaceTexture
        surfaceTexture.setDefaultBufferSize(w,h)
        val pixels = ByteBuffer.allocateDirect(w*h*4)
        val buffers = Array(3) { Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888) }
        val transform = FloatArray(16)
        var index = 0
        surfaceTexture.setOnFrameAvailableListener({ input ->
            if (!closed) try {
                input.updateTexImage()
                if (!pending) {
                    input.getTransformMatrix(transform)
                    glUniformMatrix4fv(matrix,1,false,transform,0)
                    glDrawArrays(GL_TRIANGLE_STRIP,0,4)
                    pixels.rewind()
                    glReadPixels(0,0,w,h,GL_RGBA,GL_UNSIGNED_BYTE,pixels)
                    check(glGetError() == GL_NO_ERROR)
                    val image = buffers[index++ % buffers.size]
                    pixels.rewind()
                    image.copyPixelsFromBuffer(pixels)
                    pending = true
                    main.post {
                        if (!closed) present(image)
                        pending = false
                    }
                }
            } catch (e: Exception) { errorOnMain(e) }
        },worker)
        val surface = Surface(surfaceTexture)
        output = surface
        main.post { if (!closed) ready(surface) }
    }

    fun close() {
        closed = true
        worker.post {
            output?.release()
            texture?.release()
            if (display != EGL_NO_DISPLAY) {
                eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT)
                if (target != EGL_NO_SURFACE) eglDestroySurface(display,target)
                if (context != EGL_NO_CONTEXT) eglDestroyContext(display,context)
                eglReleaseThread()
                eglTerminate(display)
            }
            thread.quitSafely()
        }
    }
}
