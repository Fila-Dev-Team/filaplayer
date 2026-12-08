package io.nega.biniam.filaplayer.interceptor

import android.content.Context
import android.net.Uri
import io.nega.biniam.filaplayer.model.PlayerMediaItem

data class ResolvedMedia(
    val playbackUri: Uri,
    val mediaPath: String = playbackUri.path ?: playbackUri.toString(),
    val onRelease: (() -> Unit)? = null
)

interface MediaSourceInterceptor {
    suspend fun resolveMedia(item: PlayerMediaItem, context: Context): ResolvedMedia
}

class DefaultMediaSourceInterceptor : MediaSourceInterceptor {
    override suspend fun resolveMedia(item: PlayerMediaItem, context: Context): ResolvedMedia {
        return ResolvedMedia(
            playbackUri = item.uri,
            mediaPath = item.uri.path ?: item.uri.toString(),
            onRelease = null
        )
    }
}

object MediaSourceInterceptorRegistry {
    var interceptor: MediaSourceInterceptor = DefaultMediaSourceInterceptor()
}