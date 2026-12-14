package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.FeedLoadState
import com.example.domain.model.MetroCardItem
import com.example.domain.model.MetroShelf
import com.example.domain.model.MetroShelfItem
import com.example.domain.model.MetroTrack
import com.example.domain.model.PlaybackUiState
import com.example.ui.components.LiveBadgePill
import com.example.ui.components.MetroMediaCard
import com.example.ui.components.MetroStatusBanner
import com.example.ui.components.MetroTrackRow
import com.example.ui.components.ShelfHeader
import com.example.ui.theme.MetroEmerald
import com.example.ui.theme.MetroOnEmerald
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.material3.minimumInteractiveComponentSize

@Composable
fun LiveScreen(
    liveState: FeedLoadState<List<MetroShelf>>,
    playbackState: PlaybackUiState,
    bottomContentPadding: Dp,
    onRetryLive: () -> Unit,
    onPlayTrack: (MetroTrack, List<MetroTrack>?) -> Unit,
    onStartRadio: (MetroTrack) -> Unit,
    onPlayNext: (MetroTrack) -> Unit,
    onOpenCard: (MetroCardItem) -> Unit,
    onToggleLike: (MetroTrack) -> Unit,
    onAddToPlaylist: (MetroTrack) -> Unit,
    onBack: (() -> Unit)? = null
) {
    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(SurfaceVoid)
    ) {
        item(key = "live_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("live_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Live & Radio",
                            style = MaterialTheme.typography.headlineLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "24/7 streams & endless mixes",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }
                LiveBadgePill()
            }
        }

        item(key = "live_hero_banner") {
            val firstLiveTrack = (liveState as? FeedLoadState.Ready)
                ?.data
                ?.flatMap { shelf -> shelf.items.mapNotNull { (it as? MetroShelfItem.TrackItem)?.track } }
                ?.firstOrNull()

            Surface(
                color = SurfaceContainer,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, OutlineSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_live_radio_banner_1797184624222),
                        contentDescription = "Live Radio Broadcast",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        SurfaceVoid.copy(alpha = 0.25f),
                                        SurfaceVoid.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    Column(
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Radio,
                                contentDescription = null,
                                tint = MetroEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "LIVE RADIO",
                                style = MaterialTheme.typography.labelSmall,
                                color = MetroEmerald
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tune in to live frequencies",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                firstLiveTrack?.let { onPlayTrack(it, null) }
                            },
                            enabled = firstLiveTrack != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MetroEmerald,
                                contentColor = MetroOnEmerald
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("live_start_radio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start Endless Mix")
                        }
                    }
                }
            }
        }

        when (liveState) {
            is FeedLoadState.Loading -> {
                item(key = "live_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MetroEmerald)
                    }
                }
            }

            is FeedLoadState.Error -> {
                item(key = "live_error") {
                    MetroStatusBanner(
                        message = liveState.message,
                        isLive = false,
                        onRetry = onRetryLive,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            is FeedLoadState.Ready -> {
                val notice = liveState.notice
                if (!notice.isNullOrBlank()) {
                    item(key = "live_notice") {
                        MetroStatusBanner(
                            message = notice,
                            isLive = liveState.isFromLiveApi,
                            onRetry = onRetryLive,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                items(liveState.data, key = { it.id }) { shelf ->
                    val tracks = shelf.items.mapNotNull { (it as? MetroShelfItem.TrackItem)?.track }
                    val cards = shelf.items.mapNotNull { (it as? MetroShelfItem.CardItem)?.card }

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ShelfHeader(
                            title = shelf.title,
                            subtitle = shelf.subtitle,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        if (tracks.isNotEmpty()) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                tracks.forEach { track ->
                                    MetroTrackRow(
                                        track = track,
                                        isCurrent = track.id == playbackState.currentTrack?.id,
                                        isPlaying = playbackState.isPlaying && track.id == playbackState.currentTrack?.id,
                                        onClick = { onPlayTrack(track, tracks) },
                                        onToggleLike = { onToggleLike(track) },
                                        onStartRadio = { onStartRadio(track) },
                                        onPlayNext = { onPlayNext(track) },
                                        onAddToPlaylist = { onAddToPlaylist(track) }
                                    )
                                }
                            }
                        }
                        if (cards.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(cards, key = { it.id }) { card ->
                                    MetroMediaCard(
                                        card = card,
                                        onClick = { onOpenCard(card) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
