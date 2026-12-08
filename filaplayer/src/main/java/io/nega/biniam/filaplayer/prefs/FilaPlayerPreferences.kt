package io.nega.biniam.filaplayer.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import io.nega.biniam.filaplayer.model.BackgroundPlaybackMode
import io.nega.biniam.filaplayer.model.PlayerOrientation
import io.nega.biniam.filaplayer.model.VideoAspect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FilaPlayerPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("fila_player_library_prefs", Context.MODE_PRIVATE)
    private val coroutineScope = CoroutineScope(Dispatchers.Main)

    val useExternalPlayer = PreferenceWrapper(prefs, "use_external_player", false, coroutineScope)
    val backgroundPlayEnabled =
        PreferenceWrapper(prefs, "player_bg_play_enabled", false, coroutineScope)
    val enableGlassPlayerControls =
        PreferenceWrapper(prefs, "enable_glass_controls", true, coroutineScope)
    val brightnessGesture = PreferenceWrapper(prefs, "brightness_gesture", true, coroutineScope)
    val volumeGesture = PreferenceWrapper(prefs, "volume_gesture", true, coroutineScope)
    val showDoubleTapOvals = PreferenceWrapper(prefs, "show_ovals", true, coroutineScope)
    val doubleTapToSeekDuration = PreferenceWrapper(prefs, "dt_seek_dur", 10, coroutineScope)
    val orientation =
        PreferenceWrapper(prefs, "orientation", PlayerOrientation.Video.name, coroutineScope)
    val defaultVideoAspect =
        PreferenceWrapper(prefs, "video_aspect", VideoAspect.Fit.name, coroutineScope)
    val backgroundPlayback =
        PreferenceWrapper(prefs, "bg_playback", BackgroundPlaybackMode.Never.name, coroutineScope)

    inner class PreferenceWrapper<T>(
        private val prefs: SharedPreferences,
        private val key: String,
        private val defaultValue: T,
        private val scope: CoroutineScope
    ) {
        private val _state = MutableStateFlow(readFromPrefs())

        fun get(): T = _state.value

        fun set(value: T) {
            writeToPrefs(value)
            _state.value = value
        }

        fun asStateFlow(): StateFlow<T> = _state.asStateFlow()

        @Composable
        fun collectAsState(): State<T> = _state.collectAsState()

        @Suppress("UNCHECKED_CAST")
        private fun readFromPrefs(): T {
            return when (defaultValue) {
                is Boolean -> prefs.getBoolean(key, defaultValue) as T
                is Int -> prefs.getInt(key, defaultValue) as T
                is Float -> prefs.getFloat(key, defaultValue) as T
                is Long -> prefs.getLong(key, defaultValue) as T
                is String -> prefs.getString(key, defaultValue) as T
                is Double -> Double.fromBits(prefs.getLong(key, defaultValue.toRawBits())) as T
                is Set<*> -> prefs.getStringSet(key, defaultValue as Set<String>) as T
                else -> defaultValue
            }
        }

        @Suppress("UNCHECKED_CAST")
        private fun writeToPrefs(value: T) {
            with(prefs.edit()) {
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Float -> putFloat(key, value)
                    is Long -> putLong(key, value)
                    is String -> putString(key, value)
                    is Double -> putLong(key, value.toRawBits())
                    is Set<*> -> putStringSet(key, value as Set<String>)
                }
                apply()
            }
        }
    }
}