package io.nega.biniam.filaplayer.engine

import android.content.Context
import android.media.AudioManager
import android.view.Window
import androidx.core.view.WindowInsetsControllerCompat

interface PlayerHost {
    val context: Context
    val windowInsetsController: WindowInsetsControllerCompat
    val audioManager: AudioManager
    val hostWindow: Window

    fun requestAudioFocus(): Boolean
    fun abandonAudioFocus()
}