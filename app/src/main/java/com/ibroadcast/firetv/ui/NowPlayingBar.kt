package com.ibroadcast.firetv.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.ibroadcast.firetv.R
import com.ibroadcast.firetv.data.AutoVisualizerDelay
import com.ibroadcast.firetv.data.BitrateOption
import com.ibroadcast.firetv.data.RepeatModeOption
import com.ibroadcast.firetv.playback.PlaybackUiState
import kotlinx.coroutines.delay

@Composable
fun NowPlayingBar(
    playback: PlaybackUiState,
    activeRadioTitle: String?,
    artworkUrl: String?,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenFull: () -> Unit,
) {
    val track = playback.currentTrack ?: return
    val progress = if (playback.durationMs > 0) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceDark)
            .border(1.dp, SurfaceElevated),
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp),
            color = BrandPrimary,
            trackColor = SurfaceElevated,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val infoInteraction = remember { MutableInteractionSource() }
            val infoFocused by infoInteraction.collectIsFocusedAsState()
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (infoFocused) SurfaceHighlight else Color.Transparent)
                    .border(
                        width = if (infoFocused) 2.5.dp else 0.dp,
                        color = if (infoFocused) Color.White else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                    )
                    .clickable(interactionSource = infoInteraction, indication = null) { onOpenFull() }
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtworkBox(artworkUrl = artworkUrl, sizeDp = 48)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!activeRadioTitle.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(BrandPrimary)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text("RADIO", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = track.title,
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = buildString {
                            append("${track.artistName} • ${track.albumName}")
                            if (!activeRadioTitle.isNullOrBlank()) append("  |  $activeRadioTitle")
                        },
                        color = TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Fixed-size slot so toggling buffering never shifts Row slots or drops D-pad focus
            Box(
                modifier = Modifier.size(22.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (playback.isBuffering) {
                    CircularProgressIndicator(
                        color = BrandAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = "${formatDuration(playback.positionMs)} / ${formatDuration(playback.durationMs)}",
                color = TextSecondary,
                fontSize = 13.sp,
            )

            Spacer(modifier = Modifier.width(16.dp))

            TvIconButton(
                icon = Icons.Default.Shuffle,
                contentDesc = "Shuffle",
                active = playback.shuffleEnabled,
                sizeDp = 42,
                onClick = onToggleShuffle,
            )
            Spacer(modifier = Modifier.width(8.dp))
            TvIconButton(icon = Icons.Default.SkipPrevious, contentDesc = "Previous", onClick = onPrev)
            Spacer(modifier = Modifier.width(8.dp))
            TvIconButton(
                icon = if (playback.shouldShowPause) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDesc = if (playback.shouldShowPause) "Pause" else "Play",
                highlighted = true,
                onClick = onTogglePlayPause,
            )
            Spacer(modifier = Modifier.width(8.dp))
            TvIconButton(icon = Icons.Default.SkipNext, contentDesc = "Next", onClick = onNext)
            Spacer(modifier = Modifier.width(8.dp))
            TvIconButton(
                icon = if (playback.repeatMode == RepeatModeOption.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                contentDesc = playback.repeatMode.label,
                active = playback.repeatMode != RepeatModeOption.OFF,
                sizeDp = 42,
                onClick = onCycleRepeat,
            )
        }
    }
}

@Composable
fun NowPlayingFullScreen(
    playback: PlaybackUiState,
    activeRadioTitle: String?,
    bitrate: BitrateOption,
    autoVisualizerDelay: AutoVisualizerDelay = AutoVisualizerDelay.OFF,
    artworkUrl: String?,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRewind: () -> Unit,
    onFastForward: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onStartTrackRadio: () -> Unit,
    onOpenQueue: () -> Unit,
) {
    var showVisualizer by remember { mutableStateOf(false) }
    var lastActivityMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Auto-fade into MilkDrop when sitting idle on Now Playing while music is playing
    LaunchedEffect(showVisualizer, playback.isPlaying, autoVisualizerDelay, lastActivityMs) {
        if (!showVisualizer && playback.isPlaying && autoVisualizerDelay.seconds > 0) {
            val waitMs = autoVisualizerDelay.seconds * 1000L
            delay(waitMs)
            if (System.currentTimeMillis() - lastActivityMs >= waitMs - 150L) {
                showVisualizer = true
            }
        }
    }

    Crossfade(
        targetState = showVisualizer,
        animationSpec = tween(durationMillis = 700),
        label = "now_playing_milkdrop_fade",
    ) { inVisualizer ->
        if (inVisualizer) {
            MilkDropVisualizer(
                playback = playback,
                artworkUrl = artworkUrl,
                onTogglePlayPause = onTogglePlayPause,
                onPrevTrack = onPrev,
                onNextTrack = onNext,
                onClose = {
                    lastActivityMs = System.currentTimeMillis()
                    showVisualizer = false
                },
            )
            return@Crossfade
        }

        val track = playback.currentTrack
        val progress = if (playback.durationMs > 0) {
            (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onPreviewKeyEvent {
                    lastActivityMs = System.currentTimeMillis()
                    false
                }
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF242424), BgDark),
                    )
                )
                .padding(56.dp),
        ) {
        // Subtle top-left iBroadcast logo watermark
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            Image(
                painter = painterResource(id = R.drawable.ib_logo_badge),
                contentDescription = "iBroadcast",
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(6.dp)),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = if (!activeRadioTitle.isNullOrBlank()) "RADIO • ${activeRadioTitle.uppercase()}" else "NOW PLAYING",
                color = if (!activeRadioTitle.isNullOrBlank()) BrandAccent else TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.5.sp,
            )
        }

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(48.dp),
        ) {
            ArtworkBox(artworkUrl = artworkUrl, sizeDp = 310)

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track?.title ?: "Nothing Playing",
                    color = TextPrimary,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = track?.artistName.orEmpty(),
                    color = BrandAccent,
                    fontSize = 22.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = track?.albumName.orEmpty(),
                    color = TextSecondary,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                // Metadata badges (Year, Genre, Quality, Rating)
                if (track != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (track.year > 0) MetadataPill("${track.year}")
                        if (track.genre.isNotBlank()) MetadataPill(track.genre)
                        MetadataPill(bitrate.label)
                        if (track.rating > 0) MetadataPill("★".repeat(track.rating.coerceAtMost(5)))
                    }
                }

                if (!playback.error.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(text = playback.error, color = AccentRed, fontSize = 14.sp)
                }

                Spacer(modifier = Modifier.height(24.dp))

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = BrandPrimary,
                    trackColor = SurfaceElevated,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(formatDuration(playback.positionMs), color = TextSecondary, fontSize = 14.sp)
                    Text(
                        if (playback.queueSize > 0) "Track ${playback.queueIndex + 1} of ${playback.queueSize}" else "",
                        color = TextSecondary,
                        fontSize = 14.sp,
                    )
                    Text(formatDuration(playback.durationMs), color = TextSecondary, fontSize = 14.sp)
                }

                Spacer(modifier = Modifier.height(26.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TvIconButton(
                        icon = Icons.Default.Shuffle,
                        contentDesc = "Shuffle",
                        active = playback.shuffleEnabled,
                        onClick = onToggleShuffle,
                    )
                    TvIconButton(icon = Icons.Default.SkipPrevious, contentDesc = "Previous", onClick = onPrev)
                    TvIconButton(icon = Icons.Default.FastRewind, contentDesc = "Rewind 15s", onClick = onRewind)
                    TvIconButton(
                        icon = if (playback.shouldShowPause) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDesc = if (playback.shouldShowPause) "Pause" else "Play",
                        highlighted = true,
                        sizeDp = 62,
                        onClick = onTogglePlayPause,
                    )
                    TvIconButton(icon = Icons.Default.FastForward, contentDesc = "Forward 15s", onClick = onFastForward)
                    TvIconButton(icon = Icons.Default.SkipNext, contentDesc = "Next", onClick = onNext)
                    TvIconButton(
                        icon = if (playback.repeatMode == RepeatModeOption.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDesc = playback.repeatMode.label,
                        active = playback.repeatMode != RepeatModeOption.OFF,
                        onClick = onCycleRepeat,
                    )
                    TvIconButton(
                        icon = Icons.Default.Radio,
                        contentDesc = "Start Song Radio",
                        active = !activeRadioTitle.isNullOrBlank(),
                        onClick = onStartTrackRadio,
                    )
                    TvIconButton(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDesc = "Up Next Queue",
                        onClick = onOpenQueue,
                    )
                    TvIconButton(
                        icon = Icons.Default.GraphicEq,
                        contentDesc = "MilkDrop Visualizer",
                        onClick = { showVisualizer = true },
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                val vizInteraction = remember { MutableInteractionSource() }
                val vizFocused by vizInteraction.collectIsFocusedAsState()
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (vizFocused) Color.White else SurfaceElevated)
                        .border(
                            width = if (vizFocused) 2.dp else 1.dp,
                            color = if (vizFocused) Color.White else SurfaceHighlight,
                            shape = RoundedCornerShape(10.dp),
                        )
                        .clickable(interactionSource = vizInteraction, indication = null) {
                            showVisualizer = true
                        }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = if (vizFocused) BgDark else BrandAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Launch MilkDrop Visualizer",
                        color = if (vizFocused) BgDark else TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun MetadataPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(SurfaceElevated)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text = text, color = BrandSilver, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun TvIconButton(
    icon: ImageVector,
    contentDesc: String,
    highlighted: Boolean = false,
    active: Boolean = false,
    sizeDp: Int = 44,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val bg = when {
        focused -> Color.White
        highlighted -> BrandPrimary
        active -> SurfaceHighlight
        else -> Color.Transparent
    }
    val tint = when {
        focused -> BgDark
        highlighted -> Color.White
        active -> Color.White
        else -> TextSecondary
    }
    Box(
        modifier = Modifier
            .scale(if (focused) 1.12f else 1f)
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bg)
            .border(
                width = when {
                    focused -> 2.5.dp
                    active -> 1.5.dp
                    else -> 0.dp
                },
                color = when {
                    focused -> Color.White
                    active -> BrandAccent
                    else -> Color.Transparent
                },
                shape = CircleShape,
            )
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = tint,
            modifier = Modifier.size((sizeDp * 0.56f).dp),
        )
    }
}

@Composable
fun ArtworkBox(artworkUrl: String?, sizeDp: Int) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceElevated),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.ib_placeholder_art),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600
    val min = (totalSec % 3600) / 60
    val sec = totalSec % 60
    return if (hrs > 0) "%d:%02d:%02d".format(hrs, min, sec) else "%d:%02d".format(min, sec)
}
