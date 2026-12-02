package app.sonar.backend

import com.metrolist.innertube.models.response.AddItemYouTubePlaylistResponse
import com.metrolist.innertube.models.response.AddItemYouTubePlaylistResponse.PlaylistEditResult
import com.metrolist.innertube.models.response.AddItemYouTubePlaylistResponse.PlaylistEditResult.PlaylistEditVideoAddedResultData
import kotlinx.serialization.json.Json
import org.junit.Test

class YouTubePlaylistAddTest {
    @Test fun acceptsSuccessfulEditForRequestedVideo() {
        val added = PlaylistEditResult(PlaylistEditVideoAddedResultData("entry", "video"))
        AddItemYouTubePlaylistResponse("STATUS_SUCCEEDED", listOf(added)).requireAdded("video")
    }

    @Test fun acceptsSuccessfulEditWithUnknownResultAndMissingSetVideoId() {
        val json = Json { ignoreUnknownKeys = true }
        val response = json.decodeFromString<AddItemYouTubePlaylistResponse>(
            """
            {
                "status": "STATUS_SUCCEEDED",
                "playlistEditResults": [
                    {"playlistEditUnknownResultData": {}},
                    {"playlistEditVideoAddedResultData": {"videoId": "video"}}
                ]
            }
            """.trimIndent(),
        )
        response.requireAdded("video")
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsApplicationFailureOnHttpSuccess() {
        AddItemYouTubePlaylistResponse("STATUS_FAILED").requireAdded("video")
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsSuccessWhenRequestedVideoWasNotAdded() {
        val added = PlaylistEditResult(PlaylistEditVideoAddedResultData("entry", "other"))
        AddItemYouTubePlaylistResponse("STATUS_SUCCEEDED", listOf(added)).requireAdded("video")
    }
}
