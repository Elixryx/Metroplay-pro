package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.LyricsState
import com.example.domain.model.MetroTrack
import com.example.domain.model.PlaybackUiState
import com.example.domain.model.RepeatMode
import com.example.domain.model.SleepTimerOption
import com.example.ui.NowPlayingTab
import com.example.ui.theme.ErrorContainerDark
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.MetroEmerald
import com.example.ui.theme.MetroEmeraldContainer
import com.example.ui.theme.MetroOnEmerald
import com.example.ui.theme.MetroplayMonoStyle
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun NowPlayingModal(
    state: PlaybackUiState,
    lyricsState: LyricsState,
    activeTab: NowPlayingTab,
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    onSelectTab: (NowPlayingTab) -> Unit,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: (MetroTrack) -> Unit,
    onStartRadio: (MetroTrack) -> Unit,
    onToggleDownload: (MetroTrack) -> Unit,
    onAddToPlaylist: (MetroTrack) -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetSleepTimer: (SleepTimerOption) -> Unit,
    onOpenGoogleSignIn: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onRetryStream: () -> Unit
) {
    val track = state.currentTrack ?: return
    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MetroEmeraldContainer.copy(alpha = 0.62f),
                        SurfaceVoid,
                        SurfaceVoid
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("now_playing_modal")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp)
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_dismiss")
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Minimize player",
                        tint = TextPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (track.isLive) "LIVE RADIO" else "PLAYING FROM",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                    Text(
                        text = track.album?.takeIf { it.isNotBlank() } ?: if (track.isLive) "24/7 Stream" else "Queue",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { onStartRadio(track) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("now_playing_start_radio")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Radio,
                        contentDescription = "Start radio from this song",
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Main content area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    label = "now_playing_content"
                ) { tab ->
                    when (tab) {
                        NowPlayingTab.PLAYER -> {
                            PlayerTabContent(
                                track = track,
                                state = state,
                                isDownloaded = track.id in downloadedIds,
                                isDownloading = track.id in downloadingIds,
                                onToggleLike = { onToggleLike(track) },
                                onToggleDownload = { onToggleDownload(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onSetPlaybackSpeed = onSetPlaybackSpeed,
                                onSetSleepTimer = onSetSleepTimer,
                                onOpenGoogleSignIn = onOpenGoogleSignIn,
                                onSeekTo = onSeekTo,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious,
                                onToggleShuffle = onToggleShuffle,
                                onCycleRepeat = onCycleRepeat,
                                onRetryStream = onRetryStream
                            )
                        }

                        NowPlayingTab.LYRICS -> {
                            LyricsTabContent(
                                lyricsState = lyricsState,
                                positionMs = state.positionMs,
                                onSeekTo = onSeekTo
                            )
                        }

                        NowPlayingTab.QUEUE -> {
                            UpNextTabContent(
                                state = state,
                                downloadedIds = downloadedIds,
                                downloadingIds = downloadingIds,
                                onSelectQueueIndex = onSelectQueueIndex,
                                onToggleLike = onToggleLike,
                                onToggleDownload = onToggleDownload,
                                onAddToPlaylist = onAddToPlaylist
                            )
                        }
                    }
                }
            }

            // Compact transport when viewing Lyrics or Queue
            if (activeTab != NowPlayingTab.PLAYER) {
                CompactModalTransport(
                    state = state,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onSkipPrevious = onSkipPrevious
                )
            }

            // Metrolist-style bottom switcher (Player / Lyrics / Up Next)
            Surface(
                color = SurfaceContainer,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, OutlineSubtle.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp, top = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp)
                ) {
                    NowPlayingTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Surface(
                            onClick = { onSelectTab(tab) },
                            color = if (selected) SurfaceContainerHigh else Color.Transparent,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("now_playing_tab_${tab.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (tab == NowPlayingTab.QUEUE && state.queue.isNotEmpty()) {
                                        "${tab.label} (${state.queue.size})"
                                    } else {
                                        tab.label
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MetroEmerald else TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerTabContent(
    track: MetroTrack,
    state: PlaybackUiState,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    onToggleLike: () -> Unit,
    onToggleDownload: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetSleepTimer: (SleepTimerOption) -> Unit,
    onOpenGoogleSignIn: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onRetryStream: () -> Unit
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showTimerMenu by remember { mutableStateOf(false) }

    val durationMs = state.durationMs.coerceAtLeast(1L)
    val currentFraction = if (isDragging) {
        dragFraction
    } else if (track.isLive) {
        1f
    } else {
        (state.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    val artworkScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.94f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "art_scale"
    )
    val playButtonCorner by animateDpAsState(
        targetValue = if (state.isPlaying) 22.dp else 36.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "play_morph"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 14.dp)
    ) {
        // Large centered Cover Art with subtle Metrolist scale-on-play
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        ) {
            MetroArtworkImage(
                url = track.artworkUrl,
                contentDescription = "${track.title} cover art",
                cornerRadius = 20.dp,
                modifier = Modifier
                    .widthIn(max = 328.dp)
                    .aspectRatio(1f)
                    .scale(artworkScale)
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.error != null) {
                Surface(
                    color = ErrorContainerDark,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ErrorRose.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.error.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRose,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = onRetryStream,
                                color = ErrorRose,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("modal_retry_stream")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "Retry",
                                        tint = SurfaceVoid,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Retry",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SurfaceVoid
                                    )
                                }
                            }
                        }
                        if (state.error.requiresSignIn) {
                            Surface(
                                onClick = onOpenGoogleSignIn,
                                color = MetroEmerald,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("modal_sign_in_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.VerifiedUser,
                                        contentDescription = null,
                                        tint = MetroOnEmerald,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Sign in with Google",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MetroOnEmerald
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Title + Artist + Heart
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (track.isLive) LiveBadgePill()
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("modal_like_button")
                ) {
                    Icon(
                        imageVector = if (track.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (track.isLiked) "Unlike track" else "Like track",
                        tint = if (track.isLiked) MetroEmerald else TextSecondary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            // Seekable Progress Bar + tabular-nums timestamps
            Column(modifier = Modifier.fillMaxWidth()) {
                Slider(
                    value = currentFraction,
                    onValueChange = { value ->
                        if (!track.isLive) {
                            isDragging = true
                            dragFraction = value
                        }
                    },
                    onValueChangeFinished = {
                        if (!track.isLive && isDragging) {
                            isDragging = false
                            onSeekTo((dragFraction * durationMs).toLong())
                        }
                    },
                    enabled = !track.isLive && state.durationMs > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = TextPrimary,
                        activeTrackColor = MetroEmerald,
                        inactiveTrackColor = SurfaceContainerHigh,
                        disabledThumbColor = MetroEmerald,
                        disabledActiveTrackColor = MetroEmerald
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("modal_seek_slider")
                )

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val displayedPosMs = if (isDragging) {
                        (dragFraction * durationMs).toLong()
                    } else {
                        state.positionMs
                    }
                    Text(
                        text = if (track.isLive) "LIVE" else formatMillis(displayedPosMs),
                        style = MetroplayMonoStyle.copy(fontSize = 12.sp),
                        color = if (track.isLive) MetroEmerald else TextSecondary
                    )
                    val quality = state.streamQualityLabel
                    if (!quality.isNullOrBlank()) {
                        Text(
                            text = quality,
                            style = MetroplayMonoStyle.copy(fontSize = 11.sp),
                            color = TextTertiary
                        )
                    }
                    Text(
                        text = if (track.isLive) "24/7" else formatMillis(state.durationMs),
                        style = MetroplayMonoStyle.copy(fontSize = 12.sp),
                        color = TextSecondary
                    )
                }
            }

            // Metrolist Expressive Transport Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("modal_shuffle_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Toggle shuffle",
                        tint = if (state.shuffleEnabled) MetroEmerald else TextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("modal_previous_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = TextPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Surface(
                    onClick = onTogglePlayPause,
                    color = MetroEmerald,
                    shape = RoundedCornerShape(playButtonCorner),
                    modifier = Modifier
                        .size(width = 74.dp, height = 68.dp)
                        .testTag("modal_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (state.isResolvingStream || state.isBuffering) {
                            CircularProgressIndicator(
                                color = MetroOnEmerald,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                tint = MetroOnEmerald,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("modal_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Next track",
                        tint = TextPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("modal_repeat_button")
                ) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatMode.ONE) {
                            Icons.Filled.RepeatOne
                        } else {
                            Icons.Filled.Repeat
                        },
                        contentDescription = "Cycle repeat mode",
                        tint = if (state.repeatMode == RepeatMode.OFF) TextSecondary else MetroEmerald,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Practical Player Utility Row (Offline Download, Add to Playlist, Speed, Sleep Timer)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                if (!track.isLive) {
                    PlayerToolChip(
                        icon = if (isDownloaded) Icons.Outlined.DownloadDone else Icons.Outlined.Download,
                        label = when {
                            isDownloading -> "Saving…"
                            isDownloaded -> "Offline"
                            else -> "Download"
                        },
                        active = isDownloaded || isDownloading,
                        onClick = { if (!isDownloading) onToggleDownload() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("modal_download_button")
                    )
                }

                PlayerToolChip(
                    icon = Icons.Outlined.PlaylistAdd,
                    label = "Playlist",
                    active = false,
                    onClick = onAddToPlaylist,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("modal_add_playlist_button")
                )

                Box(modifier = Modifier.weight(1f)) {
                    val speedActive = kotlin.math.abs(state.playbackSpeed - 1.0f) > 0.01f
                    PlayerToolChip(
                        icon = Icons.Outlined.Speed,
                        label = "${state.playbackSpeed}x",
                        active = speedActive,
                        onClick = { showSpeedMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("modal_speed_button")
                    )
                    DropdownMenu(
                        expanded = showSpeedMenu,
                        onDismissRequest = { showSpeedMenu = false },
                        containerColor = SurfaceContainerHigh
                    ) {
                        listOf(0.8f, 1.0f, 1.15f, 1.25f, 1.5f).forEach { spd ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${spd}x",
                                        color = if (kotlin.math.abs(state.playbackSpeed - spd) < 0.01f) MetroEmerald else TextPrimary
                                    )
                                },
                                onClick = {
                                    showSpeedMenu = false
                                    onSetPlaybackSpeed(spd)
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    val timerActive = state.sleepTimerOption != SleepTimerOption.OFF && state.sleepTimerRemainingSec > 0
                    val timerLabel = if (timerActive) {
                        val m = state.sleepTimerRemainingSec / 60
                        val s = state.sleepTimerRemainingSec % 60
                        "%d:%02d".format(m, s)
                    } else {
                        "Timer"
                    }
                    PlayerToolChip(
                        icon = Icons.Outlined.Timer,
                        label = timerLabel,
                        active = timerActive,
                        onClick = { showTimerMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("modal_sleep_timer_button")
                    )
                    DropdownMenu(
                        expanded = showTimerMenu,
                        onDismissRequest = { showTimerMenu = false },
                        containerColor = SurfaceContainerHigh
                    ) {
                        SleepTimerOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        color = if (option == state.sleepTimerOption) MetroEmerald else TextPrimary
                                    )
                                },
                                onClick = {
                                    showTimerMenu = false
                                    onSetSleepTimer(option)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerToolChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (active) MetroEmeraldContainer else SurfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (active) MetroEmerald.copy(alpha = 0.55f) else OutlineSubtle),
        modifier = modifier.height(38.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) MetroEmerald else TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) MetroEmerald else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LyricsTabContent(
    lyricsState: LyricsState,
    positionMs: Long,
    onSeekTo: (Long) -> Unit
) {
    when (lyricsState) {
        is LyricsState.Idle, is LyricsState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = MetroEmerald)
                    Text(
                        text = "Loading lyrics…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        is LyricsState.Synced -> {
            val listState = rememberLazyListState()
            val activeIndex = lyricsState.lines.indexOfLast { positionMs >= it.startMs }

            LaunchedEffect(activeIndex) {
                if (activeIndex >= 0) {
                    listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
                }
            }

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(lyricsState.lines) { idx, line ->
                    val isActive = idx == activeIndex
                    Text(
                        text = line.text,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = if (isActive) 22.sp else 18.sp,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isActive) MetroEmerald else TextTertiary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSeekTo(line.startMs) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                item {
                    Text(
                        text = "Lyrics • ${lyricsState.source}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                        modifier = Modifier.padding(top = 12.dp, start = 8.dp)
                    )
                }
            }
        }

        is LyricsState.Plain -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp)
            ) {
                Text(
                    text = lyricsState.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 18.sp,
                        lineHeight = 28.sp
                    ),
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Lyrics • ${lyricsState.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }

        is LyricsState.Unavailable -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lyrics,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = lyricsState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun UpNextTabContent(
    state: PlaybackUiState,
    downloadedIds: Set<String>,
    downloadingIds: Set<String>,
    onSelectQueueIndex: (Int) -> Unit,
    onToggleLike: (MetroTrack) -> Unit,
    onToggleDownload: (MetroTrack) -> Unit,
    onAddToPlaylist: (MetroTrack) -> Unit
) {
    if (state.queue.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Up Next queue is empty",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(state.queue, key = { idx, t -> "${idx}_${t.id}" }) { index, track ->
            MetroTrackRow(
                track = track,
                isCurrent = index == state.currentIndex,
                isPlaying = state.isPlaying && index == state.currentIndex,
                onClick = { onSelectQueueIndex(index) },
                onToggleLike = { onToggleLike(track) },
                isDownloaded = track.id in downloadedIds,
                isDownloading = track.id in downloadingIds,
                onDownloadToggle = { onToggleDownload(track) },
                onAddToPlaylist = { onAddToPlaylist(track) }
            )
        }
    }
}

@Composable
private fun CompactModalTransport(
    state: PlaybackUiState,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit
) {
    Surface(
        color = SurfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            MetroArtworkImage(
                url = state.currentTrack?.artworkUrl,
                contentDescription = state.currentTrack?.title.orEmpty(),
                cornerRadius = 8.dp,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.currentTrack?.title.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatMillis(state.positionMs) + " / " + formatMillis(state.durationMs),
                    style = MetroplayMonoStyle.copy(fontSize = 11.sp),
                    color = MetroEmerald
                )
            }
            IconButton(onClick = onSkipPrevious, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = TextPrimary)
            }
            Surface(
                onClick = onTogglePlayPause,
                color = MetroEmerald,
                shape = CircleShape,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = MetroOnEmerald
                    )
                }
            }
            IconButton(onClick = onSkipNext, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = TextPrimary)
            }
        }
    }
}
