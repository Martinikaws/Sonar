package com.metrolist.innertube.models.response

import kotlinx.serialization.Serializable

@Serializable
data class AddItemYouTubePlaylistResponse(
    val status: String? = null,
    val playlistEditResults: List<PlaylistEditResult> = emptyList(),
) {
    fun requireAdded(videoId: String) {
        check(status == "STATUS_SUCCEEDED" && playlistEditResults.any {
            it.playlistEditVideoAddedResultData?.videoId == videoId
        }) { "YouTube playlist edit did not add the requested video ($status)" }
    }

    @Serializable
    data class PlaylistEditResult(
        val playlistEditVideoAddedResultData: PlaylistEditVideoAddedResultData? = null,
    ) {
        @Serializable
        data class PlaylistEditVideoAddedResultData(
            val setVideoId: String? = null,
            val videoId: String
        )
    }
}
