package com.fiyatgor.mobile.data.models

import com.google.gson.annotations.SerializedName

data class MediaManifestResponse(
    @SerializedName("items") val items: List<MediaManifestItem> = emptyList(),
)

data class MediaManifestItem(
    @SerializedName("type") val type: String = "image",
    @SerializedName("url") val url: String = "",
    @SerializedName("durationSeconds") val durationSeconds: Int? = null,
)

/**
 * Yerelde cache'lenmiş, UI'ın oynatabileceği medya öğesi.
 * [fileName] hem yerel dosya adı hem de sunucu kimliğidir.
 */
data class LocalMediaItem(
    val type: String,
    val fileName: String,
    val localPath: String,
    val durationSeconds: Int,
) {
    val isVideo: Boolean get() = type.equals("video", ignoreCase = true)
    val isImage: Boolean get() = !isVideo
}
