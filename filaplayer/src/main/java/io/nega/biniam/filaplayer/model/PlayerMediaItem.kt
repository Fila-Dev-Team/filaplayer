package io.nega.biniam.filaplayer.model

import android.net.Uri
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class PlayerMediaItem(
    val uri: Uri,
    val title: String = "",
    val subtitle: String? = null,
    val artworkUri: Uri? = null,
    val headers: Map<String, String> = emptyMap(),
    val extraParams: Map<String, String> = emptyMap()
) {
    constructor(
        path: String,
        title: String = "",
        subtitle: String? = null,
        artworkUri: Uri? = null,
        headers: Map<String, String> = emptyMap(),
        extraParams: Map<String, String> = emptyMap()
    ) : this(Uri.parse(path), title, subtitle, artworkUri, headers, extraParams)

    companion object {
        private val gson = Gson()

        fun toJson(items: List<PlayerMediaItem>): String {
            val list = items.map {
                SerializableMediaItem(
                    uri = it.uri.toString(),
                    title = it.title,
                    subtitle = it.subtitle,
                    artworkUri = it.artworkUri?.toString(),
                    extraParams = it.extraParams
                )
            }
            return gson.toJson(list)
        }

        fun fromJson(json: String): List<PlayerMediaItem> {
            val type = object : TypeToken<List<SerializableMediaItem>>() {}.type
            val list: List<SerializableMediaItem> = gson.fromJson(json, type) ?: emptyList()
            return list.map {
                PlayerMediaItem(
                    uri = Uri.parse(it.uri),
                    title = it.title,
                    subtitle = it.subtitle,
                    artworkUri = it.artworkUri?.let { art -> Uri.parse(art) },
                    extraParams = it.extraParams
                )
            }
        }
    }
}

private data class SerializableMediaItem(
    val uri: String,
    val title: String,
    val subtitle: String?,
    val artworkUri: String?,
    val extraParams: Map<String, String> = emptyMap()
)