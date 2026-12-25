package com.novahub.emulator.ui.components

import android.opengl.GLSurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Android-owned OpenGL ES surface used as NovaHub's initial graphics host.
 * This validates GPU surface creation; it is not an X11/Wayland bridge for Wine.
 */
@Composable
fun GameRenderSurface(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            GLSurfaceView(context).apply {
                setEGLContextClientVersion(2)
                preserveEGLContextOnPause = true
                setRenderer(object : GLSurfaceView.Renderer {
                    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                        gl?.glClearColor(0.025f, 0.04f, 0.065f, 1f)
                    }

                    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                        gl?.glViewport(0, 0, width, height)
                    }

                    override fun onDrawFrame(gl: GL10?) {
                        gl?.glClear(GL10.GL_COLOR_BUFFER_BIT or GL10.GL_DEPTH_BUFFER_BIT)
                    }
                })
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            }
        },
        update = { it.onResume() }
    )
}
