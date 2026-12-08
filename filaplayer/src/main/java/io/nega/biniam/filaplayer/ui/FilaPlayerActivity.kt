package io.nega.biniam.filaplayer.ui

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.Window
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import dev.jdtech.mpv.MPVLib
import io.nega.biniam.filaplayer.controller.MiniPlayerManager
import io.nega.biniam.filaplayer.controller.PlayerViewModel
import io.nega.biniam.filaplayer.engine.MPVView
import io.nega.biniam.filaplayer.engine.PlayerHost
import io.nega.biniam.filaplayer.engine.PlayerObserver
import io.nega.biniam.filaplayer.interceptor.MediaSourceInterceptorRegistry
import io.nega.biniam.filaplayer.interceptor.ResolvedMedia
import io.nega.biniam.filaplayer.model.PlayerMediaItem
import io.nega.biniam.filaplayer.prefs.FilaPlayerPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FilaPlayerActivity : ComponentActivity(), PlayerHost {

    private lateinit var viewModel: PlayerViewModel
    private lateinit var mpvView: MPVView
    private lateinit var playerObserver: PlayerObserver

    private val miniPlayerManager: MiniPlayerManager = MiniPlayerManager.default
    private var currentResolvedMedia: ResolvedMedia? = null
    private var isPipMode = mutableStateOf(false)
    private var wasPlayingBeforeBackground = false

    override val context: Context get() = this
    override val hostWindow: Window get() = window
    override val audioManager: AudioManager by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    override val windowInsetsController: WindowInsetsControllerCompat
        get() = WindowCompat.getInsetsController(window, window.decorView)

    private val pipReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "fila_media_control") {
                val controlType = intent.getIntExtra("control_type", 0)
                if (controlType == 1) {
                    viewModel.togglePlayPause()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        val playerPreferences = FilaPlayerPreferences(this)
        viewModel = PlayerViewModel(playerPreferences, miniPlayerManager)

        miniPlayerManager.onClose = { finish() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleBackPress()
            }
        })

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            registerReceiver(pipReceiver, IntentFilter("fila_media_control"), RECEIVER_EXPORTED)
        }

        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        mpvView = MPVView(this)
        mpvView.initialize(filesDir.path, cacheDir.path)

        mpvView.onSurfaceReady = {
            if (wasPlayingBeforeBackground) {
                wasPlayingBeforeBackground = false
                MPVLib.setPropertyBoolean("pause", false)
            }
        }

        playerObserver = PlayerObserver(
            onPropertyChangeBool = { prop, value -> viewModel.onPropertyChange(prop, value) },
            onPropertyChangeDouble = { prop, value -> viewModel.onPropertyChange(prop, value) },
            onPropertyChangeLong = { prop, value -> viewModel.onPropertyChange(prop, value) },
            onPropertyChangeString = { prop, value -> viewModel.onPropertyChange(prop, value) },
            onEventReceived = { eventId -> viewModel.onEvent(eventId) }
        )
        MPVLib.addObserver(playerObserver)

        MPVLib.observeProperty("pause", MPVLib.MPV_FORMAT_FLAG)
        MPVLib.observeProperty("eof-reached", MPVLib.MPV_FORMAT_FLAG)
        MPVLib.observeProperty("time-pos", MPVLib.MPV_FORMAT_DOUBLE)
        MPVLib.observeProperty("duration", MPVLib.MPV_FORMAT_DOUBLE)
        MPVLib.observeProperty("vid", MPVLib.MPV_FORMAT_STRING)
        MPVLib.observeProperty("vo-configured", MPVLib.MPV_FORMAT_FLAG)
        MPVLib.observeProperty("hwdec-current", MPVLib.MPV_FORMAT_STRING)

        val json = intent.getStringExtra(EXTRA_PLAYLIST_JSON)
        val startIndex = intent.getIntExtra(EXTRA_START_INDEX, 0)

        if (!json.isNullOrEmpty()) {
            val playlist = PlayerMediaItem.fromJson(json)
            viewModel.initPlaylist(playlist, startIndex)
        }

        lifecycleScope.launch {
            viewModel.currentVideo.collect { video ->
                if (video != null) {
                    loadAndResolveMedia(video)
                }
            }
        }

        lifecycleScope.launch {
            viewModel.isPlaying.collect {
                if (isPipMode.value && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    setPictureInPictureParams(createPipParams())
                }
            }
        }

        setContent {
            MaterialTheme {
                PlayerUI(
                    viewModel = viewModel,
                    mpvView = mpvView,
                    isPipMode = isPipMode.value,
                    onEnterPip = { enterPip() },
                    onBack = { handleBackPress() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        miniPlayerManager.showMiniPlayer.value = false

        val json = intent.getStringExtra(EXTRA_PLAYLIST_JSON)
        if (json.isNullOrEmpty()) {
            MPVLib.setPropertyBoolean("pause", false)
            return
        }

        val startIndex = intent.getIntExtra(EXTRA_START_INDEX, 0)
        val playlist = PlayerMediaItem.fromJson(json)
        val requestedVideo = playlist.getOrNull(startIndex)
        val currentVideo = viewModel.currentVideo.value

        if (requestedVideo != null && currentVideo?.uri == requestedVideo.uri) {
            MPVLib.setPropertyBoolean("pause", false)
        } else {
            runCatching { MPVLib.command(arrayOf("stop")) }
            viewModel.initPlaylist(playlist, startIndex)
        }
    }

    private fun handleBackPress() {
        if (viewModel.backgroundPlayEnabled.value) {
            miniPlayerManager.showMiniPlayer.value = true
            val startMain = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(startMain)
        } else {
            finish()
        }
    }

    private fun loadAndResolveMedia(video: PlayerMediaItem) {
        viewModel.setLoading(true)

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                runCatching { MPVLib.command(arrayOf("stop")) }
                currentResolvedMedia?.onRelease?.invoke()
                currentResolvedMedia = null

                val resolved = MediaSourceInterceptorRegistry.interceptor.resolveMedia(
                    video,
                    this@FilaPlayerActivity
                )
                currentResolvedMedia = resolved

                withContext(Dispatchers.Main) {
                    viewModel.setMediaTitle(video.title)
                    MPVLib.command(arrayOf("loadfile", resolved.mediaPath))
                    MPVLib.setPropertyBoolean("pause", false)
                    viewModel.setLoading(false)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    viewModel.setLoading(false)
                    Toast.makeText(
                        this@FilaPlayerActivity,
                        "Error resolving media: ${e.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            enterPictureInPictureMode(createPipParams())
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun createPipParams(): PictureInPictureParams {
        val isPlaying = viewModel.isPlaying.value
        val playPauseIcon = Icon.createWithResource(
            this,
            if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        )

        val playPauseAction = RemoteAction(
            playPauseIcon, "Play/Pause", "Play/Pause",
            PendingIntent.getBroadcast(
                this, 1,
                Intent("fila_media_control").putExtra("control_type", 1),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        )

        return PictureInPictureParams.Builder()
            .setActions(listOf(playPauseAction))
            .build()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isPipMode.value = isInPictureInPictureMode
    }

    override fun onStart() {
        super.onStart()
        miniPlayerManager.showMiniPlayer.value = false
    }

    override fun onPause() {
        super.onPause()
        if (!isPipMode.value && !viewModel.backgroundPlayEnabled.value) {
            val currentlyPlaying = viewModel.isPlaying.value
            wasPlayingBeforeBackground = currentlyPlaying
            if (currentlyPlaying) {
                MPVLib.setPropertyBoolean("pause", true)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isFinishing && !isPipMode.value) {
            if (viewModel.backgroundPlayEnabled.value) {
                MPVLib.setPropertyString("vid", "no")
            } else {
                MPVLib.setPropertyBoolean("pause", true)
            }
        }
    }

    override fun requestAudioFocus(): Boolean = true
    override fun abandonAudioFocus() {}

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            unregisterReceiver(pipReceiver)
        }
        windowInsetsController.show(WindowInsetsCompat.Type.statusBars())
        miniPlayerManager.showMiniPlayer.value = false
        MPVLib.removeObserver(playerObserver)
        runCatching { MPVLib.command(arrayOf("quit")) }
        runCatching { MPVLib.destroy() }
        currentResolvedMedia?.onRelease?.invoke()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_PLAYLIST_JSON = "extra_player_media_playlist_json"
        const val EXTRA_START_INDEX = "extra_player_start_index"

        fun createIntent(
            context: Context,
            playlist: List<PlayerMediaItem>,
            startIndex: Int = 0
        ): Intent {
            return Intent(context, FilaPlayerActivity::class.java).apply {
                putExtra(EXTRA_PLAYLIST_JSON, PlayerMediaItem.toJson(playlist))
                putExtra(EXTRA_START_INDEX, startIndex)
                flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        }
    }
}