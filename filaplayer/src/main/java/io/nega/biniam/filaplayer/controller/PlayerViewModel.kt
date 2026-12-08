package io.nega.biniam.filaplayer.controller

import androidx.lifecycle.ViewModel
import dev.jdtech.mpv.MPVLib
import io.nega.biniam.filaplayer.model.LoopMode
import io.nega.biniam.filaplayer.model.PlayerMediaItem
import io.nega.biniam.filaplayer.model.VideoAspect
import io.nega.biniam.filaplayer.prefs.FilaPlayerPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class PlayerViewModel(
    val preferences: FilaPlayerPreferences,
    val miniPlayerManager: MiniPlayerManager = MiniPlayerManager.default
) : ViewModel() {

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _position = MutableStateFlow(0.0)
    val position: StateFlow<Double> = _position

    private val _duration = MutableStateFlow(0.0)
    val duration: StateFlow<Double> = _duration

    private val _title = MutableStateFlow("")
    val title: StateFlow<String> = _title

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _playlist = MutableStateFlow<List<PlayerMediaItem>>(emptyList())
    val playlist: StateFlow<List<PlayerMediaItem>> = _playlist

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex

    private val _currentVideo = MutableStateFlow<PlayerMediaItem?>(null)
    val currentVideo: StateFlow<PlayerMediaItem?> = _currentVideo

    private val _loopMode = MutableStateFlow(LoopMode.NORMAL)
    val loopMode: StateFlow<LoopMode> = _loopMode

    private val _videoAspect = MutableStateFlow(VideoAspect.Fit)
    val videoAspect: StateFlow<VideoAspect> = _videoAspect

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed

    private val _abLoopA = MutableStateFlow<Double?>(null)
    val abLoopA: StateFlow<Double?> = _abLoopA

    private val _abLoopB = MutableStateFlow<Double?>(null)
    val abLoopB: StateFlow<Double?> = _abLoopB

    private val _backgroundPlayEnabled = MutableStateFlow(preferences.backgroundPlayEnabled.get())
    val backgroundPlayEnabled: StateFlow<Boolean> = _backgroundPlayEnabled

    fun toggleBackgroundPlay() {
        val newState = !_backgroundPlayEnabled.value
        _backgroundPlayEnabled.value = newState
        preferences.backgroundPlayEnabled.set(newState)
    }

    fun initPlaylist(list: List<PlayerMediaItem>, startIndex: Int) {
        _playlist.value = list
        if (list.isNotEmpty() && startIndex in list.indices) {
            _currentIndex.value = startIndex
            _currentVideo.value = list[startIndex]
        }
    }

    fun nextVideo() {
        val list = _playlist.value
        if (list.isEmpty()) return
        resetVideoSpecificStates()
        if (_loopMode.value == LoopMode.SHUFFLE) {
            _currentIndex.value = list.indices.random()
        } else {
            if (_currentIndex.value < list.size - 1) {
                _currentIndex.value++
            }
        }
        _currentVideo.value = list[_currentIndex.value]
    }

    fun prevVideo() {
        val list = _playlist.value
        if (list.isEmpty()) return
        resetVideoSpecificStates()
        if (_loopMode.value == LoopMode.SHUFFLE) {
            _currentIndex.value = list.indices.random()
        } else {
            if (_currentIndex.value > 0) {
                _currentIndex.value--
            }
        }
        _currentVideo.value = list[_currentIndex.value]
    }

    private fun resetVideoSpecificStates() {
        _abLoopA.value = null
        _abLoopB.value = null
        MPVLib.setPropertyString("ab-loop-a", "no")
        MPVLib.setPropertyString("ab-loop-b", "no")
    }

    fun toggleLoopMode() {
        _loopMode.value = when (_loopMode.value) {
            LoopMode.NORMAL -> LoopMode.REPEAT_ONE
            LoopMode.REPEAT_ONE -> LoopMode.SHUFFLE
            LoopMode.SHUFFLE -> LoopMode.NORMAL
        }
    }

    fun toggleVideoAspect() {
        _videoAspect.value = when (_videoAspect.value) {
            VideoAspect.Fit -> VideoAspect.Crop
            VideoAspect.Crop -> VideoAspect.Stretch
            VideoAspect.Stretch -> VideoAspect.Fit
        }

        when (_videoAspect.value) {
            VideoAspect.Fit -> {
                MPVLib.setPropertyBoolean("keepaspect", true)
                MPVLib.setPropertyDouble("panscan", 0.0)
            }

            VideoAspect.Crop -> {
                MPVLib.setPropertyBoolean("keepaspect", true)
                MPVLib.setPropertyDouble("panscan", 1.0)
            }

            VideoAspect.Stretch -> {
                MPVLib.setPropertyBoolean("keepaspect", false)
                MPVLib.setPropertyDouble("panscan", 0.0)
            }
        }
    }

    fun cycleSpeed() {
        val nextSpeed = when (_playbackSpeed.value) {
            0.5f -> 1.0f
            1.0f -> 1.25f
            1.25f -> 1.5f
            1.5f -> 2.0f
            else -> 0.5f
        }
        _playbackSpeed.value = nextSpeed
        MPVLib.setPropertyDouble("speed", nextSpeed.toDouble())
    }

    fun cycleABLoop() {
        val currentPos = _position.value
        if (_abLoopA.value == null) {
            _abLoopA.value = currentPos
            MPVLib.setPropertyDouble("ab-loop-a", currentPos)
        } else if (_abLoopB.value == null) {
            if (currentPos > _abLoopA.value!!) {
                _abLoopB.value = currentPos
                MPVLib.setPropertyDouble("ab-loop-b", currentPos)
            } else {
                _abLoopA.value = null
                MPVLib.setPropertyString("ab-loop-a", "no")
            }
        } else {
            _abLoopA.value = null
            _abLoopB.value = null
            MPVLib.setPropertyString("ab-loop-a", "no")
            MPVLib.setPropertyString("ab-loop-b", "no")
        }
    }

    fun setMediaTitle(title: String) {
        _title.value = title
        miniPlayerManager.title.value = title
    }

    fun setLoading(loading: Boolean) {
        _isLoading.value = loading
    }

    fun onPropertyChange(property: String, value: Boolean) {
        when (property) {
            "pause" -> {
                _isPlaying.value = !value
                miniPlayerManager.isPlaying.value = !value
            }

            "eof-reached" -> {
                if (value) handleEof()
            }
        }
    }

    private fun handleEof() {
        when (_loopMode.value) {
            LoopMode.REPEAT_ONE -> {
                seekTo(0.0)
                MPVLib.setPropertyBoolean("pause", false)
            }

            LoopMode.NORMAL -> {
                if (_currentIndex.value < _playlist.value.size - 1) {
                    nextVideo()
                }
            }

            LoopMode.SHUFFLE -> {
                nextVideo()
            }
        }
    }

    fun onPropertyChange(property: String, value: Double) {
        when (property) {
            "time-pos" -> {
                _position.value = value
                miniPlayerManager.position.value = value
                if (value > 0) _isLoading.value = false
            }

            "duration" -> {
                _duration.value = value
                miniPlayerManager.duration.value = value
                if (value > 0) _isLoading.value = false
            }
        }
    }

    fun onPropertyChange(property: String, value: Long) {}
    fun onPropertyChange(property: String, value: String) {}
    fun onEvent(eventId: Int) {}

    fun togglePlayPause() {
        val currentPause = MPVLib.getPropertyBoolean("pause") ?: false
        MPVLib.setPropertyBoolean("pause", !currentPause)
    }

    fun seekTo(positionSec: Double) {
        MPVLib.command(arrayOf("seek", positionSec.toString(), "absolute+exact"))
    }

    fun seekBy(offsetSec: Double) {
        MPVLib.command(arrayOf("seek", offsetSec.toString(), "relative+exact"))
    }
}