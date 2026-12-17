package com.example.ui.screens.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.SponsorSegment
import com.example.player.PlayerUiState
import com.example.ui.icons.IconsaxBroken
import com.example.util.YtMaxFormatters
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlayerVideoSurface(
    player: Player,
    uiState: PlayerUiState,
    isFullscreen: Boolean,
    pipAllowed: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onMinimize: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onToggleAudioOnly: () -> Unit,
    onSkipSegment: (SponsorSegment) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val initialBrightness = remember {
        activity?.window?.attributes?.screenBrightness ?: -1f
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = initialBrightness
                win.attributes = lp
            }
        }
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var isZoomed by remember { mutableStateOf(false) }
    var surfaceSize by remember { mutableStateOf(IntSize(1, 1)) }
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var hudIndicator by remember { mutableStateOf<Pair<String, Float>?>(null) }
    var isSpeedBoostActive by remember { mutableStateOf(false) }
    var speedBeforeBoost by remember { mutableFloatStateOf(1.0f) }

    LaunchedEffect(controlsVisible, uiState.isPlaying) {
        if (controlsVisible && uiState.isPlaying && !uiState.isInPipMode) {
            delay(3500L)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekFeedbackText) {
        if (seekFeedbackText != null) {
            delay(750L)
            seekFeedbackText = null
        }
    }

    LaunchedEffect(hudIndicator) {
        if (hudIndicator != null) {
            delay(1000L)
            hudIndicator = null
        }
    }

    val containerModifier = if (isFullscreen || uiState.isInPipMode) {
        modifier.fillMaxSize()
    } else {
        modifier.fillMaxWidth().aspectRatio(16f / 9f)
    }

    Box(
        modifier = containerModifier
            .background(Color.Black)
            .onSizeChanged { surfaceSize = it }
            .pointerInput(uiState.playbackSpeed, uiState.isInPipMode) {
                if (uiState.isInPipMode) return@pointerInput
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        if (offset.x < surfaceSize.width / 2f) {
                            onSeekBy(-10_000L)
                            seekFeedbackText = "-10s"
                        } else {
                            onSeekBy(10_000L)
                            seekFeedbackText = "+10s"
                        }
                    },
                    onLongPress = {
                        speedBeforeBoost = uiState.playbackSpeed
                        isSpeedBoostActive = true
                        onSetSpeed(2.0f)
                    },
                    onPress = {
                        tryAwaitRelease()
                        if (isSpeedBoostActive) {
                            isSpeedBoostActive = false
                            onSetSpeed(speedBeforeBoost)
                        }
                    }
                )
            }
            .pointerInput(uiState.isInPipMode) {
                if (uiState.isInPipMode) return@pointerInput
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom > 1.15f) isZoomed = true
                    else if (zoom < 0.9f) isZoomed = false
                }
            }
            .pointerInput(uiState.isInPipMode) {
                if (uiState.isInPipMode) return@pointerInput
                var startX = 0f
                var brightness = activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f
                detectVerticalDragGestures(
                    onDragStart = { pos -> startX = pos.x },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val delta = -dragAmount / surfaceSize.height.coerceAtLeast(1)
                        if (startX < surfaceSize.width / 2f) {
                            // Brightness
                            brightness = (brightness + delta).coerceIn(0.05f, 1.0f)
                            activity?.window?.let { win ->
                                val lp = win.attributes
                                lp.screenBrightness = brightness
                                win.attributes = lp
                            }
                            hudIndicator = "Brightness" to brightness
                        } else {
                            // Volume
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val step = if (delta > 0.04f) 1 else if (delta < -0.04f) -1 else 0
                            if (step != 0) {
                                val next = (curVol + step).coerceIn(0, maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                hudIndicator = "Volume" to (next.toFloat() / maxVol)
                            } else {
                                hudIndicator = "Volume" to (curVol.toFloat() / maxVol)
                            }
                        }
                    }
                )
            }
    ) {
        if (uiState.isAudioOnly) {
            // Audio-only rich artwork mode
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = uiState.streamDetails?.thumbnailUrl,
                    contentDescription = uiState.streamDetails?.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.65f))
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = IconsaxBroken.Headphone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(18.dp).size(36.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.player_audio_only),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                }
            }
        } else {
            val resizeMode = if (isZoomed) {
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            } else {
                AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        this.player = player
                        this.resizeMode = resizeMode
                    }
                },
                update = { view ->
                    if (view.player !== player) view.player = player
                    view.resizeMode = resizeMode
                },
                onRelease = { view ->
                    view.player = null
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Buffering / Loading Spinner
        if (uiState.isLoading || uiState.isBuffering) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 2x Speed Long-Press Indicator
        if (isSpeedBoostActive) {
            Surface(
                color = Color.Black.copy(alpha = 0.75f),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp)
            ) {
                Text(
                    text = "${stringResource(R.string.player_speed_2x_hint)} >>",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Double-tap seek feedback
        seekFeedbackText?.let { fb ->
            Surface(
                color = Color.Black.copy(alpha = 0.7f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = fb,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }

        // Volume / Brightness HUD
        hudIndicator?.let { (label, frac) ->
            Surface(
                color = Color.Black.copy(alpha = 0.75f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (label == "Volume") IconsaxBroken.VolumeHigh else IconsaxBroken.Brightness,
                        contentDescription = label,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "$label ${(frac * 100).toInt()}%",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // SponsorBlock Manual Skip Pill
        uiState.activeSkipPromptSegment?.let { seg ->
            if (!uiState.isInPipMode) {
                Button(
                    onClick = { onSkipSegment(seg) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = seg.category.color,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = if (controlsVisible) 60.dp else 16.dp)
                        .testTag("sponsor_skip_button")
                ) {
                    Icon(IconsaxBroken.Next, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.sb_skip_button, seg.category.label))
                }
            }
        }

        // Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible && !uiState.isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.6f),
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.78f)
                            )
                        )
                    )
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onMinimize, modifier = Modifier.testTag("player_minimize_btn")) {
                        Icon(IconsaxBroken.ArrowDown, stringResource(R.string.action_back), tint = Color.White)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onToggleAudioOnly, modifier = Modifier.testTag("player_audio_only_btn")) {
                            Icon(
                                imageVector = IconsaxBroken.Headphone,
                                contentDescription = stringResource(R.string.player_audio_only),
                                tint = if (uiState.isAudioOnly) MaterialTheme.colorScheme.primary else Color.White
                            )
                        }
                        if (pipAllowed) {
                            IconButton(onClick = onEnterPip, modifier = Modifier.testTag("player_pip_btn")) {
                                Icon(IconsaxBroken.Pip, stringResource(R.string.player_pip), tint = Color.White)
                            }
                        }
                        IconButton(onClick = onOpenSubtitles, modifier = Modifier.testTag("player_subtitles_btn")) {
                            Icon(
                                imageVector = IconsaxBroken.Subtitle,
                                contentDescription = stringResource(R.string.player_subtitles),
                                tint = if (uiState.selectedSubtitle != null) MaterialTheme.colorScheme.primary else Color.White
                            )
                        }
                        IconButton(onClick = onOpenSpeed, modifier = Modifier.testTag("player_speed_btn")) {
                            Icon(IconsaxBroken.Speedometer, stringResource(R.string.player_speed), tint = Color.White)
                        }
                        IconButton(onClick = onOpenQuality, modifier = Modifier.testTag("player_quality_btn")) {
                            Icon(IconsaxBroken.Layer, stringResource(R.string.player_quality), tint = Color.White)
                        }
                    }
                }

                // Center Play/Pause + Rewind/Forward
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onSeekBy(-10_000L) }) {
                        Icon(
                            imageVector = IconsaxBroken.Backward10,
                            contentDescription = "-10s",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("player_play_pause_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (uiState.isPlaying) IconsaxBroken.Pause else IconsaxBroken.Play,
                                contentDescription = stringResource(if (uiState.isPlaying) R.string.action_pause else R.string.action_play),
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    IconButton(onClick = { onSeekBy(10_000L) }) {
                        Icon(
                            imageVector = IconsaxBroken.Forward10,
                            contentDescription = "+10s",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Bottom Bar: Timestamps + SponsorBlockSeekBar + Fullscreen
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${YtMaxFormatters.formatMillis(uiState.currentPositionMs)} / ${YtMaxFormatters.formatMillis(uiState.durationMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            uiState.selectedVideoStream?.let { q ->
                                Text(
                                    text = q.resolution,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                            }
                            IconButton(onClick = onToggleFullscreen, modifier = Modifier.testTag("player_fullscreen_btn")) {
                                Icon(
                                    imageVector = if (isFullscreen) IconsaxBroken.Minimize else IconsaxBroken.Maximize,
                                    contentDescription = "Fullscreen",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    SponsorBlockSeekBar(
                        positionMs = uiState.currentPositionMs,
                        durationMs = uiState.durationMs,
                        bufferedMs = uiState.bufferedPositionMs,
                        segments = uiState.sponsorSegments,
                        onSeekTo = onSeekTo
                    )
                }
            }
        }
    }
}
