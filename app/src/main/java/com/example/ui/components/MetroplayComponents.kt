package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.MetroCardItem
import com.example.domain.model.MetroTrack
import com.example.ui.theme.LiveBeaconBg
import com.example.ui.theme.LiveBeaconRed
import com.example.ui.theme.MetroEmerald
import com.example.ui.theme.MetroGreen
import com.example.ui.theme.MetroOnEmerald
import com.example.ui.theme.MetroplayMonoStyle
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceVoid
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.domain.model.AccountSession
import com.example.domain.model.SmartLibraryKind
import com.example.ui.theme.MetroMintBright
import com.example.ui.theme.MetroNavIndicator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MetrolistTopBar(
    title: String,
    accountSession: AccountSession,
    onOpenHistory: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenSessionSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp
            ),
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )

        IconButton(
            onClick = onOpenHistory,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("topbar_history_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = "Listening history",
                tint = TextPrimary,
                modifier = Modifier.size(23.dp)
            )
        }

        IconButton(
            onClick = onOpenLive,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("topbar_live_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Group,
                contentDescription = "Live radio & together",
                tint = TextPrimary,
                modifier = Modifier.size(23.dp)
            )
        }

        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(onClick = onOpenSessionSheet)
                .testTag("topbar_avatar_button"),
            contentAlignment = Alignment.Center
        ) {
            when {
                accountSession.isSignedIn && !accountSession.avatarUrl.isNullOrBlank() -> {
                    AsyncImage(
                        model = accountSession.avatarUrl,
                        contentDescription = accountSession.accountName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.5.dp,
                                color = MetroEmerald,
                                shape = CircleShape
                            )
                    )
                }
                accountSession.isSignedIn -> {
                    val initial = accountSession.accountName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "Y"
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MetroEmerald)
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MetroOnEmerald
                        )
                    }
                }
                else -> {
                    Icon(
                        imageVector = Icons.Outlined.AccountCircle,
                        contentDescription = "Sign in with Google",
                        tint = TextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MetroArtworkImage(
    url: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
    isCircular: Boolean = false
) {
    val shape = if (isCircular) CircleShape else RoundedCornerShape(cornerRadius)
    AsyncImage(
        model = url,
        contentDescription = contentDescription,
        placeholder = painterResource(id = R.drawable.img_cover_fallback_1797184622428),
        error = painterResource(id = R.drawable.img_cover_fallback_1797184622428),
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(shape)
            .background(SurfaceContainerHigh)
    )
}

@Composable
fun MetroPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MetroNavIndicator else SurfaceContainer,
        animationSpec = tween(180),
        label = "chip_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) MetroMintBright else TextPrimary,
        animationSpec = tween(180),
        label = "chip_text"
    )
    Surface(
        onClick = onClick,
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        border = if (selected) BorderStroke(1.dp, MetroEmerald.copy(alpha = 0.45f)) else null,
        modifier = modifier.height(36.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 15.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun WrappedScallopedBadge(
    yearShort: String = "26",
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(62.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension * 0.48f
            val innerR = size.minDimension * 0.39f
            val points = 24
            val path = Path()
            for (i in 0 until points) {
                val angle = (i * 2.0 * PI / points) - PI / 2.0
                val r = if (i % 2 == 0) outerR else innerR
                val x = cx + (r * cos(angle)).toFloat()
                val y = cy + (r * sin(angle)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path = path, color = MetroMintBright)
        }
        Text(
            text = yearShort,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            ),
            color = MetroOnEmerald
        )
    }
}

@Composable
fun SurpriseDiceTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = Color(0xFF33442F),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .aspectRatio(1f)
            .testTag("speed_dial_random_tile")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val r = w * 0.085f
            val dotColor = Color(0xFFDCF8DC)
            val offsets = listOf(
                Offset(w * 0.28f, h * 0.28f),
                Offset(w * 0.72f, h * 0.28f),
                Offset(w * 0.50f, h * 0.50f),
                Offset(w * 0.28f, h * 0.72f),
                Offset(w * 0.72f, h * 0.72f)
            )
            offsets.forEach { center ->
                drawCircle(color = dotColor, radius = r, center = center)
            }
        }
    }
}

@Composable
fun SmartLibraryTileArtwork(
    kind: SmartLibraryKind,
    modifier: Modifier = Modifier
) {
    val (c1, c2, waveColor, iconColor, icon) = when (kind) {
        SmartLibraryKind.LIKED -> SmartTilePalette(
            Color(0xFFFF4081), Color(0xFFFF7AA8), Color(0xFFD81B60), Color(0xFF4A0720), Icons.Filled.Favorite
        )
        SmartLibraryKind.DOWNLOADED -> SmartTilePalette(
            Color(0xFFFFB74D), Color(0xFFFFD54F), Color(0xFFFB8C00), Color(0xFF4E2D00), Icons.Outlined.Download
        )
        SmartLibraryKind.TOP_100 -> SmartTilePalette(
            Color(0xFF9DF09E), Color(0xFFD7FFBE), Color(0xFF66D172), Color(0xFF17441E), Icons.AutoMirrored.Filled.TrendingUp
        )
        SmartLibraryKind.CACHED -> SmartTilePalette(
            Color(0xFF5D6FE8), Color(0xFFB4F054), Color(0xFF4251C7), Color(0xFF18224A), Icons.Outlined.Sync
        )
        SmartLibraryKind.UPLOADED -> SmartTilePalette(
            Color(0xFF64B5F6), Color(0xFFA7E9FF), Color(0xFF2196F3), Color(0xFF0A2E5C), Icons.Outlined.CloudUpload
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(c1, c2)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                color = waveColor.copy(alpha = 0.45f),
                radius = w * 0.48f,
                center = Offset(w * 0.15f, h * 0.25f)
            )
            drawCircle(
                color = c2.copy(alpha = 0.42f),
                radius = w * 0.44f,
                center = Offset(w * 0.88f, h * 0.78f)
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(38.dp)
        )
    }
}

private data class SmartTilePalette(
    val start: Color,
    val end: Color,
    val wave: Color,
    val iconTint: Color,
    val icon: ImageVector
)

@Composable
fun MetroTrackRow(
    track: MetroTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggleLike: (() -> Unit)? = null,
    onStartRadio: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    isDownloaded: Boolean = false,
    isDownloading: Boolean = false,
    onDownloadToggle: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val rowBg = if (isCurrent) SurfaceContainerHigh.copy(alpha = 0.65f) else Color.Transparent
    val hasOverflow = onStartRadio != null ||
        onPlayNext != null ||
        onAddToPlaylist != null ||
        onDownloadToggle != null ||
        onRemoveFromPlaylist != null

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(rowBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("track_row_${track.id}")
    ) {
        Box(
            modifier = Modifier.size(50.dp),
            contentAlignment = Alignment.Center
        ) {
            MetroArtworkImage(
                url = track.artworkUrl,
                contentDescription = "${track.title} cover art",
                cornerRadius = 8.dp,
                modifier = Modifier.fillMaxSize()
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceVoid.copy(alpha = 0.58f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Playing" else "Selected",
                        tint = MetroEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) MetroEmerald else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (track.isExplicit) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(SurfaceContainerHigh)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "E",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                if (track.isLive) {
                    LiveBadgePill()
                }
                if (isDownloading) {
                    CircularProgressIndicator(
                        color = MetroEmerald,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(12.dp)
                    )
                } else if (isDownloaded) {
                    Icon(
                        imageVector = Icons.Outlined.DownloadDone,
                        contentDescription = "Downloaded offline",
                        tint = MetroEmerald,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = if (!track.isLive && track.durationText.isNotBlank()) {
                        "${track.artist} • ${track.durationText}"
                    } else {
                        track.artist
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }

        if (onToggleLike != null) {
            IconButton(
                onClick = onToggleLike,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("like_button_${track.id}")
            ) {
                Icon(
                    imageVector = if (track.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (track.isLiked) "Remove from Liked Songs" else "Like track",
                    tint = if (track.isLiked) MetroEmerald else TextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        if (hasOverflow) {
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Track options",
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = SurfaceContainerHigh
                ) {
                    if (onPlayNext != null) {
                        DropdownMenuItem(
                            text = { Text("Play next", color = TextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Outlined.QueueMusic, contentDescription = null, tint = TextPrimary)
                            },
                            onClick = {
                                showMenu = false
                                onPlayNext()
                            }
                        )
                    }
                    if (onAddToPlaylist != null) {
                        DropdownMenuItem(
                            text = { Text("Add to playlist", color = TextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Outlined.PlaylistAdd, contentDescription = null, tint = MetroEmerald)
                            },
                            onClick = {
                                showMenu = false
                                onAddToPlaylist()
                            }
                        )
                    }
                    if (onDownloadToggle != null && !track.isLive) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = when {
                                        isDownloading -> "Downloading…"
                                        isDownloaded -> "Remove download"
                                        else -> "Download offline"
                                    },
                                    color = TextPrimary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isDownloaded) Icons.Outlined.DownloadDone else Icons.Outlined.Download,
                                    contentDescription = null,
                                    tint = if (isDownloaded) MetroEmerald else TextPrimary
                                )
                            },
                            onClick = {
                                showMenu = false
                                if (!isDownloading) onDownloadToggle()
                            }
                        )
                    }
                    if (onStartRadio != null) {
                        DropdownMenuItem(
                            text = { Text("Start radio", color = TextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Radio, contentDescription = null, tint = MetroEmerald)
                            },
                            onClick = {
                                showMenu = false
                                onStartRadio()
                            }
                        )
                    }
                    if (onToggleLike != null) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (track.isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
                                    color = TextPrimary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (track.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (track.isLiked) MetroEmerald else TextPrimary
                                )
                            },
                            onClick = {
                                showMenu = false
                                onToggleLike()
                            }
                        )
                    }
                    if (onRemoveFromPlaylist != null) {
                        DropdownMenuItem(
                            text = { Text("Remove from playlist", color = TextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = TextSecondary)
                            },
                            onClick = {
                                showMenu = false
                                onRemoveFromPlaylist()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MetroMediaCard(
    card: MetroCardItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(148.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(4.dp)
            .testTag("media_card_${card.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        ) {
            MetroArtworkImage(
                url = card.artworkUrl,
                contentDescription = card.title,
                cornerRadius = 12.dp,
                isCircular = card.isRoundAvatar,
                modifier = Modifier.fillMaxSize()
            )
            if (card.isLive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    LiveBadgePill()
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = card.title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = card.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LiveBadgePill(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(LiveBeaconBg)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(LiveBeaconRed.copy(alpha = dotAlpha))
        )
        Text(
            text = "LIVE",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = LiveBeaconRed
        )
    }
}

@Composable
fun MetroStatusBanner(
    message: String,
    isLive: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SurfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isLive) MetroGreen else Color(0xFFF5A623))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = onRetry,
                color = SurfaceContainerHigh,
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("banner_retry_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Retry",
                        tint = MetroEmerald,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Retry",
                        style = MaterialTheme.typography.labelLarge,
                        color = MetroEmerald
                    )
                }
            }
        }
    }
}

@Composable
fun ShelfHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(1.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (actionLabel != null && onActionClick != null) {
            Surface(
                onClick = onActionClick,
                color = Color.Transparent,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, OutlineSubtle),
                modifier = Modifier.testTag("shelf_action_${title.lowercase().replace(' ', '_')}")
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun QuickPickCarouselRow(
    tracks: List<MetroTrack>,
    currentTrackId: String?,
    isPlaying: Boolean,
    onTrackClick: (MetroTrack) -> Unit,
    onToggleLike: (MetroTrack) -> Unit,
    onStartRadio: ((MetroTrack) -> Unit)? = null,
    onPlayNext: ((MetroTrack) -> Unit)? = null,
    downloadedIds: Set<String> = emptySet(),
    downloadingIds: Set<String> = emptySet(),
    onDownloadToggle: ((MetroTrack) -> Unit)? = null,
    onAddToPlaylist: ((MetroTrack) -> Unit)? = null
) {
    val chunked = tracks.chunked(4)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(chunked) { columnTracks ->
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.width(322.dp)
            ) {
                columnTracks.forEach { track ->
                    MetroTrackRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying && track.id == currentTrackId,
                        onClick = { onTrackClick(track) },
                        onToggleLike = { onToggleLike(track) },
                        onStartRadio = onStartRadio?.let { { it(track) } },
                        onPlayNext = onPlayNext?.let { { it(track) } },
                        isDownloaded = track.id in downloadedIds,
                        isDownloading = track.id in downloadingIds,
                        onDownloadToggle = onDownloadToggle?.let { { it(track) } },
                        onAddToPlaylist = onAddToPlaylist?.let { { it(track) } }
                    )
                }
            }
        }
    }
}

fun formatMillis(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val hours = totalSec / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, mins, secs)
    } else {
        "%d:%02d".format(mins, secs)
    }
}
