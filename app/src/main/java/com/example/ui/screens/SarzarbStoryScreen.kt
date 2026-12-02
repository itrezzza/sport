package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.StoryUiState
import com.example.data.network.SportsRepository
import com.example.data.network.StoryRepository
import com.example.ui.components.EmptyCrestLottie
import com.example.ui.components.NewsCoverImage
import com.example.ui.components.PlCyanAccent
import com.example.ui.theme.MidnightBg
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val IMAGE_STORY_DURATION_MS = 6_500L
private const val STORY_PROGRESS_TICK_MS = 33L
private const val MAX_VISIBLE_PROGRESS_SEGMENTS = 10
private val StoryCanvasDark = Color(0xFF09090D)

/**
 * Full-screen self-contained Instagram-style Story Viewer («سرضرب»).
 * Features segmented top progress bars, auto-advance for image & video stories,
 * tap right/left navigation, press-and-hold pause, swipe-down dismiss, inline ExoPlayer
 * with guaranteed resource cleanup on exit, next_page pagination, and zero external redirects.
 */
@OptIn(UnstableApi::class)
@Composable
fun SarzarbStoryScreen(
    storyState: StoryUiState,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onStoryViewed: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 120.dp.toPx() }

    val items = storyState.items
    val initialIndex = remember(storyState.focusedStoryId, items.isEmpty()) {
        val targetId = storyState.focusedStoryId
        if (targetId != null && items.isNotEmpty()) {
            items.indexOfFirst { it.id == targetId }.takeIf { it >= 0 } ?: 0
        } else {
            0
        }
    }

    var currentIndex by remember { mutableIntStateOf(initialIndex) }
    var currentProgress by remember { mutableFloatStateOf(0f) }
    var isHoldingPause by remember { mutableStateOf(false) }
    var isCaptionExpanded by remember { mutableStateOf(false) }
    var isLifecyclePaused by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var isVideoBuffering by remember { mutableStateOf(false) }
    var activeVideoError by remember { mutableStateOf<String?>(null) }
    var activeExoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val safeIndex = if (items.isNotEmpty()) currentIndex.coerceIn(0, items.lastIndex) else 0
    val currentStory = items.getOrNull(safeIndex)
    val isPaused = isHoldingPause || isCaptionExpanded || isLifecyclePaused

    fun releaseStoryPlayer() {
        val player = activeExoPlayer
        activeExoPlayer = null
        isVideoBuffering = false
        activeVideoError = null
        if (player != null) {
            runCatching {
                player.stop()
                player.clearMediaItems()
                player.release()
            }
        }
    }

    fun closeViewer() {
        releaseStoryPlayer()
        onClose()
    }

    fun goToNext() {
        isCaptionExpanded = false
        activeVideoError = null
        if (safeIndex + 1 < items.size) {
            currentIndex = safeIndex + 1
            currentProgress = 0f
        } else if (storyState.nextPageUrl != null && !storyState.isLoadingMore) {
            onLoadMore()
        } else if (!storyState.isLoadingMore) {
            closeViewer()
        }
    }

    fun goToPrevious() {
        isCaptionExpanded = false
        activeVideoError = null
        if (safeIndex > 0) {
            currentIndex = safeIndex - 1
            currentProgress = 0f
        } else {
            currentProgress = 0f
            activeExoPlayer?.seekTo(0L)
        }
    }

    BackHandler { closeViewer() }

    LaunchedEffect(storyState.focusedStoryId, items.size) {
        val targetId = storyState.focusedStoryId
        if (targetId != null && items.isNotEmpty() && currentStory?.id != targetId && currentProgress == 0f) {
            val found = items.indexOfFirst { it.id == targetId }
            if (found >= 0) {
                currentIndex = found
            }
        }
    }

    LaunchedEffect(currentStory?.id, safeIndex, items.size, storyState.nextPageUrl) {
        currentStory?.id?.let(onStoryViewed)
        if (items.isNotEmpty() &&
            safeIndex >= items.size - 2 &&
            storyState.nextPageUrl != null &&
            !storyState.isLoading &&
            !storyState.isRefreshing &&
            !storyState.isLoadingMore &&
            storyState.paginationErrorMessage == null
        ) {
            onLoadMore()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isLifecyclePaused = true
                    activeExoPlayer?.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    isLifecyclePaused = false
                    if (!isHoldingPause && !isCaptionExpanded) {
                        activeExoPlayer?.play()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            releaseStoryPlayer()
        }
    }

    LaunchedEffect(currentStory?.id, currentStory?.playableVideoUrl) {
        currentProgress = 0f
        activeVideoError = null
        val videoUrl = currentStory?.playableVideoUrl
        if (videoUrl == null) {
            releaseStoryPlayer()
            return@LaunchedEffect
        }

        val player = activeExoPlayer ?: ExoPlayer.Builder(context.applicationContext).build().also { created ->
            created.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    isVideoBuffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_ENDED) {
                        goToNext()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    isVideoBuffering = false
                    activeVideoError = "پخش ویدئو ناموفق بود: ${error.errorCodeName}"
                }
            })
            activeExoPlayer = created
        }

        isVideoBuffering = true
        player.volume = if (isMuted) 0f else 1f
        player.stop()
        player.clearMediaItems()
        player.setMediaItem(MediaItem.fromUri(videoUrl))
        player.prepare()
        player.playWhenReady = !isPaused
    }

    LaunchedEffect(isMuted, activeExoPlayer) {
        activeExoPlayer?.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(isPaused, activeExoPlayer) {
        val player = activeExoPlayer ?: return@LaunchedEffect
        if (isPaused) {
            player.pause()
        } else if (activeVideoError == null) {
            player.play()
        }
    }

    LaunchedEffect(currentStory?.id, currentStory?.hasVideo, isPaused, activeVideoError) {
        val story = currentStory ?: return@LaunchedEffect
        if (story.hasVideo && activeVideoError == null) {
            while (true) {
                val player = activeExoPlayer
                if (player != null) {
                    val dur = player.duration
                    if (dur > 0L) {
                        currentProgress = (player.currentPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    }
                }
                delay(STORY_PROGRESS_TICK_MS)
            }
        } else {
            val step = STORY_PROGRESS_TICK_MS.toFloat() / IMAGE_STORY_DURATION_MS.toFloat()
            while (currentProgress < 1f) {
                if (!isPaused) {
                    currentProgress = (currentProgress + step).coerceAtMost(1f)
                }
                delay(STORY_PROGRESS_TICK_MS)
            }
            if (!isPaused) {
                goToNext()
            }
        }
    }

    val chromeAlpha by animateFloatAsState(
        targetValue = if (isHoldingPause) 0.18f else 1f,
        label = "storyChromeAlpha"
    )
    val dragScale = (1f - (dragOffsetY / 1400f)).coerceIn(0.86f, 1f)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(StoryCanvasDark)
                .testTag("sarzarb_story_screen")
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onVerticalDrag = { _, dragAmount ->
                            dragOffsetY = (dragOffsetY + dragAmount).coerceAtLeast(0f)
                        },
                        onDragEnd = {
                            if (dragOffsetY >= dismissThresholdPx) {
                                closeViewer()
                            } else {
                                dragOffsetY = 0f
                            }
                        },
                        onDragCancel = {
                            dragOffsetY = 0f
                        }
                    )
                }
        ) {
            when {
                storyState.isLoading && items.isEmpty() -> {
                    StoryViewerCenterStatus(
                        isLoading = true,
                        isError = false,
                        message = null,
                        onRetry = onRetry,
                        onClose = { closeViewer() }
                    )
                }

                storyState.errorMessage != null && items.isEmpty() -> {
                    StoryViewerCenterStatus(
                        isLoading = false,
                        isError = true,
                        message = storyState.errorMessage,
                        onRetry = onRetry,
                        onClose = { closeViewer() }
                    )
                }

                currentStory == null -> {
                    StoryViewerCenterStatus(
                        isLoading = false,
                        isError = false,
                        message = stringResource(R.string.story_empty_full),
                        onRetry = onRetry,
                        onClose = { closeViewer() }
                    )
                }

                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset { IntOffset(0, dragOffsetY.roundToInt()) }
                            .graphicsLayer {
                                scaleX = dragScale
                                scaleY = dragScale
                            }
                            .clip(RoundedCornerShape(if (dragOffsetY > 4f) 24.dp else 0.dp))
                            .background(StoryCanvasDark)
                            .pointerInput(currentStory.id, safeIndex, items.size) {
                                detectTapGestures(
                                    onPress = {
                                        isHoldingPause = true
                                        tryAwaitRelease()
                                        isHoldingPause = false
                                    },
                                    onTap = { offset ->
                                        if (isCaptionExpanded) {
                                            isCaptionExpanded = false
                                        } else if (offset.x < size.width * 0.32f) {
                                            goToPrevious()
                                        } else {
                                            goToNext()
                                        }
                                    }
                                )
                            }
                    ) {
                        if (currentStory.hasVideo && activeExoPlayer != null && activeVideoError == null) {
                            val player = activeExoPlayer!!
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        useController = false
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        this.player = player
                                    }
                                },
                                update = { view ->
                                    if (view.player !== player) {
                                        view.player = player
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("sarzarb_video_player_${currentStory.id}")
                            )
                        } else if (currentStory.displayImageUrl.isNotBlank()) {
                            val req = remember(currentStory.displayImageUrl) {
                                ImageRequest.Builder(context)
                                    .data(currentStory.displayImageUrl)
                                    .crossfade(200)
                                    .build()
                            }
                            AsyncImage(
                                model = req,
                                contentDescription = currentStory.displayText.ifBlank {
                                    currentStory.video?.title ?: stringResource(R.string.sarzarb_title)
                                },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF1A1035), Color(0xFF0E1428), Color(0xFF0A0A0F))
                                        )
                                    )
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.72f),
                                            Color.Black.copy(alpha = 0.28f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.56f),
                                            Color.Black.copy(alpha = 0.90f)
                                        )
                                    )
                                )
                        )

                        if (isVideoBuffering && currentStory.hasVideo) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(38.dp),
                                color = PlCyanAccent,
                                strokeWidth = 3.dp
                            )
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .alpha(chromeAlpha),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StorySegmentedProgressBar(
                                totalCount = items.size,
                                currentIndex = safeIndex,
                                currentProgress = currentProgress
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, PlCyanAccent, CircleShape)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(MidnightBg)
                                    ) {
                                        NewsCoverImage(
                                            imageUrl = currentStory.displayImageUrl,
                                            contentDescription = "",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = currentStory.category?.takeIf { it.isNotBlank() }
                                                    ?: stringResource(R.string.sarzarb_title),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            AnimatedVisibility(
                                                visible = isPaused && !isCaptionExpanded,
                                                enter = fadeIn(),
                                                exit = fadeOut()
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(99.dp),
                                                    color = Color.White.copy(alpha = 0.20f)
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.story_paused_badge),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        color = Color.White,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }

                                        val subtitleParts = buildList {
                                            currentStory.createdAt?.takeIf { it.isNotBlank() }?.let {
                                                add(SportsRepository.toPersianDigits(it))
                                            }
                                            val dur = StoryRepository.formatDurationPersian(currentStory.video?.durationSeconds)
                                            if (dur.isNotBlank()) add(dur)
                                        }
                                        if (subtitleParts.isNotEmpty()) {
                                            Text(
                                                text = subtitleParts.joinToString(" · "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.78f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    if (currentStory.hasVideo) {
                                        IconButton(
                                            onClick = { isMuted = !isMuted },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("sarzarb_mute_button")
                                        ) {
                                            Icon(
                                                imageVector = if (isMuted) {
                                                    Icons.AutoMirrored.Rounded.VolumeOff
                                                } else {
                                                    Icons.AutoMirrored.Rounded.VolumeUp
                                                },
                                                contentDescription = stringResource(
                                                    if (isMuted) R.string.cd_story_unmute else R.string.cd_story_mute
                                                ),
                                                tint = Color.White
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { closeViewer() },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("sarzarb_close_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_close),
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom Story Caption Overlay (strictly self-contained, zero redirects)
                        val videoTitle = currentStory.video?.title?.trim().orEmpty()
                        val bodyText = currentStory.displayText
                        val hasCaption = videoTitle.isNotBlank() || bodyText.isNotBlank() || !activeVideoError.isNullOrBlank()
                        if (hasCaption) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 18.dp)
                                    .alpha(chromeAlpha)
                                    .then(
                                        if (isCaptionExpanded) {
                                            Modifier
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(Color.Black.copy(alpha = 0.72f))
                                                .padding(14.dp)
                                                .verticalScroll(rememberScrollState())
                                        } else {
                                            Modifier
                                        }
                                    ),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!activeVideoError.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.9f)
                                    ) {
                                        Text(
                                            text = activeVideoError.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }

                                if (videoTitle.isNotBlank() && videoTitle != bodyText) {
                                    Text(
                                        text = videoTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White,
                                        maxLines = if (isCaptionExpanded) Int.MAX_VALUE else 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (bodyText.isNotBlank()) {
                                    val isLongText = bodyText.length > 110
                                    Text(
                                        text = bodyText,
                                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                                        color = Color.White.copy(alpha = 0.94f),
                                        maxLines = if (isCaptionExpanded) Int.MAX_VALUE else 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = if (isLongText) {
                                            Modifier
                                                .fillMaxWidth()
                                                .clickable { isCaptionExpanded = !isCaptionExpanded }
                                        } else {
                                            Modifier.fillMaxWidth()
                                        }
                                    )

                                    if (isLongText) {
                                        Text(
                                            text = stringResource(
                                                if (isCaptionExpanded) R.string.story_read_less else R.string.story_read_more
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PlCyanAccent,
                                            modifier = Modifier
                                                .clickable { isCaptionExpanded = !isCaptionExpanded }
                                                .padding(vertical = 2.dp)
                                        )
                                    }
                                }

                                val commentCount = currentStory.commentCount
                                if (commentCount != null && commentCount > 0) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChatBubbleOutline,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.75f),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${SportsRepository.toPersianDigits(commentCount)} دیدگاه",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f)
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
private fun StorySegmentedProgressBar(
    totalCount: Int,
    currentIndex: Int,
    currentProgress: Float
) {
    if (totalCount <= 0) return
    val windowSize = minOf(totalCount, MAX_VISIBLE_PROGRESS_SEGMENTS)
    val startIndex = (currentIndex - (windowSize / 2)).coerceIn(0, (totalCount - windowSize).coerceAtLeast(0))

    // Instagram progress tracks advance Left-to-Right matching Left=Previous / Right=Next tap zones
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sarzarb_progress_bars"),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (slot in 0 until windowSize) {
                val itemIdx = startIndex + slot
                val fill = when {
                    itemIdx < currentIndex -> 1f
                    itemIdx == currentIndex -> currentProgress.coerceIn(0f, 1f)
                    else -> 0f
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.White.copy(alpha = 0.28f))
                ) {
                    if (fill > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fill)
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color.White)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryViewerCenterStatus(
    isLoading: Boolean,
    isError: Boolean,
    message: String?,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .minimumInteractiveComponentSize()
                .testTag("sarzarb_close_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_close),
                tint = Color.White
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = PlCyanAccent,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(38.dp)
                )
            } else {
                if (isError) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(44.dp)
                    )
                } else {
                    EmptyCrestLottie(size = 64.dp)
                }

                if (!message.isNullOrBlank()) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center
                    )
                }

                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PlCyanAccent,
                        contentColor = MidnightBg
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sarzarb_status_action_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.splash_retry),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
