package com.ibroadcast.firetv.ui

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ibroadcast.firetv.data.Track
import com.ibroadcast.firetv.playback.PlaybackUiState
import com.ibroadcast.firetv.playback.VisualizerAudioBridge
import kotlinx.coroutines.delay
import nl.neerdael.projectm.core.ProjectMCore
import nl.neerdael.projectm.core.ProjectMJNI
import nl.neerdael.projectm.core.VisualizerRenderer
import nl.neerdael.projectm.core.VisualizerView

private val MILKDROP_CATEGORIES = listOf(
    "auto" to "Auto (Genre)",
    "all" to "All Presets",
    "chill" to "Chill",
    "normal" to "Normal",
    "intense" to "Intense",
)

private val CHILL_GENRE_REGEX = Regex(
    "\\b(" + listOf(
        "ambient", "downtempo", "chill", "chillout", "chill-out", "lounge",
        "lo-fi", "lofi", "acoustic", "jazz", "classical", "soundtrack",
        "score", "scores", "piano", "folk", "deep house", "ballad",
        "new age", "easy listening", "trip-hop", "trip hop", "soul", "blues",
        "relaxed", "orchestral", "film", "unplugged", "bossa", "balearic",
    ).joinToString("|") { Regex.escape(it) } + ")\\b"
)

private val INTENSE_GENRE_REGEX = Regex(
    "\\b(" + listOf(
        "drum & bass", "drum and bass", "dnb", "d&b", "dubstep", "techno",
        "trance", "hardcore", "metal", "nu metal", "punk", "hard rock",
        "edm", "rave", "electro house", "big beat", "breaks", "bass",
        "grime", "psytrance", "industrial", "hardstyle", "workout",
        "gabber", "acid", "trap", "electro",
    ).joinToString("|") { Regex.escape(it) } + ")\\b"
)

private fun categoryForTrack(track: Track?): String {
    if (track == null) return "normal"
    val genreText = buildList {
        if (track.genre.isNotBlank()) add(track.genre)
        track.genres.filterTo(this) { it.isNotBlank() }
    }.joinToString(" ").lowercase()
    val text = genreText.ifBlank { track.albumName.lowercase() }
    if (text.isBlank()) return "normal"
    return when {
        CHILL_GENRE_REGEX.containsMatchIn(text) -> "chill"
        INTENSE_GENRE_REGEX.containsMatchIn(text) -> "intense"
        else -> "normal"
    }
}

@Composable
fun MilkDropVisualizer(
    playback: PlaybackUiState,
    artworkUrl: String?,
    onTogglePlayPause: () -> Unit,
    onPrevTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var presetName by remember { mutableStateOf("Loading MilkDrop presets…") }
    var presetLocked by remember { mutableStateOf(false) }
    var categoryIndex by remember { mutableIntStateOf(0) }
    var appliedCategory by remember { mutableStateOf<String?>(null) }
    var hudVisible by remember { mutableStateOf(true) }
    val selectedCatId = MILKDROP_CATEGORIES[categoryIndex].first
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var presetFlashVisible by remember { mutableStateOf(false) }
    var visualizerViewRef by remember { mutableStateOf<VisualizerView?>(null) }

    val rootFocusRequester = remember { FocusRequester() }
    val nextPresetFocusRequester = remember { FocusRequester() }

    val bumpHud: () -> Unit = {
        hudVisible = true
        lastInteractionMs = System.currentTimeMillis()
    }

    // Back exits MilkDrop back to normal NowPlayingFullScreen (or hides HUD first? Direct exit feels natural on Fire TV)
    BackHandler { onClose() }

    // Lazily initialize projectM engine once, configure TV-friendly settings, and keep screen awake
    DisposableEffect(Unit) {
        if (VisualizerAudioBridge.isInitialized.compareAndSet(false, true)) {
            runCatching {
                ProjectMCore.init(context.applicationContext)
                ProjectMJNI.setPresetDuration(25)
                ProjectMJNI.setSoftCutDuration(4)
                ProjectMJNI.setAutoChange(true)
                ProjectMJNI.setBlankDetection(true)
                ProjectMJNI.setTransitionMode(ProjectMJNI.TRANSITION_AUTO, true)
                ProjectMJNI.setMusicCategory(categoryForTrack(playback.currentTrack))
            }
        }
        VisualizerAudioBridge.isActive.set(true)

        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        onDispose {
            VisualizerAudioBridge.isActive.set(false)
            visualizerViewRef?.onPause()
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Forward Activity lifecycle pause/resume to GLSurfaceView
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    VisualizerAudioBridge.isActive.set(true)
                    visualizerViewRef?.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    VisualizerAudioBridge.isActive.set(false)
                    visualizerViewRef?.onPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Auto-hide HUD after 6 seconds of inactivity for unobstructed MilkDrop viewing
    LaunchedEffect(hudVisible, lastInteractionMs) {
        if (hudVisible) {
            delay(6_000L)
            if (System.currentTimeMillis() - lastInteractionMs >= 5_900L) {
                hudVisible = false
            }
        }
    }

    // Sync projectM preset category with Auto (Genre) or manual selection
    LaunchedEffect(selectedCatId, playback.currentTrack?.id) {
        val target = if (selectedCatId == "auto") {
            categoryForTrack(playback.currentTrack)
        } else {
            selectedCatId
        }
        val previous = appliedCategory
        runCatching {
            ProjectMJNI.setMusicCategory(target)
            if (previous != null && previous != target && !presetLocked) {
                ProjectMJNI.nextPreset(false)
            }
        }
        appliedCategory = target
    }

    // Keep focus somewhere predictable when HUD toggles
    LaunchedEffect(hudVisible) {
        if (hudVisible) {
            withFrameNanos { }
        }
        runCatching {
            if (hudVisible) nextPresetFocusRequester.requestFocus()
            else rootFocusRequester.requestFocus()
        }
    }

    // Briefly flash preset name when it auto-changes while HUD is hidden
    LaunchedEffect(presetName) {
        if (!hudVisible && presetName.isNotBlank() && !presetName.startsWith("Loading")) {
            presetFlashVisible = true
            delay(3_000L)
            presetFlashVisible = false
        }
    }

    // Poll initial preset name until the background indexer finishes loading
    LaunchedEffect(Unit) {
        while (presetName.startsWith("Loading") || presetName.isBlank()) {
            val current = runCatching { ProjectMJNI.getCurrentPresetName() }.getOrNull().orEmpty()
            if (current.isNotBlank()) {
                presetName = formatPresetName(current)
                break
            }
            delay(500L)
        }
    }

    val renderer = remember {
        VisualizerRenderer(object : VisualizerRenderer.StatsListener {
            override fun onFpsSample(fps: Float) = Unit
            override fun onPresetChanged() {
                val name = runCatching { ProjectMJNI.getCurrentPresetName() }.getOrNull().orEmpty()
                if (name.isNotBlank()) {
                    mainHandler.post { presetName = formatPresetName(name) }
                }
            }
        })
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                    val code = keyEvent.nativeKeyEvent.keyCode
                    when {
                        // Let Back & remote media keys pass through to BackHandler / MainActivity
                        code == KeyEvent.KEYCODE_BACK ||
                            code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                            code == KeyEvent.KEYCODE_MEDIA_NEXT ||
                            code == KeyEvent.KEYCODE_MEDIA_PREVIOUS ||
                            code == KeyEvent.KEYCODE_MEDIA_FAST_FORWARD ||
                            code == KeyEvent.KEYCODE_MEDIA_REWIND -> false

                        // When HUD is hidden, Left/Right quickly skips MilkDrop presets; Center/OK opens HUD
                        !hudVisible && code == KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            runCatching { ProjectMJNI.nextPreset(false) }
                            true
                        }
                        !hudVisible && code == KeyEvent.KEYCODE_DPAD_LEFT -> {
                            runCatching { ProjectMJNI.previousPreset(false) }
                            true
                        }
                        !hudVisible -> {
                            bumpHud()
                            true
                        }
                        else -> {
                            lastInteractionMs = System.currentTimeMillis()
                            false
                        }
                    }
                } else {
                    false
                }
            },
    ) {
        // Fullscreen hardware-scaled projectM / MilkDrop OpenGL ES 3.0 view
        AndroidView(
            factory = { ctx ->
                VisualizerView(ctx).apply {
                    // Render at 1280x720 so Fire TV hardware scaler displays crisp fullscreen at smooth FPS
                    holder.setFixedSize(1280, 720)
                    start(renderer)
                    visualizerViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle preset name toast when auto-advancing while HUD is hidden
        AnimatedVisibility(
            visible = !hudVisible && presetFlashVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(28.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = presetName,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Auto-hiding top + bottom HUD overlay
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top preset banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 36.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val genreLabel = playback.currentTrack?.genre?.trim().orEmpty()
                        val categoryBanner = if (selectedCatId == "auto") {
                            val resolved = (appliedCategory ?: categoryForTrack(playback.currentTrack)).uppercase()
                            if (genreLabel.isNotBlank()) "AUTO ($resolved • ${genreLabel.uppercase()})"
                            else "AUTO ($resolved)"
                        } else {
                            MILKDROP_CATEGORIES[categoryIndex].second.uppercase()
                        }
                        Text(
                            text = "MILKDROP  •  $categoryBanner${if (presetLocked) "  •  LOCKED" else ""}",
                            color = BrandAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.4.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = presetName,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = "Tip: D-pad ◀ / ▶ skips presets when hidden • Back to exit",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                    )
                }

                // Bottom playback + preset controls HUD
                val track = playback.currentTrack
                val progress = if (playback.durationMs > 0) {
                    (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                            )
                        )
                        .padding(horizontal = 36.dp, vertical = 22.dp),
                ) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.25f),
                    )
                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArtworkBox(artworkUrl = artworkUrl, sizeDp = 52)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track?.title ?: "Nothing Playing",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${track?.artistName.orEmpty()} • ${formatDuration(playback.positionMs)} / ${formatDuration(playback.durationMs)}",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Preset controls
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HudChipButton(
                                label = "Prev",
                                icon = Icons.AutoMirrored.Filled.NavigateBefore,
                                onClick = {
                                    bumpHud()
                                    runCatching { ProjectMJNI.previousPreset(false) }
                                },
                            )
                            HudChipButton(
                                label = "Next",
                                icon = Icons.AutoMirrored.Filled.NavigateNext,
                                modifier = Modifier.focusRequester(nextPresetFocusRequester),
                                onClick = {
                                    bumpHud()
                                    runCatching { ProjectMJNI.nextPreset(false) }
                                },
                            )
                            HudChipButton(
                                label = "Random",
                                icon = Icons.Default.Casino,
                                onClick = {
                                    bumpHud()
                                    runCatching { ProjectMJNI.randomPreset(false) }
                                },
                            )
                            HudChipButton(
                                label = if (presetLocked) "Locked" else "Auto",
                                icon = if (presetLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                active = presetLocked,
                                onClick = {
                                    bumpHud()
                                    presetLocked = !presetLocked
                                    runCatching { ProjectMJNI.setAutoChange(!presetLocked) }
                                },
                            )
                            HudChipButton(
                                label = MILKDROP_CATEGORIES[categoryIndex].second,
                                icon = null,
                                onClick = {
                                    bumpHud()
                                    val nextIndex = (categoryIndex + 1) % MILKDROP_CATEGORIES.size
                                    val nextCatId = MILKDROP_CATEGORIES[nextIndex].first
                                    val nextTarget = if (nextCatId == "auto") {
                                        categoryForTrack(playback.currentTrack)
                                    } else {
                                        nextCatId
                                    }
                                    categoryIndex = nextIndex
                                    if (nextTarget == appliedCategory || presetLocked) {
                                        runCatching {
                                            ProjectMJNI.setMusicCategory(nextTarget)
                                            ProjectMJNI.nextPreset(false)
                                        }
                                    }
                                },
                            )

                            Spacer(Modifier.width(8.dp))

                            // Track controls
                            TvIconButton(
                                icon = Icons.Default.SkipPrevious,
                                contentDesc = "Previous Track",
                                sizeDp = 40,
                                onClick = {
                                    bumpHud()
                                    onPrevTrack()
                                },
                            )
                            TvIconButton(
                                icon = if (playback.shouldShowPause) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDesc = if (playback.shouldShowPause) "Pause" else "Play",
                                highlighted = true,
                                sizeDp = 46,
                                onClick = {
                                    bumpHud()
                                    onTogglePlayPause()
                                },
                            )
                            TvIconButton(
                                icon = Icons.Default.SkipNext,
                                contentDesc = "Next Track",
                                sizeDp = 40,
                                onClick = {
                                    bumpHud()
                                    onNextTrack()
                                },
                            )

                            Spacer(Modifier.width(4.dp))

                            TvIconButton(
                                icon = Icons.Default.CloseFullscreen,
                                contentDesc = "Exit Visualizer",
                                sizeDp = 40,
                                onClick = onClose,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudChipButton(
    label: String,
    icon: ImageVector?,
    active: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    focused -> Color.White
                    active -> Color.White.copy(alpha = 0.28f)
                    else -> Color.White.copy(alpha = 0.14f)
                }
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else Color.White.copy(alpha = 0.22f),
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (focused) BgDark else Color.White,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            color = if (focused) BgDark else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

private fun formatPresetName(raw: String): String {
    return raw.substringAfterLast('/').removeSuffix(".milk").trim()
}
