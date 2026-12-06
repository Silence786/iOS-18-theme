package com.glassos.wallpaper

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.os.PowerManager
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import com.glassos.GlassApp
import com.glassos.glass.GlassShaders
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class GlassLiveWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = GlassLiveEngine()

    inner class GlassLiveEngine : Engine() {
        private var glView: WallpaperGLSurfaceView? = null
        private var renderer: GlassLiveRenderer? = null

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            val app = applicationContext as? GlassApp
            renderer = GlassLiveRenderer(app)
            glView = WallpaperGLSurfaceView(surfaceHolder).apply {
                setEGLContextClientVersion(3)
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            if (visible) {
                glView?.onResume()
                glView?.renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            } else {
                glView?.renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                glView?.onPause()
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int
        ) {
            renderer?.pageOffsetX = xOffset - 0.5f
            renderer?.pageOffsetY = yOffset - 0.5f
        }

        override fun onDestroy() {
            super.onDestroy()
            glView?.onDestroyView()
        }

        private inner class WallpaperGLSurfaceView(
            private val targetHolder: SurfaceHolder
        ) : GLSurfaceView(this@GlassLiveWallpaperService) {
            override fun getHolder(): SurfaceHolder = targetHolder
            fun onDestroyView() = super.onDetachedFromWindow()
        }
    }

    private class GlassLiveRenderer(private val app: GlassApp?) : GLSurfaceView.Renderer {
        @Volatile
        var pageOffsetX: Float = 0f

        @Volatile
        var pageOffsetY: Float = 0f

        private var programMesh = 0
        private var programAurora = 0
        private var programBubbles = 0
        private var startTimeNs = System.nanoTime()
        private var lastFrameNs = 0L

        private val quadBuffer: FloatBuffer = ByteBuffer.allocateDirect(16 * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(
                floatArrayOf(
                    -1f, -1f, 0f, 0f,
                    1f, -1f, 1f, 0f,
                    -1f, 1f, 0f, 1f,
                    1f, 1f, 1f, 1f
                )
            ).apply { position(0) }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            programMesh = compileProgram(GlassShaders.VERTEX_SHADER_ES3, GlassShaders.MESH_GRADIENT_FRAG_ES3)
            programAurora = compileProgram(GlassShaders.VERTEX_SHADER_ES3, GlassShaders.AURORA_FRAG_ES3)
            programBubbles = compileProgram(GlassShaders.VERTEX_SHADER_ES3, GlassShaders.GLASS_BUBBLES_FRAG_ES3)
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            GLES30.glViewport(0, 0, width, height)
        }

        override fun onDrawFrame(gl: GL10?) {
            val snap = app?.container?.settingsStore?.snapshot?.value
            val pm = app?.getSystemService(PowerManager::class.java)
            val targetFps = if (pm?.isPowerSaveMode == true) 30 else (snap?.liveWallpaperFps ?: 60)
            val minFrameNs = 1_000_000_000L / targetFps.coerceIn(15, 60)
            val now = System.nanoTime()
            if (lastFrameNs != 0L && (now - lastFrameNs) < minFrameNs) {
                val sleepMs = (minFrameNs - (now - lastFrameNs)) / 1_000_000L
                if (sleepMs > 0) Thread.sleep(sleepMs)
            }
            lastFrameNs = System.nanoTime()

            val t = (lastFrameNs - startTimeNs) / 1_000_000_000f
            val mode = snap?.liveWallpaperMode ?: "mesh_gradient"
            val prog = when (mode) {
                "aurora" -> programAurora
                "glass_bubbles" -> programBubbles
                else -> programMesh
            }

            GLES30.glUseProgram(prog)
            GLES30.glUniform1f(GLES30.glGetUniformLocation(prog, "uTime"), t)
            GLES30.glUniform2f(
                GLES30.glGetUniformLocation(prog, "uOffset"),
                pageOffsetX * (snap?.liveWallpaperParallax ?: 0.6f),
                pageOffsetY * (snap?.liveWallpaperParallax ?: 0.6f)
            )
            val tilt = app?.container?.glassEngine?.tilt?.value
            GLES30.glUniform2f(GLES30.glGetUniformLocation(prog, "uTilt"), tilt?.x ?: 0f, tilt?.y ?: 0f)
            GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uColorA"), 0.04f, 0.52f, 1.0f)
            GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uColorB"), 0.75f, 0.35f, 0.95f)
            GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uColorC"), 0.19f, 0.82f, 0.35f)
            GLES30.glUniform3f(GLES30.glGetUniformLocation(prog, "uColorD"), 0.05f, 0.08f, 0.18f)

            quadBuffer.position(0)
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, quadBuffer)
            quadBuffer.position(2)
            GLES30.glEnableVertexAttribArray(1)
            GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, quadBuffer)

            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        }

        private fun compileProgram(vertSrc: String, fragSrc: String): Int {
            val vs = GLES30.glCreateShader(GLES30.GL_VERTEX_SHADER).also {
                GLES30.glShaderSource(it, vertSrc)
                GLES30.glCompileShader(it)
            }
            val fs = GLES30.glCreateShader(GLES30.GL_FRAGMENT_SHADER).also {
                GLES30.glShaderSource(it, fragSrc)
                GLES30.glCompileShader(it)
            }
            return GLES30.glCreateProgram().also {
                GLES30.glAttachShader(it, vs)
                GLES30.glAttachShader(it, fs)
                GLES30.glLinkProgram(it)
            }
        }
    }
}
