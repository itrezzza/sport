package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.BroadcastSource
import com.example.data.model.MergedBroadcastGame
import com.example.data.network.SportsRepository
import com.example.ui.theme.LiveCrimson
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private data class FeaturedSlideItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val leagueLabel: String = "",
    val isLive: Boolean,
    val imageUrl: String,
    val hostName: String = "",
    val guestName: String = "",
    val hostLogoUrl: String = "",
    val guestLogoUrl: String = "",
    val sources: List<BroadcastSource> = emptyList(),
    val onClick: (() -> Unit)? = null
)

@Composable
fun FeaturedMatchSlider(
    games: List<MergedBroadcastGame>,
    isLoading: Boolean = false,
    onGameClick: (MergedBroadcastGame) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()

    val slides = remember(games) {
        val antenGames = games.filter { it.sources.containsKey(BroadcastSource.ANTEN) }
        val rankedGames = antenGames.sortedByDescending { game ->
            var score = 0
            if (game.posterUrl.isNotBlank()) score += 10
            if (game.isLive) score += 6
            if (!game.isTomorrow) score += 3
            if (game.hostLogoUrl.isNotBlank() || game.guestLogoUrl.isNotBlank()) score += 2
            score
        }
        rankedGames.take(6).map { game ->
            val parts = game.title.split('-', '–', '—')
                .map { it.trim() }
                .filter { it.isNotBlank() }
            val hostName = parts.getOrNull(0).orEmpty()
            val guestName = parts.getOrNull(1).orEmpty()

            val displayClock = SportsRepository.resolveBestDisplayClockTime(game.time)
                .ifBlank { SportsRepository.toPersianDigits(game.time) }
            val slideSubtitle = when {
                game.isTomorrow && displayClock.isNotBlank() -> "فردا · ساعت $displayClock"
                game.isTomorrow -> "پخش فردا"
                displayClock.isNotBlank() -> "ساعت $displayClock"
                else -> "پخش امروز"
            }
            FeaturedSlideItem(
                id = game.key,
                title = game.title,
                subtitle = slideSubtitle,
                leagueLabel = game.leagueTitle,
                isLive = game.isLive,
                imageUrl = game.posterUrl,
                hostName = hostName,
                guestName = guestName,
                hostLogoUrl = game.hostLogoUrl,
                guestLogoUrl = game.guestLogoUrl,
                sources = game.sources.keys.toList(),
                onClick = { onGameClick(game) }
            )
        }
    }

    if (slides.isEmpty()) {
        if (isLoading) {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                PosterShimmerOverlay(modifier = Modifier.fillMaxSize())
            }
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { slides.size })
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()

    LaunchedEffect(slides.size, isDragged) {
        if (slides.size <= 1 || isDragged) return@LaunchedEffect
        while (isActive) {
            delay(4600L)
            if (!pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % slides.size
                pagerState.animateScrollToPage(
                    page = next,
                    animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("todays_poster_pager")
        ) { page ->
            val slide = slides[page]
            val rawOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val absOffset = rawOffset.absoluteValue
            val fraction = 1f - absOffset.coerceIn(0f, 1f)

            FeaturedPosterCard(
                slide = slide,
                rawOffset = rawOffset,
                fraction = fraction,
                onClick = {
                    if (pagerState.currentPage != page) {
                        scope.launch {
                            pagerState.animateScrollToPage(
                                page = page,
                                animationSpec = tween(460, easing = FastOutSlowInEasing)
                            )
                        }
                    } else {
                        slide.onClick?.invoke()
                    }
                }
            )
        }

        if (slides.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(slides.size) { index ->
                    val selected = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (selected) 26.dp else 6.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "posterDotWidth"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                        animationSpec = tween(250),
                        label = "posterDotColor"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(5.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(dotColor)
                            .clickable {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = index,
                                        animationSpec = tween(460, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedPosterCard(
    slide: FeaturedSlideItem,
    rawOffset: Float,
    fraction: Float,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val imageRequest = remember(slide.imageUrl) {
        if (slide.imageUrl.isBlank()) null
        else ImageRequest.Builder(context)
            .data(slide.imageUrl)
            .addHeader("User-Agent", SportsRepository.BROWSER_USER_AGENT)
            .addHeader("Referer", SportsRepository.refererForImageUrl(slide.imageUrl))
            .addHeader("Accept", SportsRepository.IMAGE_ACCEPT_HEADER)
            .crossfade(350)
            .build()
    }

    val livePulsePair = if (slide.isLive) {
        rememberDeferredLivePulseStates(
            label = "sliderLiveBlink_${slide.id}",
            minAlpha = 0.08f,
            blinkDurationMs = 480
        )
    } else null

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .graphicsLayer {
                    val scale = lerp(0.93f, 1f, fraction)
                    scaleX = scale
                    scaleY = scale
                    alpha = lerp(0.74f, 1f, fraction)
                }
                .clip(RoundedCornerShape(24.dp))
                .then(
                    if (livePulsePair != null && fraction > 0.7f) {
                        val blinkState = livePulsePair.first
                        Modifier.drawWithContent {
                            drawContent()
                            val strokePx = 1.6.dp.toPx()
                            val radiusPx = 24.dp.toPx()
                            drawRoundRect(
                                color = LiveCrimson.copy(alpha = 0.30f + 0.70f * blinkState.value),
                                cornerRadius = CornerRadius(radiusPx, radiusPx),
                                style = Stroke(width = strokePx)
                            )
                        }
                    } else Modifier
                )
                .clickable(onClick = onClick)
                .testTag("poster_slide_${slide.id}"),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0E1015),
            shadowElevation = if (fraction > 0.7f) 10.dp else 2.dp
        ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val parallaxModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.09f
                    scaleY = 1.09f
                    translationX = rawOffset.coerceIn(-1f, 1f) * -32f
                }

            var posterLoaded by remember(slide.imageUrl) { mutableStateOf(false) }
            if (!posterLoaded || imageRequest == null) {
                MatchupStudioBackdrop(
                    slide = slide,
                    modifier = parallaxModifier
                )
            }
            if (imageRequest != null) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = slide.title,
                    contentScale = ContentScale.Crop,
                    onSuccess = { posterLoaded = true },
                    onError = { posterLoaded = false },
                    modifier = parallaxModifier
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(106.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color(0xFF07080B).copy(alpha = 0.92f)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (livePulsePair != null) {
                    val blinkState = livePulsePair.first
                    val radarState = livePulsePair.second
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = LiveCrimson,
                        modifier = Modifier.testTag("poster_live_mark_${slide.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Canvas(modifier = Modifier.size(12.dp)) {
                                val coreR = 3.2.dp.toPx()
                                val maxR = size.minDimension / 2f
                                val radarProgress = radarState.value
                                val radarR = coreR + (maxR - coreR) * radarProgress
                                drawCircle(
                                    color = Color.White.copy(alpha = (1f - radarProgress) * 0.75f),
                                    radius = radarR
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = blinkState.value),
                                    radius = coreR
                                )
                            }
                            Text(
                                text = "زنده",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
                if (slide.leagueLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PlPlum.copy(alpha = 0.92f),
                        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = slide.leagueLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = slide.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "ساعت بازی",
                            tint = PlCyanAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = slide.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (slide.isLive) LiveCrimson else PlPlum,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, if (slide.isLive) Color.White.copy(alpha = 0.35f) else PlCyanAccent.copy(alpha = 0.65f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "تماشای پخش زنده",
                            tint = if (slide.isLive) Color.White else PlCyanAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun MatchupStudioBackdrop(
    slide: FeaturedSlideItem,
    modifier: Modifier = Modifier
) {
    val hasTeams = slide.hostLogoUrl.isNotBlank() || slide.guestLogoUrl.isNotBlank() ||
        (slide.hostName.isNotBlank() && slide.guestName.isNotBlank())

    Box(
        modifier = modifier.background(
            Brush.radialGradient(
                colors = listOf(
                    Color(0xFF152230),
                    Color(0xFF101722),
                    Color(0xFF0B0F14)
                )
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val lineColor = Color.White.copy(alpha = 0.06f)
            drawLine(
                color = lineColor,
                start = Offset(size.width * 0.5f, 0f),
                end = Offset(size.width * 0.5f, size.height),
                strokeWidth = 2f
            )
            drawCircle(
                color = lineColor,
                radius = size.minDimension * 0.25f,
                center = Offset(size.width * 0.5f, size.height * 0.44f),
                style = Stroke(width = 2f)
            )
        }

        if (hasTeams) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 34.dp)
                    .padding(bottom = 30.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TeamBadge(
                    logoUrl = slide.hostLogoUrl,
                    teamName = slide.hostName.ifBlank { slide.title },
                    size = 56.dp
                )
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = "VS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF00E676),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
                TeamBadge(
                    logoUrl = slide.guestLogoUrl,
                    teamName = slide.guestName.ifBlank { slide.title },
                    size = 56.dp
                )
            }
        } else {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.08f),
                modifier = Modifier.padding(bottom = 26.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF00E676),
                    modifier = Modifier
                        .padding(14.dp)
                        .size(32.dp)
                )
            }
        }
    }
}

@Composable
private fun PosterShimmerOverlay(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "posterShimmer")
    val progress by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerProgress"
    )
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                start = Offset(progress * 600f - 220f, 0f),
                end = Offset(progress * 600f + 220f, 360f)
            )
        )
    )
}
