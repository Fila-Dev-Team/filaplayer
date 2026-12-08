package io.nega.biniam.filaplayer.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.support.v4.media.session.MediaSessionCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import dev.jdtech.mpv.MPVLib
import io.nega.biniam.filaplayer.ui.FilaPlayerActivity

class FilaPlayerNotificationService : Service() {

    private lateinit var mediaSession: MediaSessionCompat
    private var isPlaying = true
    private var videoTitle = "Now Playing"

    private val mpvObserver = object : MPVLib.EventObserver {
        override fun eventProperty(property: String, value: Boolean) {
            if (property == "pause") {
                isPlaying = !value
                updateNotification()
            }
        }

        override fun eventProperty(property: String, value: Long) {}
        override fun eventProperty(property: String, value: Double) {}
        override fun eventProperty(property: String, value: String) {}
        override fun eventProperty(property: String) {}
        override fun event(eventId: Int) {}
    }

    override fun onCreate() {
        super.onCreate()
        mediaSession = MediaSessionCompat(this, "FilaPlayerServiceSession")
        MPVLib.addObserver(mpvObserver)
        MPVLib.observeProperty("pause", MPVLib.MPV_FORMAT_FLAG)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        videoTitle = intent?.getStringExtra("video_title") ?: videoTitle

        when (action) {
            "ACTION_PLAY" -> {
                MPVLib.setPropertyBoolean("pause", false)
                isPlaying = true
            }

            "ACTION_PAUSE" -> {
                MPVLib.setPropertyBoolean("pause", true)
                isPlaying = false
            }

            "ACTION_CLOSE" -> {
                MPVLib.setPropertyBoolean("pause", true)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        updateNotification()
        return START_STICKY
    }

    private fun updateNotification() {
        val channelId = "fila_player_playback_channel"
        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Playback Controller",
                NotificationManager.IMPORTANCE_LOW
            )
            notificationManager.createNotificationChannel(channel)
        }

        val contentIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, FilaPlayerActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val playPauseAction = if (isPlaying) {
            NotificationCompat.Action(
                android.R.drawable.ic_media_pause, "Pause",
                PendingIntent.getService(
                    this, 1,
                    Intent(
                        this,
                        FilaPlayerNotificationService::class.java
                    ).setAction("ACTION_PAUSE"),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
        } else {
            NotificationCompat.Action(
                android.R.drawable.ic_media_play, "Play",
                PendingIntent.getService(
                    this, 2,
                    Intent(
                        this,
                        FilaPlayerNotificationService::class.java
                    ).setAction("ACTION_PLAY"),
                    PendingIntent.FLAG_IMMUTABLE
                )
            )
        }

        val closeAction = NotificationCompat.Action(
            android.R.drawable.ic_menu_close_clear_cancel, "Close",
            PendingIntent.getService(
                this, 3,
                Intent(this, FilaPlayerNotificationService::class.java).setAction("ACTION_CLOSE"),
                PendingIntent.FLAG_IMMUTABLE
            )
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle(videoTitle)
            .setContentText("Playing in background")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(contentIntent)
            .addAction(playPauseAction)
            .addAction(closeAction)
            .setStyle(
                MediaStyle().setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1)
            )
            .setOngoing(isPlaying)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                1,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(1, notification)
        }
    }

    override fun onDestroy() {
        MPVLib.removeObserver(mpvObserver)
        mediaSession.release()
        super.onDestroy()
    }
}