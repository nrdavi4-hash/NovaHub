package com.novahub.emulator.core

import android.content.Context
import android.graphics.PixelFormat
import android.view.SurfaceHolder
import android.view.SurfaceView

/**
 * App-owned Android rendering target.
 *
 * The native renderer is called only while the Surface is valid. This class
 * deliberately renders a diagnostic frame; it is not a Windows game runtime.
 */
class NativeGameSurfaceView(
    context: Context,
    private val onStatus: (String) -> Unit = {}
) : SurfaceView(context), SurfaceHolder.Callback {

    init {
        holder.setFormat(PixelFormat.RGBA_8888)
        holder.addCallback(this)
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        renderDiagnosticFrame(holder)
    }

    override fun surfaceChanged(
        holder: SurfaceHolder,
        format: Int,
        width: Int,
        height: Int
    ) {
        renderDiagnosticFrame(holder)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        onStatus("Superfície Android pausada.")
    }

    private fun renderDiagnosticFrame(holder: SurfaceHolder) {
        if (!holder.surface.isValid) {
            onStatus("Aguardando superfície Android...")
            return
        }

        val rendered = NativeEngine.renderSurface(holder.surface)
        onStatus(
            if (rendered) {
                "Renderização nativa ativa • ANativeWindow"
            } else {
                "Biblioteca nativa indisponível ou falha ao desenhar."
            }
        )
    }
}
