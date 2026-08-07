@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.velocity.ui.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.consume
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.velocity.core.domain.model.MediaResolution
import com.velocity.core.domain.model.MediaSource
import com.velocity.core.domain.model.Subtitle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs

@Composable
fun PlayerRoute(
    onBack: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PlayerScreen(state, onBack, viewModel::resolve, viewModel::saveProgress)
}

@Composable
private fun PlayerScreen(
    state: PlayerUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSaveProgress: (Long, Long) -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val player = remember { ExoPlayer.Builder(context).build() }
    var controlsVisible by remember { mutableStateOf(true) }
    var currentPosition by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var selectedQuality by remember { mutableStateOf<Int?>(null) }
    var selectedSubtitle by remember { mutableStateOf<String?>(null) }
    var scrubDelta by remember { mutableFloatStateOf(0f) }
    var dragStartX by remember { mutableFloatStateOf(0f) }
    var dragHorizontal by remember { mutableStateOf<Boolean?>(null) }

    BackHandler(onBack = onBack)

    DisposableEffect(activity) {
        val previousOrientation = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        activity?.window?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowInsetsControllerCompat(window, window.decorView).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
        onDispose {
            onSaveProgress(player.currentPosition, player.duration.coerceAtLeast(0L))
            player.release()
            activity?.requestedOrientation = previousOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { window ->
                WindowInsetsControllerCompat(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> player.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.resolution) {
        state.resolution?.let { resolution ->
            selectedQuality = resolution.selectedSource.resolutionHeight
            selectedSubtitle = null
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            player.setMediaItem(resolution.toMediaItem(resolution.selectedSource))
            player.prepare()
            if (state.resumePositionMilliseconds > 0L) {
                player.seekTo(state.resumePositionMilliseconds)
            }
            player.playWhenReady = true
        }
    }

    LaunchedEffect(player) {
        while (isActive) {
            currentPosition = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.coerceAtLeast(0L)
            delay(500)
        }
    }

    LaunchedEffect(player, state.movie?.subjectId) {
        while (isActive) {
            delay(5_000)
            if (player.duration > 0L) {
                onSaveProgress(player.currentPosition, player.duration)
            }
        }
    }

    LaunchedEffect(controlsVisible) {
        if (controlsVisible && player.isPlaying) {
            delay(3_500)
            controlsVisible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(player) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        val delta = if (offset.x < size.width / 2f) -10_000L else 10_000L
                        player.seekTo((player.currentPosition + delta).coerceIn(0L, player.duration.coerceAtLeast(0L)))
                    },
                )
            }
            .pointerInput(player) {
                detectDragGestures(
                    onDragStart = { offset ->
                        dragStartX = offset.x
                        scrubDelta = 0f
                        dragHorizontal = null
                    },
                    onDragEnd = {
                        if (dragHorizontal == true && player.duration > 0L) {
                            val seekDelta = (scrubDelta / size.width) * player.duration
                            player.seekTo(
                                (player.currentPosition + seekDelta.toLong())
                                    .coerceIn(0L, player.duration),
                            )
                        }
                        dragHorizontal = null
                        scrubDelta = 0f
                    },
                ) { change, amount ->
                    change.consume()
                    if (dragHorizontal == null && (abs(amount.x) + abs(amount.y)) > 3f) {
                        dragHorizontal = abs(amount.x) > abs(amount.y)
                    }
                    if (dragHorizontal == true) {
                        scrubDelta += amount.x
                    } else if (dragHorizontal == false) {
                        val normalized = -amount.y / size.height
                        if (dragStartX < size.width / 2f) {
                            activity?.adjustBrightness(normalized)
                        } else {
                            context.adjustVolume(normalized)
                        }
                    }
                }
            },
    ) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { it.player = player },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(scaleX = zoom, scaleY = zoom)
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, gestureZoom, _ ->
                        zoom = (zoom * gestureZoom).coerceIn(1f, 1.3f)
                    }
                },
        )

        if (state.loading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
        state.errorMessage?.let { message ->
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(message, color = Color.White)
                androidx.compose.material3.TextButton(onClick = onRetry) { Text("Retry") }
            }
        }
        val availableResolution = state.resolution
        if (controlsVisible && availableResolution != null) {
            PlayerControls(
                title = state.movie?.title.orEmpty(),
                playing = player.isPlaying,
                currentPosition = currentPosition,
                duration = duration,
                sources = availableResolution.sources
                    .filter { it.format == com.velocity.core.domain.model.MediaFormat.MP4 }
                    .distinctBy { it.resolutionHeight },
                subtitles = availableResolution.subtitles,
                selectedQuality = selectedQuality,
                selectedSubtitle = selectedSubtitle,
                onBack = onBack,
                onTogglePlay = { if (player.isPlaying) player.pause() else player.play() },
                onSeek = player::seekTo,
                onQualitySelected = { source ->
                    val position = player.currentPosition
                    val playWhenReady = player.playWhenReady
                    selectedQuality = source.resolutionHeight
                    player.setMediaItem(availableResolution.toMediaItem(source))
                    player.prepare()
                    player.seekTo(position)
                    player.playWhenReady = playWhenReady
                },
                onSubtitleSelected = { subtitle ->
                    selectedSubtitle = subtitle?.languageCode
                    player.trackSelectionParameters = player.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitle == null)
                        .setPreferredTextLanguage(subtitle?.languageCode)
                        .build()
                },
                onSkip = { delta ->
                    player.seekTo(
                        (player.currentPosition + delta).coerceIn(0L, player.duration.coerceAtLeast(0L)),
                    )
                },
            )
        }
    }
}

@Composable
private fun PlayerControls(
    title: String,
    playing: Boolean,
    currentPosition: Long,
    duration: Long,
    sources: List<MediaSource>,
    subtitles: List<Subtitle>,
    selectedQuality: Int?,
    selectedSubtitle: String?,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onQualitySelected: (MediaSource) -> Unit,
    onSubtitleSelected: (Subtitle?) -> Unit,
    onSkip: (Long) -> Unit,
) {
    var qualityMenuExpanded by remember { mutableStateOf(false) }
    var subtitleMenuExpanded by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x66000000)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(title, color = Color.White, fontWeight = FontWeight.Bold)
        }
        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onSkip(-10_000L) }) {
                Icon(Icons.Default.Replay10, contentDescription = "Back 10 seconds", tint = Color.White)
            }
            IconButton(onClick = onTogglePlay) {
                Icon(
                    if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playing) "Pause" else "Play",
                    tint = Color.White,
                )
            }
            IconButton(onClick = { onSkip(10_000L) }) {
                Icon(Icons.Default.Forward10, contentDescription = "Forward 10 seconds", tint = Color.White)
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Slider(
                value = currentPosition.coerceAtMost(duration).toFloat(),
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
            )
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(formatTime(currentPosition), color = Color.White)
                Box {
                    IconButton(onClick = { qualityMenuExpanded = true }) {
                        Icon(
                            Icons.Default.HighQuality,
                            contentDescription = "Quality",
                            tint = Color.White,
                        )
                    }
                    DropdownMenu(
                        expanded = qualityMenuExpanded,
                        onDismissRequest = { qualityMenuExpanded = false },
                    ) {
                        sources.sortedByDescending { it.resolutionHeight ?: 0 }.forEach { source ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (source.resolutionHeight == selectedQuality) {
                                            "${source.resolutionHeight ?: 0}p • Selected"
                                        } else {
                                            "${source.resolutionHeight ?: 0}p"
                                        },
                                    )
                                },
                                onClick = {
                                    qualityMenuExpanded = false
                                    onQualitySelected(source)
                                },
                            )
                        }
                    }
                }
                Box {
                    IconButton(onClick = { subtitleMenuExpanded = true }) {
                        Icon(
                            Icons.Default.ClosedCaption,
                            contentDescription = "Subtitles",
                            tint = Color.White,
                        )
                    }
                    DropdownMenu(
                        expanded = subtitleMenuExpanded,
                        onDismissRequest = { subtitleMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (selectedSubtitle == null) "Off • Selected" else "Off") },
                            onClick = {
                                subtitleMenuExpanded = false
                                onSubtitleSelected(null)
                            },
                        )
                        subtitles.forEach { subtitle ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (subtitle.languageCode == selectedSubtitle) {
                                            "${subtitle.displayName} • Selected"
                                        } else {
                                            subtitle.displayName
                                        },
                                    )
                                },
                                onClick = {
                                    subtitleMenuExpanded = false
                                    onSubtitleSelected(subtitle)
                                },
                            )
                        }
                    }
                }
                Text(
                    formatTime(duration),
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                )
            }
        }
    }
}

private fun MediaResolution.toMediaItem(source: MediaSource): MediaItem {
    val subtitleConfigurations = subtitles.map { subtitle ->
        MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitle.url.value))
            .setMimeType(MimeTypes.APPLICATION_SUBRIP)
            .setLanguage(subtitle.languageCode)
            .setLabel(subtitle.displayName)
            .build()
    }
    return MediaItem.Builder()
        .setUri(source.url.value)
        .setSubtitleConfigurations(subtitleConfigurations)
        .build()
}

private fun Activity.adjustBrightness(delta: Float) {
    val attributes = window.attributes
    val current = attributes.screenBrightness.takeIf { it >= 0f } ?: 0.5f
    attributes.screenBrightness = (current + delta).coerceIn(0.02f, 1f)
    window.attributes = attributes
}

private fun Context.adjustVolume(delta: Float) {
    val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    val next = (current + delta * max).toInt().coerceIn(0, max)
    audio.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
}

private fun formatTime(milliseconds: Long): String {
    val totalSeconds = milliseconds.coerceAtLeast(0L) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}
