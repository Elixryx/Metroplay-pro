package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.repository.StreamResolutionResult
import com.example.data.repository.YouTubeMusicRepository
import com.example.domain.model.LyricsState
import com.example.domain.model.MetroTrack
import com.example.domain.model.PlaybackError
import com.example.domain.model.PlaybackUiState
import com.example.domain.model.RepeatMode
import com.example.domain.model.SleepTimerOption
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Coordinates Media3 [MediaController], InnerTubeX stream extraction, queue navigation,
 * radio continuation, and synced lyrics loading without coupling UI to InnerTubeX internals.
 */
class PlaybackController(
    private val context: Context,
    private val repository: YouTubeMusicRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    private val _lyricsState = MutableStateFlow<LyricsState>(LyricsState.Idle)
    val lyricsState: StateFlow<LyricsState> = _lyricsState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var resolveJob: Job? = null
    private var radioJob: Job? = null
    private var lyricsJob: Job? = null
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null

    private var pendingTrackAfterConnect: MetroTrack? = null
    private var currentClientName: String? = null
    private var currentTrackIdForRetry: String? = null
    private val failedClientsForCurrentTrack = mutableSetOf<String>()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playbackState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startPositionTicker() else stopPositionTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _playbackState.update { state ->
                val dur = mediaController?.duration?.takeIf { it > 0L } ?: state.durationMs
                state.copy(isBuffering = buffering, durationMs = dur)
            }
            if (playbackState == Player.STATE_ENDED) {
                handleTrackEnded()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val current = _playbackState.value.currentTrack ?: return
            val failedClient = currentClientName
            if (!failedClient.isNullOrBlank() &&
                currentTrackIdForRetry == current.id &&
                failedClientsForCurrentTrack.size < 2 &&
                failedClientsForCurrentTrack.add(failedClient)
            ) {
                playInternal(current, resetExcludedClients = false)
                return
            }

            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    isResolvingStream = false,
                    error = PlaybackError(
                        trackId = current.id,
                        trackTitle = current.title,
                        message = "Playback interrupted. Tap Retry or skip to the next track.",
                        isRecoverable = true
                    )
                )
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, MetroplayPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val controller = future.get()
                mediaController = controller
                controller.addListener(playerListener)
                pendingTrackAfterConnect?.let { pending ->
                    pendingTrackAfterConnect = null
                    playInternal(pending)
                }
            }
        }, MoreExecutors.directExecutor())
    }

    fun disconnect() {
        stopPositionTicker()
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        resolveJob?.cancel()
        radioJob?.cancel()
        lyricsJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    fun playTrack(track: MetroTrack, newQueue: List<MetroTrack>? = null) {
        if (!track.isAvailable) return
        connect()

        val targetQueue = when {
            !newQueue.isNullOrEmpty() -> newQueue.filter { it.isAvailable }
            _playbackState.value.queue.any { it.id == track.id } -> _playbackState.value.queue
            else -> listOf(track)
        }
        val idx = targetQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

        _playbackState.update {
            it.copy(
                currentTrack = track,
                queue = targetQueue,
                currentIndex = idx,
                positionMs = 0L,
                durationMs = track.durationSec * 1000L,
                error = null,
                streamQualityLabel = null
            )
        }

        playInternal(track, resetExcludedClients = true)

        // Fetch Up Next radio queue if starting from a small/single queue or nearing end
        if (targetQueue.size <= 1 || idx >= targetQueue.lastIndex - 1) {
            fetchRadioAndLyrics(track)
        } else {
            fetchLyricsOnly(track)
        }
    }

    fun playQueueItemAt(index: Int) {
        val state = _playbackState.value
        val track = state.queue.getOrNull(index) ?: return
        _playbackState.update {
            it.copy(
                currentTrack = track,
                currentIndex = index,
                positionMs = 0L,
                durationMs = track.durationSec * 1000L,
                error = null
            )
        }
        playInternal(track, resetExcludedClients = true)
        if (state.currentIndex >= state.queue.lastIndex - 1) {
            fetchRadioAndLyrics(track)
        } else {
            fetchLyricsOnly(track)
        }
    }

    fun startRadioFromTrack(track: MetroTrack) {
        if (!track.isAvailable) return
        playTrack(track, listOf(track))
    }

    fun enqueueNext(track: MetroTrack) {
        if (!track.isAvailable) return
        val currentState = _playbackState.value
        if (currentState.currentTrack == null) {
            playTrack(track)
            return
        }
        val mutable = currentState.queue.toMutableList()
        mutable.removeAll { it.id == track.id && mutable.indexOf(it) != currentState.currentIndex }
        val safeIdx = (currentState.currentIndex + 1).coerceIn(0, mutable.size)
        mutable.add(safeIdx, track)
        _playbackState.update { it.copy(queue = mutable) }
    }

    fun togglePlayPause() {
        val controller = mediaController
        val current = _playbackState.value.currentTrack
        if (controller == null) {
            if (current != null) playTrack(current)
            return
        }
        if (_playbackState.value.error != null && current != null) {
            playInternal(current)
            return
        }
        if (controller.playbackState == Player.STATE_IDLE && current != null) {
            playInternal(current)
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else {
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        mediaController?.seekTo(clamped)
        _playbackState.update { it.copy(positionMs = clamped) }
    }

    fun skipNext() {
        val state = _playbackState.value
        val queue = state.queue
        if (queue.isEmpty()) return

        val nextIndex = if (state.shuffleEnabled && queue.size > 1) {
            val candidates = queue.indices.filter { it != state.currentIndex }
            candidates.random()
        } else {
            val candidate = state.currentIndex + 1
            if (candidate < queue.size) candidate
            else if (state.repeatMode == RepeatMode.ALL) 0
            else return
        }
        playQueueItemAt(nextIndex)
    }

    fun skipPrevious() {
        val state = _playbackState.value
        if (state.positionMs > 4000L && mediaController != null) {
            seekTo(0L)
            return
        }
        val queue = state.queue
        if (queue.isEmpty()) return
        val prevIndex = if (state.currentIndex > 0) {
            state.currentIndex - 1
        } else if (state.repeatMode == RepeatMode.ALL) {
            queue.lastIndex
        } else {
            seekTo(0L)
            return
        }
        playQueueItemAt(prevIndex)
    }

    fun toggleShuffle() {
        _playbackState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _playbackState.update { state ->
            val next = when (state.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            state.copy(repeatMode = next)
        }
    }

    fun retryCurrentTrack() {
        val track = _playbackState.value.currentTrack ?: return
        playInternal(track, resetExcludedClients = true)
    }

    fun dismissError() {
        _playbackState.update { it.copy(error = null) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.setPlaybackSpeed(clamped)
        _playbackState.update { it.copy(playbackSpeed = clamped) }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        val minutes = option.minutes
        if (minutes == null || minutes <= 0) {
            _playbackState.update {
                it.copy(sleepTimerOption = SleepTimerOption.OFF, sleepTimerRemainingSec = 0)
            }
            return
        }
        val totalSeconds = minutes * 60
        _playbackState.update {
            it.copy(sleepTimerOption = option, sleepTimerRemainingSec = totalSeconds)
        }
        sleepTimerJob = scope.launch {
            var remaining = totalSeconds
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining -= 1
                _playbackState.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (isActive && remaining <= 0) {
                mediaController?.pause()
                _playbackState.update {
                    it.copy(
                        isPlaying = false,
                        sleepTimerOption = SleepTimerOption.OFF,
                        sleepTimerRemainingSec = 0
                    )
                }
            }
        }
    }

    fun syncLikedTrackIds(likedIds: Set<String>) {
        _playbackState.update { state ->
            state.copy(
                currentTrack = state.currentTrack?.let { it.copy(isLiked = it.id in likedIds) },
                queue = state.queue.map { it.copy(isLiked = it.id in likedIds) }
            )
        }
    }

    private fun handleTrackEnded() {
        val state = _playbackState.value
        if (state.repeatMode == RepeatMode.ONE) {
            seekTo(0L)
            mediaController?.play()
            return
        }
        val nextIndex = state.currentIndex + 1
        if (nextIndex < state.queue.size || state.repeatMode == RepeatMode.ALL || state.shuffleEnabled) {
            skipNext()
        } else {
            _playbackState.update { it.copy(isPlaying = false, positionMs = it.durationMs) }
        }
    }

    private fun playInternal(
        track: MetroTrack,
        resetExcludedClients: Boolean = true
    ) {
        if (resetExcludedClients || currentTrackIdForRetry != track.id) {
            currentTrackIdForRetry = track.id
            failedClientsForCurrentTrack.clear()
        }
        val controller = mediaController
        if (controller == null) {
            pendingTrackAfterConnect = track
            connect()
            return
        }

        resolveJob?.cancel()
        resolveJob = scope.launch {
            _playbackState.update {
                it.copy(
                    isResolvingStream = true,
                    isBuffering = true,
                    error = null
                )
            }
            repository.recordPlaybackHistory(track)

            val excludedSnapshot = failedClientsForCurrentTrack.toSet()
            when (val result = repository.resolveAudioStream(track, excludedSnapshot)) {
                is StreamResolutionResult.LocalFile -> {
                    currentClientName = null
                    val metadata = MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .apply {
                            track.artworkUrl?.let { setArtworkUri(Uri.parse(it)) }
                        }
                        .build()

                    val mediaItem = MediaItem.Builder()
                        .setMediaId(track.id)
                        .setUri(Uri.fromFile(result.file))
                        .setMimeType(result.mimeType)
                        .setMediaMetadata(metadata)
                        .build()

                    controller.setMediaItem(mediaItem)
                    controller.setPlaybackSpeed(_playbackState.value.playbackSpeed)
                    controller.prepare()
                    controller.play()

                    _playbackState.update {
                        it.copy(
                            isResolvingStream = false,
                            streamQualityLabel = "Offline • Device",
                            error = null
                        )
                    }
                }
                is StreamResolutionResult.Success -> {
                    val stream = result.stream
                    currentClientName = stream.clientName
                    val isHls = stream.audioUrl.contains(".m3u8", ignoreCase = true) ||
                        stream.mimeType?.contains("mpegurl", ignoreCase = true) == true

                    val uri = when {
                        stream.audioUrl.isNotBlank() -> {
                            StreamSessionRegistry.registerTransport(
                                track.id,
                                StreamTransportSpec(
                                    headers = stream.headers,
                                    useRangeChunks = stream.useRangeChunks || stream.requireBoundedRange,
                                    chunkSizeBytes = stream.rangeChunkSizeBytes,
                                    contentLengthBytes = stream.contentLengthBytes,
                                    isHls = isHls
                                )
                            )
                            Uri.parse(stream.audioUrl)
                        }
                        stream.sabrBootstrap != null -> {
                            StreamSessionRegistry.registerSabr(track.id, stream.sabrBootstrap!!)
                            Uri.parse("sabr://${track.id}")
                        }
                        else -> {
                            _playbackState.update {
                                it.copy(
                                    isResolvingStream = false,
                                    isBuffering = false,
                                    isPlaying = false,
                                    error = PlaybackError(
                                        trackId = track.id,
                                        trackTitle = track.title,
                                        message = "No playable audio source found for this track."
                                    )
                                )
                            }
                            return@launch
                        }
                    }

                    val bitrateKbps = stream.bitrate?.let { "${it / 1000} kbps" }
                    val codecTag = stream.codecs?.substringBefore(".")?.uppercase()?.takeIf { it.isNotBlank() }
                    val qualityLabel = listOfNotNull(codecTag, bitrateKbps)
                        .joinToString(" • ")
                        .ifBlank { "HQ Audio" }

                    val metadata = MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .apply {
                            track.artworkUrl?.let { setArtworkUri(Uri.parse(it)) }
                        }
                        .build()

                    val mediaItem = MediaItem.Builder()
                        .setMediaId(track.id)
                        .setCustomCacheKey(track.id)
                        .setUri(uri)
                        .apply {
                            if (isHls) setMimeType(MimeTypes.APPLICATION_M3U8)
                        }
                        .setMediaMetadata(metadata)
                        .build()

                    controller.setMediaItem(mediaItem)
                    controller.setPlaybackSpeed(_playbackState.value.playbackSpeed)
                    controller.prepare()
                    controller.play()

                    _playbackState.update {
                        it.copy(
                            isResolvingStream = false,
                            streamQualityLabel = qualityLabel,
                            error = null
                        )
                    }
                }
                is StreamResolutionResult.Failure -> {
                    controller.stop()
                    _playbackState.update {
                        it.copy(
                            isResolvingStream = false,
                            isBuffering = false,
                            isPlaying = false,
                            error = PlaybackError(
                                trackId = track.id,
                                trackTitle = track.title,
                                message = result.message,
                                isRecoverable = result.isRecoverable,
                                requiresSignIn = result.requiresSignIn
                            )
                        )
                    }
                }
            }
        }
    }

    private fun fetchRadioAndLyrics(track: MetroTrack) {
        radioJob?.cancel()
        lyricsJob?.cancel()
        _lyricsState.value = LyricsState.Loading
        radioJob = scope.launch {
            val (radioTracks, lyricsBrowseId) = repository.loadUpNextRadio(track.id, track.watchPlaylistId)
            if (radioTracks.isNotEmpty()) {
                _playbackState.update { state ->
                    if (state.currentTrack?.id != track.id) return@update state
                    val existingIds = state.queue.map { it.id }.toSet()
                    val appended = radioTracks.filter { it.id !in existingIds }
                    state.copy(queue = state.queue + appended)
                }
            }
            _lyricsState.value = repository.loadLyrics(track, lyricsBrowseId)
        }
    }

    private fun fetchLyricsOnly(track: MetroTrack) {
        lyricsJob?.cancel()
        _lyricsState.value = LyricsState.Loading
        lyricsJob = scope.launch {
            _lyricsState.value = repository.loadLyrics(track, null)
        }
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (isActive) {
                mediaController?.let { ctrl ->
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.takeIf { it > 0L } ?: _playbackState.value.durationMs
                    _playbackState.update {
                        it.copy(positionMs = pos, durationMs = dur)
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }
}
