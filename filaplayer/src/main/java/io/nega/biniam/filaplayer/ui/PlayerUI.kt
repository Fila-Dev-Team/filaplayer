package io.nega.biniam.filaplayer.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import io.nega.biniam.filaplayer.controller.PlayerViewModel
import io.nega.biniam.filaplayer.engine.MPVView
import io.nega.biniam.filaplayer.model.DragAction
import io.nega.biniam.filaplayer.model.LoopMode
import io.nega.biniam.filaplayer.model.VideoAspect
import kotlinx.coroutines.delay
import kotlin.math.abs

@SuppressLint("DefaultLocale")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerUI(
    viewModel: PlayerViewModel,
    mpvView: MPVView,
    isPipMode: Boolean,
    onEnterPip: () -> Unit,
    onBack: () -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val context = LocalContext.current
    val activity = context as Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume =
        remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat() }

    val enableGlass by viewModel.preferences.enableGlassPlayerControls.collectAsState()
    val volGesture by viewModel.preferences.volumeGesture.collectAsState()
    val brightGesture by viewModel.preferences.brightnessGesture.collectAsState()
    val showDoubleTapPrefs by viewModel.preferences.showDoubleTapOvals.collectAsState()

    val isPlaying by viewModel.isPlaying.collectAsState()
    val position by viewModel.position.collectAsState()
    val duration by viewModel.duration.collectAsState()
    val title by viewModel.title.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()

    val playlist by viewModel.playlist.collectAsState()
    val currentIndex by viewModel.currentIndex.collectAsState()
    val loopMode by viewModel.loopMode.collectAsState()

    val hasNext =
        playlist.isNotEmpty() && (loopMode == LoopMode.SHUFFLE || currentIndex < playlist.size - 1)
    val hasPrev = playlist.isNotEmpty() && (loopMode == LoopMode.SHUFFLE || currentIndex > 0)

    val videoAspect by viewModel.videoAspect.collectAsState()
    val playbackSpeed by viewModel.playbackSpeed.collectAsState()
    val abLoopA by viewModel.abLoopA.collectAsState()
    val abLoopB by viewModel.abLoopB.collectAsState()
    val backgroundPlayEnabled by viewModel.backgroundPlayEnabled.collectAsState()

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockButton by remember { mutableStateOf(false) }

    var dragAction by remember { mutableStateOf(DragAction.NONE) }
    var dragPosition by remember { mutableDoubleStateOf(0.0) }

    var currentVolume by remember {
        mutableFloatStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
        )
    }
    var currentBrightness by remember {
        mutableFloatStateOf(activity.window.attributes.screenBrightness.takeIf { it >= 0 } ?: 0.5f)
    }

    var showDoubleTap by remember { mutableStateOf(false) }
    var doubleTapForward by remember { mutableStateOf(true) }
    var doubleTapSeekAmount by remember { mutableIntStateOf(0) }

    val sliderInteractionSource = remember { MutableInteractionSource() }
    val isSliderDragged by sliderInteractionSource.collectIsDraggedAsState()
    val isSliderPressed by sliderInteractionSource.collectIsPressedAsState()
    val isSliderInteracting = isSliderDragged || isSliderPressed
    var localScrubFraction by remember { mutableFloatStateOf(0f) }

    val animatedTrackHeight by animateDpAsState(
        targetValue = if (isSliderInteracting) 6.dp else 3.dp,
        animationSpec = tween(120),
        label = "trackHeight"
    )
    val animatedThumbSize by animateDpAsState(
        targetValue = if (isSliderInteracting) 14.dp else 8.dp,
        animationSpec = tween(120),
        label = "thumbSize"
    )
    val thumbHaloAlpha by animateFloatAsState(
        targetValue = if (isSliderInteracting) 0.35f else 0f,
        animationSpec = tween(120),
        label = "thumbHaloAlpha"
    )

    val glassCircleModifier =
        if (enableGlass) Modifier.glassSurface(shape = CircleShape) else Modifier.background(
            Color.DarkGray.copy(alpha = 0.8f), CircleShape
        )
    val glassPillModifier =
        if (enableGlass) Modifier.glassSurface(shape = RoundedCornerShape(24.dp)) else Modifier.background(
            Color.DarkGray.copy(alpha = 0.8f),
            RoundedCornerShape(24.dp)
        )

    val loopIcon = when (loopMode) {
        LoopMode.NORMAL -> Icons.Default.Repeat
        LoopMode.REPEAT_ONE -> Icons.Default.RepeatOne
        LoopMode.SHUFFLE -> Icons.Default.Shuffle
    }

    val aspectIcon = when (videoAspect) {
        VideoAspect.Fit -> Icons.Default.FitScreen
        VideoAspect.Crop -> Icons.Default.Crop
        VideoAspect.Stretch -> Icons.Default.AspectRatio
    }

    LaunchedEffect(
        controlsVisible,
        isPlaying,
        dragAction,
        isLoading,
        isPipMode,
        isSliderInteracting
    ) {
        if (controlsVisible && isPlaying && dragAction == DragAction.NONE && !isLoading && !isPipMode && !isSliderInteracting) {
            delay(3500)
            controlsVisible = false
        }
    }

    LaunchedEffect(isLocked, showUnlockButton) {
        if (isLocked && showUnlockButton) {
            delay(3500)
            showUnlockButton = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isLocked, isLoading, isPipMode) {
                if (isLoading || isPipMode) return@pointerInput
                detectTapGestures(
                    onTap = {
                        if (isLocked) {
                            showUnlockButton = !showUnlockButton
                        } else {
                            controlsVisible = !controlsVisible
                        }
                    },
                    onDoubleTap = { offset ->
                        if (isLocked) {
                            showUnlockButton = true
                            return@detectTapGestures
                        }
                        val screenWidth = size.width
                        if (offset.x < screenWidth * 0.35f) {
                            viewModel.seekBy(-10.0)
                            if (showDoubleTapPrefs) {
                                doubleTapForward = false
                                doubleTapSeekAmount -= 10
                                showDoubleTap = true
                            }
                        } else if (offset.x > screenWidth * 0.65f) {
                            viewModel.seekBy(10.0)
                            if (showDoubleTapPrefs) {
                                doubleTapForward = true
                                doubleTapSeekAmount += 10
                                showDoubleTap = true
                            }
                        } else {
                            viewModel.togglePlayPause()
                            controlsVisible = true
                        }
                    }
                )
            }
            .pointerInput(isLocked, isLoading, isPipMode) {
                if (isLocked || isLoading || isPipMode) return@pointerInput

                detectDragGestures(
                    onDragStart = {
                        dragPosition = position
                        dragAction = DragAction.NONE
                    },
                    onDragEnd = {
                        dragAction = DragAction.NONE
                        if (!isPlaying) controlsVisible = true
                    },
                    onDragCancel = { dragAction = DragAction.NONE }
                ) { change, dragAmount ->
                    change.consume()
                    if (dragAction == DragAction.NONE) {
                        dragAction = if (abs(dragAmount.x) > abs(dragAmount.y)) {
                            DragAction.SEEK
                        } else {
                            if (change.position.x > size.width / 2) {
                                if (volGesture) DragAction.VOLUME else DragAction.NONE
                            } else {
                                if (brightGesture) DragAction.BRIGHTNESS else DragAction.NONE
                            }
                        }
                    }

                    when (dragAction) {
                        DragAction.VOLUME -> {
                            val delta = -(dragAmount.y / size.height) * maxVolume * 1.5f
                            currentVolume = (currentVolume + delta).coerceIn(0f, maxVolume)
                            audioManager.setStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                currentVolume.toInt(),
                                0
                            )
                        }

                        DragAction.BRIGHTNESS -> {
                            val delta = -(dragAmount.y / size.height) * 1.5f
                            currentBrightness = (currentBrightness + delta).coerceIn(0.01f, 1f)
                            val lp = activity.window.attributes
                            lp.screenBrightness = currentBrightness
                            activity.window.attributes = lp
                        }

                        DragAction.SEEK -> {
                            val deltaSec = (dragAmount.x / size.width) * duration * 0.2f
                            dragPosition = (dragPosition + deltaSec).coerceIn(0.0, duration)
                            viewModel.seekTo(dragPosition)
                        }

                        else -> {}
                    }
                }
            }
    ) {
        AndroidView(factory = { mpvView }, modifier = Modifier.fillMaxSize())

        if (!isPipMode) {
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Loading...",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            if (showDoubleTap && showDoubleTapPrefs) {
                LaunchedEffect(doubleTapSeekAmount) {
                    delay(800)
                    showDoubleTap = false
                    doubleTapSeekAmount = 0
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    contentAlignment = if (doubleTapForward) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Column(
                        modifier = Modifier
                            .then(glassCircleModifier)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DoubleTapSeekTriangles(isForward = doubleTapForward)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${if (doubleTapForward) "+" else ""}$doubleTapSeekAmount s",
                            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = dragAction == DragAction.VOLUME,
                enter = scaleIn(tween(140)) + fadeIn(tween(140)),
                exit = scaleOut(tween(200)) + fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(end = 36.dp)
            ) {
                val volumeFraction =
                    if (maxVolume > 0f) (currentVolume / maxVolume).coerceIn(0f, 1f) else 0f
                val volumeIcon = when {
                    currentVolume <= 0f -> Icons.Default.VolumeOff
                    volumeFraction < 0.5f -> Icons.Default.VolumeDown
                    else -> Icons.Default.VolumeUp
                }
                val volumeBrush = Brush.verticalGradient(listOf(Color(0xFF00E5FF), accentColor))

                LiquidPillIndicator(
                    valueFraction = volumeFraction,
                    icon = volumeIcon,
                    percentageText = "${(volumeFraction * 100).toInt()}%",
                    fillBrush = volumeBrush
                )
            }

            AnimatedVisibility(
                visible = dragAction == DragAction.BRIGHTNESS,
                enter = scaleIn(tween(140)) + fadeIn(tween(140)),
                exit = scaleOut(tween(200)) + fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(start = 36.dp)
            ) {
                val brightnessFraction = currentBrightness.coerceIn(0.01f, 1f)
                val brightnessIcon = when {
                    brightnessFraction < 0.35f -> Icons.Default.BrightnessLow
                    brightnessFraction < 0.70f -> Icons.Default.BrightnessMedium
                    else -> Icons.Default.BrightnessHigh
                }
                val brightnessBrush =
                    Brush.verticalGradient(listOf(Color(0xFFFDE68A), Color(0xFFF59E0B)))

                LiquidPillIndicator(
                    valueFraction = brightnessFraction,
                    icon = brightnessIcon,
                    percentageText = "${(brightnessFraction * 100).toInt()}%",
                    fillBrush = brightnessBrush
                )
            }

            AnimatedVisibility(
                visible = dragAction == DragAction.SEEK,
                enter = fadeIn(tween(120)), exit = fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.6f)
                            )
                        )
                    )
                ) {
                    Text(
                        text = "${formatTime(dragPosition)} / ${formatTime(duration)}",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(Color.White.copy(alpha = 0.3f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (duration > 0) (dragPosition / duration).toFloat() else 0f)
                                .fillMaxHeight()
                                .background(accentColor)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !controlsVisible && !isLocked && !isLoading && dragAction == DragAction.NONE,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                val progressFraction =
                    if (duration > 0) (position / duration).toFloat().coerceIn(0f, 1f) else 0f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = 0.8f),
                                        accentColor,
                                        Color(0xFF00E5FF)
                                    )
                                )
                            )
                    )
                }
            }

            AnimatedVisibility(
                visible = controlsVisible && !isLocked && dragAction == DragAction.NONE && !isLoading,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { controlsVisible = false }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.65f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.75f)
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.displayCutout)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .then(glassPillModifier)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    if (dragAmount.y > 10) {
                                        change.consume()
                                        controlsVisible = false
                                    }
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                "Back",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val bgPlayIconTint = if (backgroundPlayEnabled) accentColor else Color.White
                        IconButton(
                            onClick = { viewModel.toggleBackgroundPlay() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Headset,
                                "Background Audio",
                                tint = bgPlayIconTint,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            IconButton(onClick = onEnterPip, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    Icons.Default.PictureInPictureAlt,
                                    "Picture in Picture",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        val aspectActive = videoAspect != VideoAspect.Fit
                        val aspectIconTint = if (aspectActive) accentColor else Color.White
                        IconButton(
                            onClick = { viewModel.toggleVideoAspect() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                aspectIcon,
                                "Aspect Ratio",
                                tint = aspectIconTint,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        val speedActive = playbackSpeed != 1.0f
                        val speedTextTint = if (speedActive) accentColor else Color.White
                        TextButton(
                            onClick = { viewModel.cycleSpeed() },
                            modifier = Modifier.height(36.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp)
                        ) {
                            Text(
                                "${playbackSpeed}x",
                                color = speedTextTint,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }

                        val loopActive = loopMode != LoopMode.NORMAL
                        val loopIconTint = if (loopActive) accentColor else Color.White
                        IconButton(
                            onClick = { viewModel.toggleLoopMode() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                loopIcon,
                                "Loop Mode",
                                tint = loopIconTint,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                isLocked = true
                                controlsVisible = false
                                showUnlockButton = true
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.LockOpen,
                                "Lock Screen",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        IconButton(
                            onClick = { viewModel.prevVideo() },
                            enabled = hasPrev,
                            modifier = Modifier
                                .size(48.dp)
                                .then(if (hasPrev) glassCircleModifier else Modifier)
                        ) {
                            Icon(
                                Icons.Default.SkipPrevious,
                                "Previous",
                                tint = if (hasPrev) Color.White else Color.Gray,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        IconButton(
                            onClick = { viewModel.togglePlayPause() },
                            modifier = Modifier
                                .size(56.dp)
                                .then(glassCircleModifier)
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                "Play/Pause",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        IconButton(
                            onClick = { viewModel.nextVideo() },
                            enabled = hasNext,
                            modifier = Modifier
                                .size(48.dp)
                                .then(if (hasNext) glassCircleModifier else Modifier)
                        ) {
                            Icon(
                                Icons.Default.SkipNext,
                                "Next",
                                tint = if (hasNext) Color.White else Color.Gray,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.displayCutout)
                            .padding(horizontal = 24.dp, vertical = 16.dp)
                            .then(glassPillModifier)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val abText = when {
                            abLoopB != null -> "A-B"
                            abLoopA != null -> "A-?"
                            else -> "A-B"
                        }
                        val abColor = if (abLoopB != null) accentColor else Color.White

                        TextButton(
                            onClick = { viewModel.cycleABLoop() },
                            modifier = Modifier.width(48.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                abText,
                                color = abColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }

                        Text(
                            formatTime(position),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(40.dp)
                        )

                        val currentFraction = if (duration > 0) (position / duration).toFloat()
                            .coerceIn(0f, 1f) else 0f
                        val effectiveFraction =
                            if (isSliderInteracting) localScrubFraction else currentFraction

                        Slider(
                            value = effectiveFraction,
                            onValueChange = { fraction ->
                                localScrubFraction = fraction
                                viewModel.seekTo((fraction * duration).toDouble())
                            },
                            interactionSource = sliderInteractionSource,
                            thumb = {
                                Box(
                                    modifier = Modifier.size(28.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (thumbHaloAlpha > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .background(
                                                    Color(0xFF00E5FF).copy(alpha = thumbHaloAlpha),
                                                    CircleShape
                                                )
                                        )
                                    }
                                    Box(
                                        modifier = Modifier.size(animatedThumbSize)
                                            .background(Color.White, CircleShape)
                                    )
                                }
                            },
                            track = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(animatedTrackHeight)
                                        .clip(RoundedCornerShape(100))
                                        .background(Color.White.copy(alpha = 0.2f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(effectiveFraction)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(100))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        accentColor,
                                                        Color(0xFF00E5FF)
                                                    )
                                                )
                                            )
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                        )

                        Text(
                            formatTime(duration),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            modifier = Modifier.width(40.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isLocked && showUnlockButton,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Black.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.clickable {
                        isLocked = false
                        showUnlockButton = false
                        controlsVisible = true
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            "Unlock",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Unlock",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("DefaultLocale")
fun formatTime(seconds: Double): String {
    val totalSec = seconds.toLong()
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}