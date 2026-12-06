package com.ibroadcast.firetv.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.ibroadcast.firetv.data.BitrateOption
import com.ibroadcast.firetv.data.IBroadcastApi
import com.ibroadcast.firetv.data.RepeatModeOption
import com.ibroadcast.firetv.data.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val queueSize: Int = 0,
    val queueIndex: Int = 0,
    val error: String? = null,
) {
    /** True when actively playing or buffering to play; false immediately when paused or ended. */
    val shouldShowPause: Boolean
        get() = isPlaying || (playWhenReady && isBuffering)
}

class PlayerManager(
    context: Context,
    private val api: IBroadcastApi,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private val currentQueue = ArrayList<Track>()
    private var lastReportedPlayKey: String? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    init {
        connectController()
        startProgressPoller()
    }

    private fun connectController() {
        val sessionToken = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mc ->
                    controller = mc
                    mc.addListener(playerListener)
                    syncFromPlayer(mc)
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            controller?.let { syncFromPlayer(it) }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            controller?.let { syncFromPlayer(it) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            controller?.let { syncFromPlayer(it) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            controller?.let { syncFromPlayer(it) }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            controller?.let { syncFromPlayer(it) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            controller?.let { syncFromPlayer(it) }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            controller?.let { syncFromPlayer(it) }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            _state.update { it.copy(error = error.localizedMessage ?: "Playback error") }
        }
    }

    fun refreshState() {
        val mc = controller
        if (mc != null && mc.isConnected) {
            syncFromPlayer(mc)
        } else if (controllerFuture == null) {
            connectController()
        }
    }

    private fun hydrateQueueFromPlayer(player: Player) {
        val count = player.mediaItemCount
        if (count <= 0) {
            currentQueue.clear()
            return
        }
        val idx = player.currentMediaItemIndex
        val currentMediaId = player.currentMediaItem?.mediaId
        val matchesExisting = currentQueue.size == count &&
            (currentMediaId == null || currentQueue.getOrNull(idx)?.id == currentMediaId)
        if (matchesExisting) return

        currentQueue.clear()
        for (i in 0 until count) {
            val item = player.getMediaItemAt(i)
            currentQueue.add(trackFromMediaItem(item))
        }
    }

    private fun trackFromMediaItem(item: MediaItem): Track {
        val meta = item.mediaMetadata
        val extras = meta.extras
        return Track(
            id = item.mediaId.ifBlank { item.localConfiguration?.uri?.toString().orEmpty() },
            title = meta.title?.toString()?.ifBlank { "Untitled" } ?: "Untitled",
            artistId = extras?.getString(EXTRA_ARTIST_ID),
            artistName = meta.artist?.toString()?.ifBlank { "Unknown Artist" } ?: "Unknown Artist",
            albumId = extras?.getString(EXTRA_ALBUM_ID),
            albumName = meta.albumTitle?.toString()?.ifBlank { "Unknown Album" } ?: "Unknown Album",
            trackNumber = extras?.getInt(EXTRA_TRACK_NUMBER, 0) ?: 0,
            lengthSeconds = extras?.getInt(EXTRA_LENGTH_SECONDS, 0) ?: 0,
            filePath = extras?.getString(EXTRA_FILE_PATH).orEmpty(),
            artworkId = extras?.getString(EXTRA_ARTWORK_ID),
            year = extras?.getInt(EXTRA_YEAR, 0) ?: 0,
            genre = extras?.getString(EXTRA_GENRE).orEmpty(),
            genres = extras?.getString(EXTRA_GENRE)?.takeIf { it.isNotBlank() }?.let { listOf(it) } ?: emptyList(),
            uploadedOn = "",
            plays = extras?.getInt(EXTRA_PLAYS, 0) ?: 0,
            rating = extras?.getInt(EXTRA_RATING, 0) ?: 0,
        )
    }

    private fun syncFromPlayer(player: Player) {
        hydrateQueueFromPlayer(player)
        val idx = player.currentMediaItemIndex
        val track = currentQueue.getOrNull(idx)
            ?: player.currentMediaItem?.let { trackFromMediaItem(it) }
        val repeat = when (player.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
            Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
            else -> RepeatModeOption.OFF
        }
        _state.update {
            it.copy(
                currentTrack = if (player.mediaItemCount == 0) null else track,
                queue = currentQueue.toList(),
                isPlaying = player.isPlaying,
                playWhenReady = player.playWhenReady && player.playbackState != Player.STATE_ENDED,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.takeIf { d -> d > 0 }
                    ?: ((track?.lengthSeconds ?: 0) * 1000L),
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = repeat,
                queueSize = currentQueue.size,
                queueIndex = idx.coerceAtLeast(0),
            )
        }
    }

    private fun startProgressPoller() {
        scope.launch {
            while (isActive) {
                controller?.let { mc ->
                    if (mc.isPlaying) {
                        val pos = mc.currentPosition.coerceAtLeast(0L)
                        _state.update {
                            it.copy(
                                positionMs = pos,
                                durationMs = mc.duration.takeIf { d -> d > 0 } ?: it.durationMs,
                            )
                        }
                        // Per official iBroadcast docs: record a play once >10s of a track has played
                        val track = _state.value.currentTrack
                        if (track != null && pos >= 10_000L) {
                            val playKey = "${mc.currentMediaItemIndex}_${track.id}"
                            if (lastReportedPlayKey != playKey) {
                                lastReportedPlayKey = playKey
                                scope.launch { api.reportHistoryEvent(track.id, "play") }
                            }
                        }
                    }
                }
                delay(500L)
            }
        }
    }

    private fun buildMediaItem(track: Track, bitrate: BitrateOption): MediaItem {
        val streamUrl = api.buildStreamUrl(track, bitrate)
        val artUrl = api.buildArtworkUrl(track.artworkId, 1000)
        val extras = Bundle().apply {
            track.artworkId?.let { putString(EXTRA_ARTWORK_ID, it) }
            track.artistId?.let { putString(EXTRA_ARTIST_ID, it) }
            track.albumId?.let { putString(EXTRA_ALBUM_ID, it) }
            putInt(EXTRA_TRACK_NUMBER, track.trackNumber)
            putInt(EXTRA_LENGTH_SECONDS, track.lengthSeconds)
            putString(EXTRA_FILE_PATH, track.filePath)
            putInt(EXTRA_YEAR, track.year)
            putString(EXTRA_GENRE, track.genre)
            putInt(EXTRA_PLAYS, track.plays)
            putInt(EXTRA_RATING, track.rating)
        }
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(streamUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artistName)
                    .setAlbumTitle(track.albumName)
                    .setExtras(extras)
                    .apply {
                        if (artUrl != null) setArtworkUri(Uri.parse(artUrl))
                    }
                    .build()
            )
            .build()
    }

    fun playQueue(
        tracks: List<Track>,
        startIndex: Int = 0,
        bitrate: BitrateOption,
        shuffle: Boolean = false,
    ) {
        if (tracks.isEmpty()) return
        val mc = controller ?: return
        val ordered = if (shuffle) tracks.shuffled() else tracks
        val safeStart = startIndex.coerceIn(0, ordered.lastIndex)
        currentQueue.clear()
        currentQueue.addAll(ordered)

        val items = ordered.map { buildMediaItem(it, bitrate) }

        _state.update {
            it.copy(
                error = null,
                currentTrack = ordered[safeStart],
                queue = currentQueue.toList(),
                queueSize = currentQueue.size,
                queueIndex = safeStart,
            )
        }
        mc.shuffleModeEnabled = false
        mc.setMediaItems(items, safeStart, 0L)
        mc.prepare()
        mc.play()
    }

    fun playNext(tracks: List<Track>, bitrate: BitrateOption) {
        if (tracks.isEmpty()) return
        val mc = controller ?: return
        if (currentQueue.isEmpty()) {
            playQueue(tracks, 0, bitrate, shuffle = false)
            return
        }
        val insertAt = (mc.currentMediaItemIndex + 1).coerceIn(0, currentQueue.size)
        currentQueue.addAll(insertAt, tracks)
        val items = tracks.map { buildMediaItem(it, bitrate) }
        mc.addMediaItems(insertAt, items)
        syncFromPlayer(mc)
    }

    fun addToQueue(tracks: List<Track>, bitrate: BitrateOption) {
        if (tracks.isEmpty()) return
        val mc = controller ?: return
        if (currentQueue.isEmpty()) {
            playQueue(tracks, 0, bitrate, shuffle = false)
            return
        }
        currentQueue.addAll(tracks)
        val items = tracks.map { buildMediaItem(it, bitrate) }
        mc.addMediaItems(items)
        syncFromPlayer(mc)
    }

    fun jumpToQueueIndex(index: Int) {
        val mc = controller ?: return
        if (index !in currentQueue.indices) return
        mc.seekToDefaultPosition(index)
        mc.play()
        syncFromPlayer(mc)
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.playWhenReady && mc.playbackState != Player.STATE_ENDED) {
            mc.pause()
        } else {
            if (mc.playbackState == Player.STATE_ENDED) {
                mc.seekTo(0L)
            }
            mc.play()
        }
        syncFromPlayer(mc)
    }

    fun skipNext() {
        controller?.let { mc ->
            // Per official iBroadcast docs: record a skip when the user skips a track
            val current = _state.value.currentTrack
            if (current != null && mc.currentPosition > 0L) {
                scope.launch { api.reportHistoryEvent(current.id, "skip") }
            }
            if (mc.hasNextMediaItem()) {
                mc.seekToNextMediaItem()
                syncFromPlayer(mc)
            }
        }
    }

    fun skipPrevious() {
        controller?.let { mc ->
            if (mc.currentPosition > 4_000L) {
                mc.seekTo(0L)
            } else if (mc.hasPreviousMediaItem()) {
                mc.seekToPreviousMediaItem()
            }
            syncFromPlayer(mc)
        }
    }

    fun toggleShuffle() {
        controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    }

    fun cycleRepeatMode() {
        controller?.let { mc ->
            mc.repeatMode = when (mc.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun seekBy(deltaMs: Long) {
        controller?.let {
            val target = (it.currentPosition + deltaMs).coerceIn(0L, it.duration.coerceAtLeast(0L))
            it.seekTo(target)
        }
    }

    fun stopAndClear() {
        controller?.let {
            it.stop()
            it.clearMediaItems()
        }
        currentQueue.clear()
        _state.value = PlaybackUiState()
    }

    fun release() {
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        controllerFuture = null
    }

    companion object {
        private const val EXTRA_ARTWORK_ID = "ib_artwork_id"
        private const val EXTRA_ARTIST_ID = "ib_artist_id"
        private const val EXTRA_ALBUM_ID = "ib_album_id"
        private const val EXTRA_TRACK_NUMBER = "ib_track_number"
        private const val EXTRA_LENGTH_SECONDS = "ib_length_seconds"
        private const val EXTRA_FILE_PATH = "ib_file_path"
        private const val EXTRA_YEAR = "ib_year"
        private const val EXTRA_GENRE = "ib_genre"
        private const val EXTRA_PLAYS = "ib_plays"
        private const val EXTRA_RATING = "ib_rating"
    }
}
