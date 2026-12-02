/* SPDX-License-Identifier: GPL-3.0-only */
package app.sonar.playback.webplayer

import android.content.Context
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import app.sonar.playback.requestedQueueShuffle
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Media3 adapter for Spotify's web player page: Sonar owns the queue and the screens, the page owns the
 * audio. A run of up to [CHUNK] Spotify tracks from the current one is handed to the page, which plays
 * it gapless; the page's own state moves the current item. A song the queue never asked for (the page's
 * autoplay after the run) is paused at once. An ad of a Free account is waited out, not mistaken for a
 * change of song. Any failure ends in a player error: the service then moves the queue to YouTube Music.
 */
@UnstableApi
class WebPagePlayer(private val context: Context, looper: Looper) : SimpleBasePlayer(looper) {
    private data class Entry(val uid: Long, val item: MediaItem)

    private val engine = WebPlayerEngine
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val items = mutableListOf<Entry>()
    private var original: List<Entry>? = null
    private var uid = 0L
    private var index = 0
    private var position = 0L
    private var wantPlay = false
    private var prepared = false
    private var awaiting = false
    private var playback = Player.STATE_IDLE
    private var error: PlaybackException? = null
    private var repeat = Player.REPEAT_MODE_OFF
    private var shuffle = false
    private var chunkEnd = 0
    private var started: Job? = null

    init {
        check(looper == Looper.getMainLooper())
        engine.init(context)
        scope.launch { engine.state.collect { onPage(it); invalidateState() } }
    }

    private fun onPage(s: WebPageState?) {
        if (s == null || items.isEmpty() || started?.isActive == true || error != null || chunkEnd == 0) return
        // An ad is the page's own: the queue waits for the song after it.
        if (s.ad) { playback = Player.STATE_READY; return }
        val uri = s.uri ?: return
        val current = items.getOrNull(index)?.item?.mediaId
        if (uri == current) {
            if (!s.paused && !s.buffering) awaiting = false
            val lastOfRun = index == chunkEnd - 1
            if (!awaiting && wantPlay && lastOfRun && s.paused && s.durationMs > 0 && s.positionMs >= s.durationMs - 1_500) {
                advanceAfterRun()
                return
            }
            if (!awaiting) {
                position = s.positionAt(System.currentTimeMillis())
                wantPlay = !s.paused
                playback = Player.STATE_READY
            }
            return
        }
        val found = (index + 1 until chunkEnd).firstOrNull { items[it].item.mediaId == uri }
        when {
            awaiting -> Unit // the page still shows the song before the one asked for
            found != null -> { index = found; position = 0; playback = Player.STATE_READY }
            wantPlay -> {
                // The run is over (or the page went on by itself): on to the next song after the run.
                scope.launch { engine.pause() }
                advanceAfterRun()
            }
        }
    }

    private fun advanceAfterRun() {
        when {
            repeat == Player.REPEAT_MODE_ONE -> { position = 0; startCurrent() }
            chunkEnd < items.size -> { index = chunkEnd; position = 0; startCurrent() }
            repeat == Player.REPEAT_MODE_ALL -> { index = 0; position = 0; startCurrent() }
            else -> { wantPlay = false; playback = Player.STATE_ENDED }
        }
    }

    private fun WebPageState.positionAt(now: Long): Long {
        val p = if (paused || buffering) positionMs else positionMs + (now - timestampMs)
        return if (durationMs > 0) p.coerceIn(0, durationMs) else p.coerceAtLeast(0)
    }

    override fun getState(): State {
        val builder = State.Builder().setAvailableCommands(COMMANDS)
            .setPlaybackState(if (items.isEmpty()) Player.STATE_IDLE else playback)
            .setPlayWhenReady(wantPlay, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setContentPositionMs(position).setRepeatMode(repeat).setShuffleModeEnabled(shuffle)
            .setPlayerError(error)
        if (items.isNotEmpty()) {
            builder.setPlaylist(items.map { entry ->
                val duration = entry.item.mediaMetadata.durationMs ?: C.TIME_UNSET
                MediaItemData.Builder(entry.uid).setMediaItem(entry.item)
                    .setDurationUs(if (duration == C.TIME_UNSET) C.TIME_UNSET else duration * 1_000)
                    .setIsSeekable(true)
                    .build()
            }).setCurrentMediaItemIndex(index.coerceIn(items.indices))
        }
        return builder.build()
    }

    private fun done(): ListenableFuture<*> = Futures.immediateVoidFuture()

    private fun fail(reason: String) {
        engine.markFailed(reason)
        wantPlay = false
        awaiting = false
        playback = Player.STATE_IDLE
        if (error == null) {
            error = PlaybackException(reason, null, PlaybackException.ERROR_CODE_REMOTE_ERROR)
        }
        invalidateState()
    }

    private fun startCurrent() {
        if (items.isEmpty()) return
        error = null
        playback = Player.STATE_BUFFERING
        val run = (index until items.size.coerceAtMost(index + CHUNK))
            .takeWhile { WebPlayerPolicy.playable(items[it].item.mediaId) }
        if (run.isEmpty()) { fail("not a Spotify track"); return }
        chunkEnd = run.last() + 1
        awaiting = true
        val uris = run.map { items[it].item.mediaId }
        val from = position
        started?.cancel()
        started = scope.launch {
            try {
                if (!engine.ensureReady()) return@launch fail(engine.lastNote.value.ifEmpty { "page unavailable" })
                if (engine.premium.value == true) return@launch fail("Premium account: native engine plays it")
                engine.play(uris, 0, from)
                playback = Player.STATE_READY
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e.message ?: "play failed")
            }
            invalidateState()
        }
        invalidateState()
    }

    override fun handlePrepare(): ListenableFuture<*> {
        prepared = true
        error = null
        if (items.isNotEmpty()) {
            playback = Player.STATE_READY
            if (wantPlay) startCurrent()
        }
        return done()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady && playback == Player.STATE_ENDED) position = 0
        wantPlay = playWhenReady
        if (playWhenReady) {
            val shown = engine.state.value?.uri
            if (!engine.ready.value || shown != items.getOrNull(index)?.item?.mediaId || playback != Player.STATE_READY) startCurrent()
            else scope.launch { runCatching { engine.resume() }.onFailure { fail(it.message ?: "resume failed") } }
        } else {
            started?.cancel()
            scope.launch { engine.pause() }
        }
        return done()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        if (mediaItemIndex !in items.indices) return done()
        val changed = index != mediaItemIndex
        index = mediaItemIndex
        position = positionMs.takeIf { it != C.TIME_UNSET }?.coerceAtLeast(0) ?: 0
        if (changed) {
            if (wantPlay) startCurrent() else { awaiting = false; started?.cancel() }
        } else scope.launch { runCatching { engine.seek(position) } }
        return done()
    }

    override fun handleSetMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long): ListenableFuture<*> {
        started?.cancel()
        scope.launch { engine.pause() }
        items.clear()
        items.addAll(mediaItems.map { Entry(++uid, it) })
        original = null
        chunkEnd = 0
        index = startIndex.takeIf { it != C.INDEX_UNSET }?.coerceIn(0, maxOf(0, items.lastIndex)) ?: 0
        position = startPositionMs.takeIf { it != C.TIME_UNSET }?.coerceAtLeast(0) ?: 0
        awaiting = false
        error = null
        playback = if (items.isEmpty()) Player.STATE_IDLE else if (prepared) Player.STATE_READY else Player.STATE_IDLE
        mediaItems.getOrNull(index)?.requestedQueueShuffle()?.let { shuffle = it }
        if (shuffle) reorder(true)
        if (wantPlay) startCurrent()
        return done()
    }

    override fun handleAddMediaItems(index: Int, mediaItems: List<MediaItem>): ListenableFuture<*> {
        val current = items.getOrNull(this.index)?.uid
        items.addAll(index, mediaItems.map { Entry(++uid, it) })
        original = null
        this.index = items.indexOfFirst { it.uid == current }.coerceAtLeast(0)
        // Only the page's run changes when the added songs fall inside it; otherwise it plays on.
        if (wantPlay && index < chunkEnd) { position = engine.state.value?.positionAt(System.currentTimeMillis()) ?: position; startCurrent() }
        return done()
    }

    override fun handleRemoveMediaItems(fromIndex: Int, toIndex: Int): ListenableFuture<*> {
        val current = items.getOrNull(index)?.uid
        items.subList(fromIndex, toIndex).clear()
        original = null
        index = items.indexOfFirst { it.uid == current }.takeIf { it >= 0 } ?: fromIndex.coerceAtMost(maxOf(0, items.lastIndex))
        if (items.isEmpty()) handleStop() else if (wantPlay) startCurrent()
        return done()
    }

    override fun handleMoveMediaItems(fromIndex: Int, toIndex: Int, newIndex: Int): ListenableFuture<*> {
        val current = items.getOrNull(index)?.uid
        val moved = items.subList(fromIndex, toIndex).toList()
        items.subList(fromIndex, toIndex).clear()
        items.addAll(newIndex, moved)
        original = null
        index = items.indexOfFirst { it.uid == current }.coerceAtLeast(0)
        if (wantPlay) startCurrent()
        return done()
    }

    private fun reorder(enabled: Boolean) {
        val current = items.getOrNull(index)
        if (enabled) {
            original = items.toList()
            val rest = items.filter { it.uid != current?.uid }.shuffled()
            items.clear()
            current?.let { items.add(it) }
            items.addAll(rest)
            index = 0
        } else {
            original?.let { items.clear(); items.addAll(it) }
            index = items.indexOfFirst { it.uid == current?.uid }.coerceAtLeast(0)
            original = null
        }
    }

    internal fun shuffleOrder(): List<Int>? {
        val positions = original?.withIndex()?.associate { it.value.uid to it.index } ?: return null
        return items.map { positions.getValue(it.uid) }
    }

    internal fun restoreShuffledQueue(
        items: List<MediaItem>, order: List<Int>, index: Int, positionMs: Long,
    ) {
        shuffle = false
        setMediaItems(order.map(items::get), index, positionMs)
        val restored = this.items.toList()
        val originalPositions = order.withIndex().associate { it.value to it.index }
        original = items.indices.map { restored[originalPositions.getValue(it)] }
        shuffle = true
        invalidateState()
    }

    override fun handleSetShuffleModeEnabled(shuffleModeEnabled: Boolean): ListenableFuture<*> {
        if (shuffle != shuffleModeEnabled) {
            shuffle = shuffleModeEnabled
            reorder(shuffle)
            // The engine can finish the current song from its old batch.
            chunkEnd = index + 1
        }
        return done()
    }

    override fun handleSetRepeatMode(repeatMode: Int): ListenableFuture<*> {
        repeat = repeatMode
        return done()
    }

    override fun handleStop(): ListenableFuture<*> {
        wantPlay = false
        awaiting = false
        started?.cancel()
        playback = Player.STATE_IDLE
        chunkEnd = 0
        scope.launch { engine.pause() }
        return done()
    }

    override fun handleRelease(): ListenableFuture<*> {
        started?.cancel()
        scope.cancel()
        engine.release()
        return done()
    }

    companion object {
        private const val CHUNK = 100
        private val COMMANDS = Player.Commands.Builder().addAll(
            Player.COMMAND_PLAY_PAUSE, Player.COMMAND_PREPARE, Player.COMMAND_STOP,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM, Player.COMMAND_SEEK_TO_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            Player.COMMAND_SET_MEDIA_ITEM, Player.COMMAND_CHANGE_MEDIA_ITEMS,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM, Player.COMMAND_GET_TIMELINE,
            Player.COMMAND_GET_METADATA, Player.COMMAND_RELEASE, Player.COMMAND_SET_REPEAT_MODE, Player.COMMAND_SET_SHUFFLE_MODE,
        ).build()
    }
}
