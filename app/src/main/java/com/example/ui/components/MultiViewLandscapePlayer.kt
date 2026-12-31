package com.example.ui.components

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import com.example.R
import com.example.data.model.BroadcastMatchTelemetry
import com.example.data.model.MAX_MULTI_VIEW_EXTRA_SLOTS
import com.example.data.model.MULTI_VIEW_PRIMARY_KEY
import com.example.data.model.MergedBroadcastGame
import com.example.data.model.MultiViewLayoutMode
import com.example.data.model.MultiViewSlot
import com.example.data.model.SubscriptionProxyConfig
import com.example.data.network.BroadcastProxyNetwork
import com.example.data.network.SportsRepository
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightBg
import kotlinx.coroutines.delay

@Stable
@OptIn(UnstableApi::class)
private class SecondarySlotPlayerController(
    val exoPlayer: ExoPlayer
) {
    var activeStreamUrl by mutableStateOf<String?>(null)
    var proxyConfig by mutableStateOf(SubscriptionProxyConfig())
    var activeRoutingKey by mutableStateOf("direct")
    var isPlaying by mutableStateOf(false)
    var isBuffering by mutableStateOf(false)
    var playbackError by mutableStateOf<String?>(null)

    fun prepareAndPlay(url: String, isAudioFocused: Boolean) {
        activeStreamUrl = url
        activeRoutingKey = proxyConfig.routingKey
        playbackError = null
        isBuffering = true
        val dataSourceFactory = BroadcastProxyNetwork.createMediaDataSourceFactory(
            config = proxyConfig,
            applyProxy = true
        )

        val isHls = url.contains(".m3u8", ignoreCase = true)
        if (isHls) {
            val mediaItem = MediaItem.Builder()
                .setUri(url)
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .build()
            val hlsSource = HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(mediaItem)
            exoPlayer.setMediaSource(hlsSource)
        } else {
            val progressiveSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(url))
            exoPlayer.setMediaSource(progressiveSource)
        }
        exoPlayer.volume = if (isAudioFocused) 1f else 0f
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            val url = activeStreamUrl
            if (exoPlayer.playbackState == Player.STATE_IDLE && !url.isNullOrBlank()) {
                prepareAndPlay(url, exoPlayer.volume > 0f)
            } else {
                exoPlayer.play()
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun rememberSecondarySlotPlayerController(
    slotKey: String,
    streamUrl: String?,
    isAudioFocused: Boolean,
    totalStreamCount: Int,
    proxyConfig: SubscriptionProxyConfig
): SecondarySlotPlayerController {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val maxHeight = if (totalStreamCount >= 3) 480 else 720
    val maxWidth = if (totalStreamCount >= 3) 854 else 1280

    val controller = remember(context, slotKey) {
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setMaxVideoSize(maxWidth, maxHeight)
                    .build()
            )
        }
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(10_000, 30_000, 1_200, 2_500)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        // Secondary ExoPlayers must NOT request Android audio focus so they never pause primary or sibling streams
        val player = ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttrs, false)
            .build()
            .apply {
                volume = if (isAudioFocused) 1f else 0f
                playWhenReady = true
            }
        SecondarySlotPlayerController(player)
    }

    LaunchedEffect(controller, totalStreamCount) {
        val selector = controller.exoPlayer.trackSelector as? DefaultTrackSelector ?: return@LaunchedEffect
        selector.setParameters(
            selector.buildUponParameters()
                .setMaxVideoSize(maxWidth, maxHeight)
                .build()
        )
    }

    LaunchedEffect(controller, isAudioFocused) {
        controller.exoPlayer.volume = if (isAudioFocused) 1f else 0f
    }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                controller.exoPlayer.playWhenReady = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(controller) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                controller.isPlaying = playing
                if (playing) {
                    controller.playbackError = null
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                controller.isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    controller.playbackError = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                controller.isBuffering = false
                controller.isPlaying = false
                controller.playbackError = error.localizedMessage ?: "خطای پخش شبکه"
            }
        }
        controller.exoPlayer.addListener(listener)
        onDispose {
            controller.exoPlayer.removeListener(listener)
            controller.exoPlayer.release()
        }
    }

    LaunchedEffect(streamUrl, proxyConfig.routingKey) {
        controller.proxyConfig = proxyConfig
        if (!streamUrl.isNullOrBlank() &&
            (controller.activeStreamUrl != streamUrl || controller.activeRoutingKey != proxyConfig.routingKey)
        ) {
            controller.prepareAndPlay(streamUrl, isAudioFocused)
        }
    }

    return controller
}

@OptIn(UnstableApi::class)
@Composable
fun MultiViewBroadcastGrid(
    primaryController: BroadcastPlayerController,
    primaryTitle: String,
    primaryTelemetry: BroadcastMatchTelemetry,
    extraSlots: List<MultiViewSlot>,
    layoutMode: MultiViewLayoutMode,
    audioSlotKey: String,
    onSelectAudioSlot: (String) -> Unit,
    onSwapToPrimary: (String) -> Unit,
    onRemoveSlot: (String) -> Unit,
    onRetrySlot: (String) -> Unit,
    onOpenPicker: () -> Unit,
    onToggleLayout: () -> Unit,
    onClearMultiView: () -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalStreams = 1 + extraSlots.size
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }

    // Synchronize primary player audio with Multi-View audio focus
    LaunchedEffect(audioSlotKey, primaryController.isMuted, primaryController.currentVolume) {
        val primaryHasAudio = audioSlotKey == MULTI_VIEW_PRIMARY_KEY && !primaryController.isMuted
        primaryController.exoPlayer.volume = if (primaryHasAudio) primaryController.currentVolume else 0f
    }

    // Restore primary player volume cleanly when leaving Multi-View back to single player
    DisposableEffect(primaryController) {
        onDispose {
            primaryController.exoPlayer.volume =
                if (primaryController.isMuted) 0f else primaryController.currentVolume
        }
    }

    LaunchedEffect(controlsVisible, interactionTick) {
        if (controlsVisible) {
            delay(4_500L)
            controlsVisible = false
        }
    }

    val activeAudioTitle = remember(audioSlotKey, primaryTitle, extraSlots) {
        when (audioSlotKey) {
            "" -> "همه بی‌صدا"
            MULTI_VIEW_PRIMARY_KEY -> primaryTitle
            else -> extraSlots.firstOrNull { it.slotKey == audioSlotKey }?.title ?: primaryTitle
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(6.dp)
            .testTag("multiview_broadcast_grid")
    ) {
        // Use physical LTR so Primary stays anchored consistently on the left in Focus mode & Top-Left in Grid
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val useFocusLayout = layoutMode == MultiViewLayoutMode.FOCUS && extraSlots.size >= 2

            if (useFocusLayout) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PrimaryMultiViewPane(
                        controller = primaryController,
                        title = primaryTitle,
                        telemetry = primaryTelemetry,
                        isAudioFocused = audioSlotKey == MULTI_VIEW_PRIMARY_KEY,
                        controlsVisible = controlsVisible,
                        onTapPane = {
                            if (audioSlotKey != MULTI_VIEW_PRIMARY_KEY) {
                                onSelectAudioSlot(MULTI_VIEW_PRIMARY_KEY)
                            }
                            controlsVisible = !controlsVisible
                            interactionTick += 1
                        },
                        onToggleAudio = {
                            onSelectAudioSlot(MULTI_VIEW_PRIMARY_KEY)
                            interactionTick += 1
                        },
                        modifier = Modifier
                            .weight(0.63f)
                            .fillMaxHeight()
                    )

                    Column(
                        modifier = Modifier
                            .weight(0.37f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        extraSlots.forEach { slot ->
                            key(slot.slotKey) {
                                ExtraMultiViewPane(
                                    slot = slot,
                                    isAudioFocused = audioSlotKey == slot.slotKey,
                                    totalStreams = totalStreams,
                                    proxyConfig = primaryController.proxyConfig,
                                    controlsVisible = controlsVisible,
                                    onTapPane = {
                                        if (audioSlotKey != slot.slotKey) {
                                            onSelectAudioSlot(slot.slotKey)
                                        }
                                        controlsVisible = !controlsVisible
                                        interactionTick += 1
                                    },
                                    onToggleAudio = {
                                        onSelectAudioSlot(slot.slotKey)
                                        interactionTick += 1
                                    },
                                    onSwapToPrimary = {
                                        onSwapToPrimary(slot.slotKey)
                                        interactionTick += 1
                                    },
                                    onRemove = {
                                        onRemoveSlot(slot.slotKey)
                                        interactionTick += 1
                                    },
                                    onRetry = {
                                        onRetrySlot(slot.slotKey)
                                        interactionTick += 1
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                )
                            }
                        }
                    }
                }
            } else if (extraSlots.size == 1) {
                val secondSlot = extraSlots.first()
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PrimaryMultiViewPane(
                        controller = primaryController,
                        title = primaryTitle,
                        telemetry = primaryTelemetry,
                        isAudioFocused = audioSlotKey == MULTI_VIEW_PRIMARY_KEY,
                        controlsVisible = controlsVisible,
                        onTapPane = {
                            if (audioSlotKey != MULTI_VIEW_PRIMARY_KEY) {
                                onSelectAudioSlot(MULTI_VIEW_PRIMARY_KEY)
                            }
                            controlsVisible = !controlsVisible
                            interactionTick += 1
                        },
                        onToggleAudio = {
                            onSelectAudioSlot(MULTI_VIEW_PRIMARY_KEY)
                            interactionTick += 1
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    key(secondSlot.slotKey) {
                        ExtraMultiViewPane(
                            slot = secondSlot,
                            isAudioFocused = audioSlotKey == secondSlot.slotKey,
                            totalStreams = totalStreams,
                            proxyConfig = primaryController.proxyConfig,
                            controlsVisible = controlsVisible,
                            onTapPane = {
                                if (audioSlotKey != secondSlot.slotKey) {
                                    onSelectAudioSlot(secondSlot.slotKey)
                                }
                                controlsVisible = !controlsVisible
                                interactionTick += 1
                            },
                            onToggleAudio = {
                                onSelectAudioSlot(secondSlot.slotKey)
                                interactionTick += 1
                            },
                            onSwapToPrimary = {
                                onSwapToPrimary(secondSlot.slotKey)
                                interactionTick += 1
                            },
                            onRemove = {
                                onRemoveSlot(secondSlot.slotKey)
                                interactionTick += 1
                            },
                            onRetry = {
                                onRetrySlot(secondSlot.slotKey)
                                interactionTick += 1
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            } else {
                // 3 or 4 streams -> Balanced 2x2 Grid
                val slot1 = extraSlots.getOrNull(0)
                val slot2 = extraSlots.getOrNull(1)
                val slot3 = extraSlots.getOrNull(2)

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PrimaryMultiViewPane(
                            controller = primaryController,
                            title = primaryTitle,
                            telemetry = primaryTelemetry,
                            isAudioFocused = audioSlotKey == MULTI_VIEW_PRIMARY_KEY,
                            controlsVisible = controlsVisible,
                            onTapPane = {
                                if (audioSlotKey != MULTI_VIEW_PRIMARY_KEY) {
                                    onSelectAudioSlot(MULTI_VIEW_PRIMARY_KEY)
                                }
                                controlsVisible = !controlsVisible
                                interactionTick += 1
                            },
                            onToggleAudio = {
                                onSelectAudioSlot(MULTI_VIEW_PRIMARY_KEY)
                                interactionTick += 1
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )

                        if (slot1 != null) {
                            key(slot1.slotKey) {
                                ExtraMultiViewPane(
                                    slot = slot1,
                                    isAudioFocused = audioSlotKey == slot1.slotKey,
                                    totalStreams = totalStreams,
                                    proxyConfig = primaryController.proxyConfig,
                                    controlsVisible = controlsVisible,
                                    onTapPane = {
                                        if (audioSlotKey != slot1.slotKey) {
                                            onSelectAudioSlot(slot1.slotKey)
                                        }
                                        controlsVisible = !controlsVisible
                                        interactionTick += 1
                                    },
                                    onToggleAudio = {
                                        onSelectAudioSlot(slot1.slotKey)
                                        interactionTick += 1
                                    },
                                    onSwapToPrimary = {
                                        onSwapToPrimary(slot1.slotKey)
                                        interactionTick += 1
                                    },
                                    onRemove = {
                                        onRemoveSlot(slot1.slotKey)
                                        interactionTick += 1
                                    },
                                    onRetry = {
                                        onRetrySlot(slot1.slotKey)
                                        interactionTick += 1
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (slot2 != null) {
                            key(slot2.slotKey) {
                                ExtraMultiViewPane(
                                    slot = slot2,
                                    isAudioFocused = audioSlotKey == slot2.slotKey,
                                    totalStreams = totalStreams,
                                    proxyConfig = primaryController.proxyConfig,
                                    controlsVisible = controlsVisible,
                                    onTapPane = {
                                        if (audioSlotKey != slot2.slotKey) {
                                            onSelectAudioSlot(slot2.slotKey)
                                        }
                                        controlsVisible = !controlsVisible
                                        interactionTick += 1
                                    },
                                    onToggleAudio = {
                                        onSelectAudioSlot(slot2.slotKey)
                                        interactionTick += 1
                                    },
                                    onSwapToPrimary = {
                                        onSwapToPrimary(slot2.slotKey)
                                        interactionTick += 1
                                    },
                                    onRemove = {
                                        onRemoveSlot(slot2.slotKey)
                                        interactionTick += 1
                                    },
                                    onRetry = {
                                        onRetrySlot(slot2.slotKey)
                                        interactionTick += 1
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }

                        if (slot3 != null) {
                            key(slot3.slotKey) {
                                ExtraMultiViewPane(
                                    slot = slot3,
                                    isAudioFocused = audioSlotKey == slot3.slotKey,
                                    totalStreams = totalStreams,
                                    proxyConfig = primaryController.proxyConfig,
                                    controlsVisible = controlsVisible,
                                    onTapPane = {
                                        if (audioSlotKey != slot3.slotKey) {
                                            onSelectAudioSlot(slot3.slotKey)
                                        }
                                        controlsVisible = !controlsVisible
                                        interactionTick += 1
                                    },
                                    onToggleAudio = {
                                        onSelectAudioSlot(slot3.slotKey)
                                        interactionTick += 1
                                    },
                                    onSwapToPrimary = {
                                        onSwapToPrimary(slot3.slotKey)
                                        interactionTick += 1
                                    },
                                    onRemove = {
                                        onRemoveSlot(slot3.slotKey)
                                        interactionTick += 1
                                    },
                                    onRetry = {
                                        onRetrySlot(slot3.slotKey)
                                        interactionTick += 1
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        } else {
                            // 4th quadrant Quick-Add card when 3 streams are playing in 2x2 Grid
                            QuickAddFourthSlotTile(
                                onClick = {
                                    interactionTick += 1
                                    onOpenPicker()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }

        // Bottom Floating Multi-View Dock
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = PlBroadcastControlBarBg,
                border = BorderStroke(0.8.dp, PlBroadcastBrightPurple.copy(alpha = 0.55f)),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("multiview_controls_dock")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            interactionTick += 1
                            primaryController.togglePlayPause()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .testTag("player_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (primaryController.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (primaryController.isPlaying) "توقف پخش اصلی" else "ادامه پخش اصلی",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Active Audio Indicator Chip
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (audioSlotKey.isNotEmpty()) {
                            PlBroadcastBrightPurple.copy(alpha = 0.25f)
                        } else {
                            Color.White.copy(alpha = 0.10f)
                        },
                        border = BorderStroke(
                            0.6.dp,
                            if (audioSlotKey.isNotEmpty()) PlBroadcastBrightPurple else Color.White.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .clickable {
                                interactionTick += 1
                                val target = audioSlotKey.ifEmpty { MULTI_VIEW_PRIMARY_KEY }
                                onSelectAudioSlot(target)
                            }
                            .widthIn(max = 170.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (audioSlotKey.isNotEmpty()) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                                contentDescription = "صدای فعال",
                                tint = if (audioSlotKey.isNotEmpty()) PlCyanAccent else Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = activeAudioTitle,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Manage / Add Games button
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = PlBroadcastBrightPurple,
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .clickable {
                                interactionTick += 1
                                onOpenPicker()
                            }
                            .testTag("player_multiview_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = "مدیریت بازی‌های همزمان",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "بازی‌ها (${SportsRepository.toPersianDigits(totalStreams)}/۴)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }

                    // Layout Toggle (Grid vs Focus+Side) when >= 3 streams
                    if (extraSlots.size >= 2) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .clickable {
                                    interactionTick += 1
                                    onToggleLayout()
                                }
                                .testTag("multiview_layout_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ViewQuilt,
                                    contentDescription = "تغییر چیدمان",
                                    tint = PlCyanAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = layoutMode.labelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Return to single stream fullscreen
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color.White.copy(alpha = 0.10f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .clickable {
                                interactionTick += 1
                                onClearMultiView()
                            }
                            .testTag("multiview_exit_single_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = "تک‌تصویر",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "تک‌تصویر",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }

                    IconButton(
                        onClick = onExitFullscreen,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .testTag("exit_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FullscreenExit,
                            contentDescription = stringResource(R.string.cd_exit_fullscreen),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PrimaryMultiViewPane(
    controller: BroadcastPlayerController,
    title: String,
    telemetry: BroadcastMatchTelemetry,
    isAudioFocused: Boolean,
    controlsVisible: Boolean,
    onTapPane: () -> Unit,
    onToggleAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (isAudioFocused) PlBroadcastBrightPurple else Color.White.copy(alpha = 0.18f)
    val borderWidth = if (isAudioFocused) 2.dp else 0.8.dp

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MidnightBg)
            .border(borderWidth, borderColor, RoundedCornerShape(10.dp))
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onTapPane() })
            }
            .testTag("multiview_tile_primary")
    ) {
        ExoPlayerViewBox(
            player = controller.exoPlayer,
            useController = false,
            keepScreenOn = true,
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT,
            modifier = Modifier.fillMaxSize()
        )

        MultiViewTileTopHud(
            title = title,
            telemetry = telemetry,
            isLive = controller.isLiveStream,
            isPrimary = true,
            isAudioFocused = isAudioFocused,
            onToggleAudio = onToggleAudio,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if (controller.isBuffering) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(26.dp),
                color = PlBroadcastBrightPurple,
                strokeWidth = 2.5.dp
            )
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.65f)
            ) {
                Text(
                    text = "پخش اصلی",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.Bold,
                    color = PlCyanAccent,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ExtraMultiViewPane(
    slot: MultiViewSlot,
    isAudioFocused: Boolean,
    totalStreams: Int,
    proxyConfig: SubscriptionProxyConfig,
    controlsVisible: Boolean,
    onTapPane: () -> Unit,
    onToggleAudio: () -> Unit,
    onSwapToPrimary: () -> Unit,
    onRemove: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val slotController = rememberSecondarySlotPlayerController(
        slotKey = slot.slotKey,
        streamUrl = slot.streamUrl,
        isAudioFocused = isAudioFocused,
        totalStreamCount = totalStreams,
        proxyConfig = proxyConfig
    )

    val borderColor = if (isAudioFocused) PlBroadcastBrightPurple else Color.White.copy(alpha = 0.18f)
    val borderWidth = if (isAudioFocused) 2.dp else 0.8.dp
    val effectiveError = slot.errorMessage ?: slotController.playbackError

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MidnightBg)
            .border(borderWidth, borderColor, RoundedCornerShape(10.dp))
            .pointerInput(slot.slotKey) {
                detectTapGestures(onTap = { onTapPane() })
            }
            .testTag("multiview_tile_${slot.slotKey}")
    ) {
        if (!slot.streamUrl.isNullOrBlank() && effectiveError == null) {
            ExoPlayerViewBox(
                player = slotController.exoPlayer,
                useController = false,
                keepScreenOn = true,
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT,
                modifier = Modifier.fillMaxSize()
            )
        }

        MultiViewTileTopHud(
            title = slot.title,
            telemetry = slot.telemetry,
            isLive = true,
            isPrimary = false,
            isAudioFocused = isAudioFocused,
            onToggleAudio = onToggleAudio,
            modifier = Modifier.align(Alignment.TopCenter)
        )

        if ((slot.isLoading || slotController.isBuffering) && effectiveError == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = PlBroadcastBrightPurple,
                    strokeWidth = 2.5.dp
                )
                if (slot.isLoading) {
                    Text(
                        text = slot.statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (effectiveError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = effectiveError,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = onRetry,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PlBroadcastBrightPurple)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "تلاش مجدد",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تلاش مجدد", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        // Bottom quick actions on hover / HUD visible
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))
                )
                .padding(horizontal = 6.dp, vertical = 5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!slot.streamUrl.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSwapToPrimary() }
                            .testTag("multiview_swap_${slot.slotKey}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = "انتقال به پخش اصلی",
                                tint = PlCyanAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "اصلی",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LiveCrimson.copy(alpha = 0.85f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onRemove() }
                        .testTag("multiview_remove_${slot.slotKey}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "حذف از پخش همزمان",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "حذف",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiViewTileTopHud(
    title: String,
    telemetry: BroadcastMatchTelemetry,
    isLive: Boolean,
    isPrimary: Boolean,
    isAudioFocused: Boolean,
    onToggleAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent))
            )
            .padding(horizontal = 7.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Match / Scoreboard compact pill
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.Black.copy(alpha = 0.65f),
            border = BorderStroke(
                0.6.dp,
                if (isPrimary) PlCyanAccent.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.16f)
            ),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isLive) {
                    LivePulseIndicator(color = LiveCrimson, size = 5.dp)
                }
                val match = telemetry.match
                val hostGoals = match?.goals?.host
                val guestGoals = match?.goals?.guest
                val scoreLabel = if (match != null && hostGoals != null && guestGoals != null) {
                    val hostShort = match.host.name.take(8)
                    val guestShort = match.guest.name.take(8)
                    val minute = match.statusTitle.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                    "$hostShort ${SportsRepository.toPersianDigits(hostGoals)}-${SportsRepository.toPersianDigits(guestGoals)} $guestShort$minute"
                } else {
                    title
                }
                Text(
                    text = scoreLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Audio status badge
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = if (isAudioFocused) PlBroadcastBrightPurple else Color.Black.copy(alpha = 0.62f),
            border = BorderStroke(
                0.6.dp,
                if (isAudioFocused) Color.White.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.18f)
            ),
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .clickable { onToggleAudio() }
                .testTag(if (isPrimary) "multiview_audio_primary" else "multiview_audio_tile")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (isAudioFocused) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    contentDescription = if (isAudioFocused) "قطع صدا" else "پخش صدا",
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                if (isAudioFocused) {
                    Text(
                        text = "صدا",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickAddFourthSlotTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MidnightBg.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, PlBroadcastBrightPurple.copy(alpha = 0.45f)),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .testTag("multiview_quick_add_fourth")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = PlBroadcastBrightPurple.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, PlBroadcastBrightPurple),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "افزودن بازی چهارم",
                        tint = PlCyanAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "افزودن بازی چهارم",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = "برای تماشای ۴ بازی همزمان ضربه بزن",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.65f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun MultiViewMatchPickerOverlay(
    visible: Boolean,
    primaryProgramId: String?,
    primaryTitle: String,
    extraSlots: List<MultiViewSlot>,
    mergedGames: List<MergedBroadcastGame>,
    isLoadingPrograms: Boolean,
    onAddOrToggleGame: (MergedBroadcastGame) -> Unit,
    onRefreshPrograms: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.fillMaxSize()
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            val activeCount = 1 + extraSlots.size
            val liveGames = remember(mergedGames) { mergedGames.filter { it.isLive } }
            val otherGames = remember(mergedGames) { mergedGames.filterNot { it.isLive } }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(onClick = onDismiss)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MidnightBg.copy(alpha = 0.97f),
                    border = BorderStroke(1.2.dp, PlBroadcastBrightPurple.copy(alpha = 0.75f)),
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(0.90f)
                        .clickable(enabled = false, onClick = {})
                        .testTag("multiview_picker_dialog")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PlBroadcastBrightPurple.copy(alpha = 0.22f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GridView,
                                        contentDescription = null,
                                        tint = PlCyanAccent,
                                        modifier = Modifier
                                            .padding(7.dp)
                                            .size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "پخش همزمان چند بازی",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${SportsRepository.toPersianDigits(activeCount)} از ۴ بازی انتخاب شده (اصلی: $primaryTitle)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PlCyanAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = onRefreshPrograms,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.cd_refresh),
                                        tint = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                                Button(
                                    onClick = onDismiss,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PlBroadcastBrightPurple,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("multiview_picker_done_button")
                                ) {
                                    Text(
                                        text = if (extraSlots.isNotEmpty()) "مشاهده" else "بستن",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (isLoadingPrograms && mergedGames.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = PlBroadcastBrightPurple)
                            }
                        } else if (mergedGames.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LiveTv,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.5f),
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = "مسابقه‌ای برای پخش همزمان پیدا نشد.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (liveGames.isNotEmpty()) {
                                    item(key = "mv_live_header") {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(vertical = 2.dp)
                                        ) {
                                            LivePulseIndicator(color = LiveCrimson, size = 7.dp)
                                            Text(
                                                text = "در حال پخش زنده",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White
                                            )
                                        }
                                    }
                                    items(liveGames, key = { "mv_live_${it.key}" }) { game ->
                                        MultiViewPickerGameRow(
                                            game = game,
                                            primaryProgramId = primaryProgramId,
                                            extraSlots = extraSlots,
                                            isFull = extraSlots.size >= MAX_MULTI_VIEW_EXTRA_SLOTS,
                                            onClick = { onAddOrToggleGame(game) }
                                        )
                                    }
                                }

                                if (otherGames.isNotEmpty()) {
                                    item(key = "mv_other_header") {
                                        Text(
                                            text = "سایر مسابقات برنامهٔ پخش",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White.copy(alpha = 0.72f),
                                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                        )
                                    }
                                    items(otherGames, key = { "mv_other_${it.key}" }) { game ->
                                        MultiViewPickerGameRow(
                                            game = game,
                                            primaryProgramId = primaryProgramId,
                                            extraSlots = extraSlots,
                                            isFull = extraSlots.size >= MAX_MULTI_VIEW_EXTRA_SLOTS,
                                            onClick = { onAddOrToggleGame(game) }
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
}

@Composable
private fun MultiViewPickerGameRow(
    game: MergedBroadcastGame,
    primaryProgramId: String?,
    extraSlots: List<MultiViewSlot>,
    isFull: Boolean,
    onClick: () -> Unit
) {
    val sourceIds = remember(game) { game.sources.values.map { it.id }.toSet() }
    val isPrimary = primaryProgramId != null && primaryProgramId in sourceIds
    val isAdded = !isPrimary && extraSlots.any { it.slotKey == game.key || it.programId in sourceIds }
    val enabled = !isPrimary && (isAdded || !isFull)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            isPrimary -> PlBroadcastBrightPurple.copy(alpha = 0.22f)
            isAdded -> PlCyanAccent.copy(alpha = 0.14f)
            else -> Color.White.copy(alpha = 0.06f)
        },
        border = BorderStroke(
            0.8.dp,
            when {
                isPrimary -> PlBroadcastBrightPurple
                isAdded -> PlCyanAccent
                else -> Color.White.copy(alpha = 0.14f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("multiview_picker_game_${game.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (game.hostLogoUrl.isNotBlank() || game.guestLogoUrl.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TeamBadge(logoUrl = game.hostLogoUrl, teamName = game.title, size = 24.dp)
                    TeamBadge(logoUrl = game.guestLogoUrl, teamName = game.title, size = 24.dp)
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.LiveTv,
                    contentDescription = null,
                    tint = if (game.isLive) LiveCrimson else PlCyanAccent,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    if (game.leagueTitle.isNotBlank()) append(game.leagueTitle)
                    val timeLabel = SportsRepository.resolveBestDisplayClockTime(game.time)
                        .ifBlank { SportsRepository.toPersianDigits(game.time) }
                    if (timeLabel.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(timeLabel)
                    }
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(99.dp),
                color = when {
                    isPrimary -> PlBroadcastBrightPurple
                    isAdded -> LiveCrimson.copy(alpha = 0.88f)
                    enabled -> PlCyanAccent
                    else -> Color.White.copy(alpha = 0.14f)
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isPrimary -> Icons.Rounded.Check
                            isAdded -> Icons.Rounded.Close
                            else -> Icons.Rounded.Add
                        },
                        contentDescription = null,
                        tint = if (enabled && !isAdded && !isPrimary) MidnightBg else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = when {
                            isPrimary -> "پخش اصلی"
                            isAdded -> "حذف"
                            isFull -> "پر است"
                            else -> "افزودن"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (enabled && !isAdded && !isPrimary) MidnightBg else Color.White
                    )
                }
            }
        }
    }
}
