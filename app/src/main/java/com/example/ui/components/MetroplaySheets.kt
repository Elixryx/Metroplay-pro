package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.AccountSession
import com.example.domain.model.BrowseCollectionDetail
import com.example.domain.model.MetroCardItem
import com.example.domain.model.MetroTrack
import com.example.domain.model.PlaybackUiState
import com.example.domain.model.WrappedSummary
import com.example.ui.theme.ErrorRose
import com.example.ui.theme.MetroEmerald
import com.example.ui.theme.MetroGreen
import com.example.ui.theme.MetroMintBright
import com.example.ui.theme.MetroOnEmerald
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionDetailSheet(
    detail: BrowseCollectionDetail,
    isLoading: Boolean,
    playbackState: PlaybackUiState,
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onPlayTrack: (MetroTrack, List<MetroTrack>) -> Unit,
    onStartRadio: (MetroTrack) -> Unit,
    onPlayNext: (MetroTrack) -> Unit,
    onOpenCard: (MetroCardItem) -> Unit,
    onToggleLike: (MetroTrack) -> Unit,
    onDownloadToggle: (MetroTrack) -> Unit,
    onAddToPlaylist: (MetroTrack) -> Unit,
    onSaveCollection: (BrowseCollectionDetail) -> Unit,
    onRemoveTrackFromPlaylist: ((String, MetroTrack) -> Unit)? = null,
    onDeletePlaylist: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceContainer,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                MetroArtworkImage(
                    url = detail.artworkUrl,
                    contentDescription = detail.title,
                    cornerRadius = 14.dp,
                    modifier = Modifier.size(84.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = detail.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = detail.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        detail.tracks.firstOrNull()?.let { first ->
                            onPlayTrack(first, detail.tracks)
                        }
                    },
                    enabled = detail.tracks.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MetroEmerald,
                        contentColor = MetroOnEmerald
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("collection_play_all")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Play All")
                }

                OutlinedButton(
                    onClick = {
                        if (detail.tracks.isNotEmpty()) {
                            val shuffled = detail.tracks.shuffled()
                            onPlayTrack(shuffled.first(), shuffled)
                        }
                    },
                    enabled = detail.tracks.isNotEmpty(),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Shuffle, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Shuffle", color = TextPrimary)
                }

                if (detail.isOwnedPlaylist && onDeletePlaylist != null) {
                    OutlinedButton(
                        onClick = { onDeletePlaylist(detail.id) },
                        border = BorderStroke(1.dp, ErrorRose.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("collection_delete_playlist")
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete playlist", tint = ErrorRose)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onSaveCollection(detail) },
                        border = BorderStroke(1.dp, OutlineSubtle),
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(Icons.Filled.BookmarkAdd, contentDescription = "Save to Library", tint = MetroEmerald)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!detail.errorMessage.isNullOrBlank()) {
                Surface(
                    color = SurfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Text(
                        text = detail.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (isLoading && detail.tracks.isEmpty() && detail.subCollections.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MetroEmerald)
                }
            } else if (detail.tracks.isEmpty() && detail.subCollections.isEmpty() && detail.errorMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No tracks yet. Add songs using the + option on any track.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (detail.subCollections.isNotEmpty()) {
                        item(key = "sub_collections_row") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 4.dp)
                            ) {
                                items(detail.subCollections, key = { it.id }) { card ->
                                    MetroMediaCard(
                                        card = card,
                                        onClick = { onOpenCard(card) }
                                    )
                                }
                            }
                        }
                    }
                    items(detail.tracks, key = { it.id }) { track ->
                        MetroTrackRow(
                            track = track,
                            isCurrent = track.id == playbackState.currentTrack?.id,
                            isPlaying = playbackState.isPlaying && track.id == playbackState.currentTrack?.id,
                            onClick = { onPlayTrack(track, detail.tracks) },
                            onToggleLike = { onToggleLike(track) },
                            onStartRadio = { onStartRadio(track) },
                            onPlayNext = { onPlayNext(track) },
                            isDownloaded = track.id in downloadedIds,
                            isDownloading = track.id in downloadingIds,
                            onDownloadToggle = { onDownloadToggle(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onRemoveFromPlaylist = if (detail.isOwnedPlaylist && onRemoveTrackFromPlaylist != null) {
                                { onRemoveTrackFromPlaylist(detail.id, track) }
                            } else null
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSessionSheet(
    session: AccountSession,
    isConnecting: Boolean,
    feedback: String?,
    onDismiss: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onSyncLibrary: () -> Unit,
    onConnectCookie: (cookie: String, displayName: String) -> Unit,
    onSignOut: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAdvancedCookie by remember { mutableStateOf(false) }
    var cookieInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceContainer,
        contentColor = TextPrimary
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (session.isSignedIn && !session.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = session.avatarUrl,
                        contentDescription = session.accountName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(SurfaceContainerHigh)
                    ) {
                        Icon(
                            imageVector = if (session.isSignedIn) Icons.Outlined.VerifiedUser else Icons.Outlined.AccountCircle,
                            contentDescription = null,
                            tint = MetroEmerald,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (session.isSignedIn) session.accountName else "YouTube Music Account",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (session.isSignedIn) {
                            "Connected • ${session.accountHandle}"
                        } else {
                            "Guest mode • Sign in with Google to sync"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MetroEmerald
                    )
                }
            }

            Surface(
                color = SurfaceContainerHigh,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, OutlineSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MetroEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Sign in directly with your Google account to sync YouTube Music Likes, playlists, uploads, albums, and playback verification. Credentials stay encrypted on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            if (!feedback.isNullOrBlank()) {
                val isErr = feedback.contains("Failed", ignoreCase = true) ||
                    feedback.contains("must contain", ignoreCase = true)
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isErr) ErrorRose else MetroEmerald
                )
            }

            if (session.isSignedIn) {
                Button(
                    onClick = onSyncLibrary,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MetroEmerald,
                        contentColor = MetroOnEmerald
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("session_sync_button")
                ) {
                    Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sync YouTube Music Library")
                }

                OutlinedButton(
                    onClick = onGoogleSignIn,
                    border = BorderStroke(1.dp, OutlineSubtle),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Switch Google Account", color = TextPrimary)
                }

                OutlinedButton(
                    onClick = onSignOut,
                    border = BorderStroke(1.dp, ErrorRose.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("session_sign_out_button")
                ) {
                    Text("Sign Out", color = ErrorRose)
                }
            } else {
                Button(
                    onClick = onGoogleSignIn,
                    enabled = !isConnecting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MetroEmerald,
                        contentColor = MetroOnEmerald
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("google_login_button")
                ) {
                    if (isConnecting) {
                        CircularProgressIndicator(
                            color = MetroOnEmerald,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Outlined.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = if (isConnecting) "Connecting…" else "Continue with Google",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                TextButton(
                    onClick = { showAdvancedCookie = !showAdvancedCookie },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = if (showAdvancedCookie) "Hide advanced cookie entry" else "Advanced: Connect with session cookie",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }

                if (showAdvancedCookie) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cookieInput,
                        onValueChange = { cookieInput = it },
                        label = { Text("YouTube Music Cookie") },
                        placeholder = { Text("Paste SAPISID / __Secure-3PAPISID cookie") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("session_cookie_input")
                    )
                    OutlinedButton(
                        onClick = { onConnectCookie(cookieInput, nameInput) },
                        enabled = !isConnecting && cookieInput.isNotBlank(),
                        border = BorderStroke(1.dp, MetroEmerald.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("session_connect_button")
                    ) {
                        Text("Connect Cookie", color = MetroEmerald)
                    }
                }
            }

            Text(
                text = "Local Likes, playlists, and offline downloads remain on this device even while signed out.",
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    track: MetroTrack,
    playlists: List<MetroCardItem>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (MetroCardItem) -> Unit,
    onCreatePlaylistAndAdd: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newTitle by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceContainer,
        contentColor = TextPrimary
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetroArtworkImage(
                    url = track.artworkUrl,
                    contentDescription = track.title,
                    cornerRadius = 8.dp,
                    modifier = Modifier.size(48.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Add to playlist",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "${track.title} • ${track.artist}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    placeholder = { Text("Create new playlist…") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_to_playlist_new_input")
                )
                Button(
                    onClick = {
                        if (newTitle.isNotBlank()) {
                            onCreatePlaylistAndAdd(newTitle)
                        }
                    },
                    enabled = newTitle.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MetroEmerald,
                        contentColor = MetroOnEmerald
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_to_playlist_create_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Create and add")
                }
            }

            if (playlists.isEmpty()) {
                Surface(
                    color = SurfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No playlists yet — enter a name above to create one and add this track.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(playlists, key = { it.id }) { pl ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceContainerHigh)
                                .clickable { onSelectPlaylist(pl) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("playlist_picker_${pl.id}")
                        ) {
                            MetroArtworkImage(
                                url = pl.artworkUrl,
                                contentDescription = pl.title,
                                cornerRadius = 8.dp,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = pl.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.PlaylistAdd,
                                contentDescription = "Add",
                                tint = MetroEmerald
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListeningHistorySheet(
    tracks: List<MetroTrack>,
    playbackState: PlaybackUiState,
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onPlayTrack: (MetroTrack, List<MetroTrack>) -> Unit,
    onStartRadio: (MetroTrack) -> Unit,
    onPlayNext: (MetroTrack) -> Unit,
    onToggleLike: (MetroTrack) -> Unit,
    onDownloadToggle: (MetroTrack) -> Unit,
    onAddToPlaylist: (MetroTrack) -> Unit,
    onClearHistory: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceContainer,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Listening History",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "${tracks.size} recently played tracks",
                        style = MaterialTheme.typography.labelMedium,
                        color = MetroEmerald
                    )
                }
                if (tracks.isNotEmpty()) {
                    TextButton(onClick = onClearHistory) {
                        Text("Clear", color = ErrorRose)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (tracks.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                ) {
                    Text(
                        text = "Songs you play will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(tracks, key = { it.id }) { track ->
                        MetroTrackRow(
                            track = track,
                            isCurrent = track.id == playbackState.currentTrack?.id,
                            isPlaying = playbackState.isPlaying && track.id == playbackState.currentTrack?.id,
                            onClick = { onPlayTrack(track, tracks) },
                            onToggleLike = { onToggleLike(track) },
                            onStartRadio = { onStartRadio(track) },
                            onPlayNext = { onPlayNext(track) },
                            isDownloaded = track.id in downloadedIds,
                            isDownloading = track.id in downloadingIds,
                            onDownloadToggle = { onDownloadToggle(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WrappedSummarySheet(
    summary: WrappedSummary,
    playbackState: PlaybackUiState,
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onPlayTrack: (MetroTrack, List<MetroTrack>) -> Unit,
    onStartRadio: (MetroTrack) -> Unit,
    onPlayNext: (MetroTrack) -> Unit,
    onToggleLike: (MetroTrack) -> Unit,
    onDownloadToggle: (MetroTrack) -> Unit,
    onAddToPlaylist: (MetroTrack) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceContainer,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .padding(horizontal = 16.dp)
        ) {
            Surface(
                color = MetroGreen,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    WrappedScallopedBadge(yearShort = (summary.year % 100).toString())
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Your ${summary.year} Listening Recap",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Top artist: ${summary.topArtist}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MetroMintBright
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                WrappedStatPill("Plays", summary.totalPlays.toString(), Modifier.weight(1f))
                WrappedStatPill("Liked", summary.likedCount.toString(), Modifier.weight(1f))
                WrappedStatPill("Saved", summary.savedCount.toString(), Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Most Played Songs",
                    style = MaterialTheme.typography.titleMedium,
                    color = MetroEmerald,
                    modifier = Modifier.weight(1f)
                )
                if (summary.topTracks.isNotEmpty()) {
                    Button(
                        onClick = { onPlayTrack(summary.topTracks.first(), summary.topTracks) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MetroEmerald,
                            contentColor = MetroOnEmerald
                        ),
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Play Recap")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(summary.topTracks, key = { it.id }) { track ->
                    MetroTrackRow(
                        track = track,
                        isCurrent = track.id == playbackState.currentTrack?.id,
                        isPlaying = playbackState.isPlaying && track.id == playbackState.currentTrack?.id,
                        onClick = { onPlayTrack(track, summary.topTracks) },
                        onToggleLike = { onToggleLike(track) },
                        onStartRadio = { onStartRadio(track) },
                        onPlayNext = { onPlayNext(track) },
                        isDownloaded = track.id in downloadedIds,
                        isDownloading = track.id in downloadingIds,
                        onDownloadToggle = { onDownloadToggle(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WrappedStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SurfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 10.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MetroEmerald
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }
    }
}
