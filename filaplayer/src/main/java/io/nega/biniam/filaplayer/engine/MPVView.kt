package io.nega.biniam.filaplayer.engine

import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import dev.jdtech.mpv.MPVLib

class MPVView(context: Context, attrs: AttributeSet? = null) : SurfaceView(context, attrs),
    SurfaceHolder.Callback {

    private val TAG = "FILA_MPV_VIEW"
    private var isEngineInitialized = false
    var isExiting = false

    private var attachedSurface: Surface? = null
    private var lastWidth = 0
    private var lastHeight = 0

    var onSurfaceReady: (() -> Unit)? = null

    init {
        holder.addCallback(this)
    }

    fun initialize(configDir: String, cacheDir: String) {
        if (isEngineInitialized) return

        runCatching {
            MPVLib.create(context)
            MPVLib.setOptionString("config", "yes")
            MPVLib.setOptionString("config-dir", configDir)
            MPVLib.setOptionString("hwdec", "auto-copy")
            MPVLib.setOptionString("vo", "gpu")
            MPVLib.setOptionString("gpu-context", "android")
            MPVLib.setPropertyBoolean("keep-open", true)
            MPVLib.setOptionString("tls-verify", "yes")

            MPVLib.init()
            isEngineInitialized = true
        }.onFailure {
            Log.e(TAG, "Failed to initialize MPVLib", it)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {}

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        if (!holder.surface.isValid || width <= 0 || height <= 0) return

        runCatching {
            val currentSurface = holder.surface
            val isNewSurface = attachedSurface != currentSurface

            if (isNewSurface) {
                attachedSurface = currentSurface
                MPVLib.attachSurface(currentSurface)
                MPVLib.setPropertyString("vid", "auto")
            }

            if (lastWidth != width || lastHeight != height) {
                lastWidth = width
                lastHeight = height
                MPVLib.setPropertyString("android-surface-size", "${width}x$height")
            }

            if (isNewSurface) {
                onSurfaceReady?.invoke()
            }
        }.onFailure {
            Log.e(TAG, "surfaceChanged: Error attaching surface", it)
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        runCatching {
            attachedSurface = null
            lastWidth = 0
            lastHeight = 0
            MPVLib.setPropertyString("vid", "no")
            MPVLib.detachSurface()
        }.onFailure {
            Log.e(TAG, "surfaceDestroyed: Error detaching surface", it)
        }
    }
}