package app.sonar.playback

import androidx.media3.common.C
import androidx.media3.common.Tracks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What the song playing is actually heard as, from whichever engine plays it.
 *
 * Soloist names the codec of every stream it opens and its average bitrate
 * ("FLAC", "OGG 320"); librespot says the bitrate of the song it plays, a
 * stream's or a download's ("OGG 320"). The player shows it where the "switch
 * to video" button sits, as the button that picks the quality of that engine.
 * Soloist stays up behind librespot (for the sign-in and Connect), so what it
 * says is shown only while it is the player in front.
 */
object StreamQuality {
    private const val FLAC_LABEL = "FLAC"
    private val _soloist = MutableStateFlow<String?>(null)
    private val _librespot = MutableStateFlow<String?>(null)
    private val _shown = MutableStateFlow<String?>(null)
    private val _soloistInFront = MutableStateFlow(false)
    private val _librespotDownloaded = MutableStateFlow(false)
    private val _downloaded = MutableStateFlow(false)

    /** Whether the song on show plays from its download, not a stream. */
    val downloaded: StateFlow<Boolean> = _downloaded.asStateFlow()

    @Volatile private var flacInFront = false
    @Volatile private var localInFront = false
    private val localLabel = MutableStateFlow<String?>(null)

    val label: StateFlow<String?> = _shown.asStateFlow()

    /** Whether the quality on show, and the menu under it, are Soloist's or librespot's. */
    val soloistInFront: StateFlow<Boolean> = _soloistInFront.asStateFlow()

    /** Which engine the music comes from; see PlaybackService. */
    fun setFront(soloist: Boolean, flac: Boolean = false, local: Boolean = false) {
        if (local != localInFront) localLabel.value = null
        localInFront = local
        flacInFront = flac
        _soloistInFront.value = soloist
        publish()
    }

    private fun publish() {
        _shown.value = when {
            localInFront -> localLabel.value
            flacInFront -> FLAC_LABEL
            _soloistInFront.value -> _soloist.value
            else -> _librespot.value
        }
        _downloaded.value = when {
            localInFront -> localLabel.value != null
            flacInFront || _soloistInFront.value -> false
            else -> _librespotDownloaded.value && _librespot.value != null
        }
    }

    fun localFile(tracks: Tracks?) {
        val audio = tracks?.groups?.firstNotNullOfOrNull { group ->
            if (group.type != C.TRACK_TYPE_AUDIO) return@firstNotNullOfOrNull null
            val index = (0 until group.length).firstOrNull(group::isTrackSelected)
                ?: return@firstNotNullOfOrNull null
            group.getTrackFormat(index)
        }
        val codec = when (val mime = audio?.sampleMimeType) {
            "audio/mp4a-latm" -> "AAC"
            "audio/mpeg" -> "MP3"
            "audio/vorbis" -> "OGG"
            "audio/raw" -> "PCM"
            else -> mime?.substringAfter('/')?.uppercase()
        }
        val rate = audio?.averageBitrate?.takeIf { it > 0 }
            ?: audio?.bitrate?.takeIf { it > 0 }
        localLabel.value = codec?.let { if (rate == null) it else "$it ${(rate + 500L) / 1000}" }
        publish()
    }

    /** From Soloist: a codec as it logs it ("flac", "vorbis", ...) and its bitrate in bit/s. */
    fun stream(codec: String?, bitrate: Int?) {
        _soloist.value = when {
            codec == null -> _soloist.value
            codec.equals("flac", ignoreCase = true) -> FLAC_LABEL
            codec.equals("vorbis", ignoreCase = true) -> "OGG" + kbps(bitrate).orEmpty()
            else -> codec.uppercase() + kbps(bitrate).orEmpty()
        }
        publish()
    }

    /** From librespot: the song playing, in kbit/s; 0 for none yet. */
    fun librespot(kbps: Int, downloaded: Boolean = false, codec: String = "") {
        val format = codec.ifEmpty { "OGG" }
        _librespot.value = when {
            // A file of the phone's: its own format and rate, not the nearest
            // of Spotify's.
            downloaded && kbps > 0 -> "$format $kbps"
            downloaded -> format
            kbps > 0 -> "OGG" + kbps(kbps * 1000).orEmpty()
            else -> null
        }
        _librespotDownloaded.value = downloaded
        publish()
    }

    /** The nearest of Spotify's lossy rates, from an average that wanders. */
    private fun kbps(bitrate: Int?): String? {
        if (bitrate == null || bitrate <= 0) return null
        val nearest = listOf(96, 160, 320).minBy { kotlin.math.abs(it * 1000 - bitrate) }
        return " $nearest"
    }

    /** For the probe: a codec name alone. */
    fun codec(name: String?) = stream(name, null)

    /** Soloist gone: nothing of its to show. */
    fun clear() {
        _soloist.value = null
        publish()
    }
}
