package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.Coil
import coil.compose.AsyncImage
import coil.memory.MemoryCache
import coil.request.ImageRequest
import com.example.data.model.LeagueGroup
import com.example.data.model.MatchSummary
import com.example.data.model.MergedBroadcastGame
import com.example.data.network.SportsRepository
import com.example.ui.theme.BeinViolet
import com.example.ui.theme.BeinVioletBright
import com.example.ui.theme.BeinVioletDeep
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LocalIsDarkTheme
import kotlin.math.absoluteValue
import kotlinx.coroutines.launch

/**
 * Matches a live [MergedBroadcastGame] against currently loaded [LeagueGroup] scores so
 * the live broadcast stage can display real score & live minute telemetry when available.
 */
fun resolveLiveScoreForBroadcastGame(
    game: MergedBroadcastGame,
    leagues: List<LeagueGroup>
): MatchSummary? {
    if (leagues.isEmpty()) return null
    fun norm(value: String): String =
        value.replace('ي', 'ی').replace('ك', 'ک').replace('\u200C', ' ').trim()

    val candidateTitle = if (game.hostName.isNotBlank() && game.guestName.isNotBlank()) {
        "${game.hostName} - ${game.guestName}"
    } else {
        game.title
    }
    val normTitle = norm(candidateTitle)
    val normRawTitle = norm(game.title)

    var fallbackMatch: MatchSummary? = null
    for (league in leagues) {
        for (match in league.matches) {
            val h = norm(match.host.name)
            val g = norm(match.guest.name)
            val isSame = (h.length >= 3 && g.length >= 3 &&
                ((normTitle.contains(h) && normTitle.contains(g)) ||
                    (normRawTitle.contains(h) && normRawTitle.contains(g)))) ||
                SportsRepository.areProgramsSameMatch(candidateTitle, "${match.host.name} - ${match.guest.name}")
            if (isSame) {
                if (match.isLive) return match
                if (fallbackMatch == null && match.goals != null) fallbackMatch = match
            }
        }
    }
    return fallbackMatch
}

/**
 * Broadcast Control-Room ON-AIR Section Header with pulsing studio tally beacon,
 * live match counter, and optional Deck/List layout switcher when 2+ live matches are on air.
 */
@Composable
fun LiveBroadcastStudioHeader(
    liveCount: Int,
    showLayoutToggle: Boolean,
    isDeckMode: Boolean,
    onToggleLayout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val blinkState = rememberDeferredLivePulseStates(
        label = "liveStudioHeaderBlink",
        minAlpha = 0.22f,
        blinkDurationMs = 560
    ).first

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .testTag("live_studio_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Pulsing Studio Tally Beacon
        Canvas(modifier = Modifier.size(16.dp)) {
            val pulse = blinkState.value
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = LiveCrimson.copy(alpha = 0.14f + 0.24f * pulse),
                radius = size.minDimension * 0.48f,
                center = c
            )
            drawCircle(
                color = LiveCrimson,
                radius = size.minDimension * 0.24f,
                center = c
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.35f + 0.55f * pulse),
                radius = size.minDimension * 0.10f,
                center = c
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "در حال پخش زنده",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(LiveCrimson.copy(alpha = if (isDark) 0.22f else 0.13f))
                        .border(
                            0.7.dp,
                            LiveCrimson.copy(alpha = 0.45f),
                            RoundedCornerShape(5.dp)
                        )
                        .padding(horizontal = 6.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = "ON AIR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.5.sp,
                            letterSpacing = 0.8.sp
                        ),
                        fontWeight = FontWeight.Black,
                        color = LiveCrimson,
                        maxLines = 1
                    )
                }
            }
        }

        // Compact Deck / List Switcher when multiple live matches are available
        if (showLayoutToggle) {
            val toggleShape = RoundedCornerShape(10.dp)
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(toggleShape)
                    .background(
                        if (isDark) Color(0xFF191628)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                    )
                    .border(
                        0.8.dp,
                        if (isDark) Color.White.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        toggleShape
                    )
                    .clickable(onClick = onToggleLayout)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("live_studio_layout_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isDeckMode) Icons.Rounded.ViewAgenda else Icons.Rounded.ViewCarousel,
                    contentDescription = if (isDeckMode) "نمایش فهرست کامل" else "نمایش استودیویی",
                    tint = if (isDark) BroadcastCyan else PlPlum,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (isDeckMode) "فهرست" else "استودیو",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/**
 * Interactive Horizontal Broadcast Control-Room Deck for 2+ currently airing live matches:
 * - Peeking HorizontalPager with zero-recomposition graphicsLayer depth parallax
 * - Quick-Jump Live Channel Switcher Strip beneath the deck showing every live channel at a glance
 */
@Composable
fun LiveBroadcastStudioDeck(
    liveGames: List<MergedBroadcastGame>,
    liveScoresByKey: Map<String, MatchSummary>,
    activeProgramId: String?,
    onGameClick: (MergedBroadcastGame) -> Unit,
    modifier: Modifier = Modifier
) {
    if (liveGames.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { liveGames.size })
    val chipRailState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage, liveGames.size) {
        if (liveGames.size > 1 && pagerState.currentPage in liveGames.indices) {
            chipRailState.animateScrollToItem(
                index = pagerState.currentPage,
                scrollOffset = -40
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_broadcast_studio_deck"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(start = 14.dp, end = 40.dp),
            pageSpacing = 12.dp,
            beyondViewportPageCount = 1,
            key = { index -> "live_deck_${liveGames[index].key}" },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("live_broadcast_pager")
        ) { page ->
            val game = liveGames[page]
            val isActive = activeProgramId != null &&
                game.sources.values.any { it.id == activeProgramId }
            val matchedScore = liveScoresByKey[game.key]

            LiveBroadcastMonitorCard(
                game = game,
                matchedScore = matchedScore,
                channelNumber = page + 1,
                isActive = isActive,
                onClick = { onGameClick(game) },
                modifier = Modifier.graphicsLayer {
                    // Read offset strictly inside graphicsLayer so swiping causes zero recompositions
                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                        .absoluteValue
                        .coerceIn(0f, 1f)
                    val scale = 0.945f + (1f - pageOffset) * 0.055f
                    scaleX = scale
                    scaleY = scale
                    alpha = 0.80f + (1f - pageOffset) * 0.20f
                }
            )
        }

        // Studio Channel Switcher Strip — lets viewers jump straight to any live channel
        if (liveGames.size > 1) {
            LazyRow(
                state = chipRailState,
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("live_channel_switcher_rail")
            ) {
                itemsIndexed(
                    items = liveGames,
                    key = { _, game -> "live_ch_chip_${game.key}" },
                    contentType = { _, _ -> "live_channel_chip" }
                ) { index, game ->
                    val isSelected = pagerState.currentPage == index
                    val isPlaying = activeProgramId != null &&
                        game.sources.values.any { it.id == activeProgramId }
                    LiveChannelSwitcherChip(
                        game = game,
                        matchedScore = liveScoresByKey[game.key],
                        channelNumber = index + 1,
                        isSelected = isSelected,
                        isPlaying = isPlaying,
                        onClick = {
                            if (pagerState.currentPage == index) {
                                onGameClick(game)
                            } else {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveChannelSwitcherChip(
    game: MergedBroadcastGame,
    matchedScore: MatchSummary?,
    channelNumber: Int,
    isSelected: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val resolvedTeams = remember(game.title, game.hostName, game.guestName) {
        if (game.hostName.isNotBlank() && game.guestName.isNotBlank()) {
            game.hostName to game.guestName
        } else {
            parseBroadcastMatchTeams(game.title)
        }
    }
    val shortLabel = remember(resolvedTeams, game.title) {
        if (resolvedTeams != null) {
            "${resolvedTeams.first.take(10)} - ${resolvedTeams.second.take(10)}"
        } else {
            game.title.take(18)
        }
    }
    val scoreBadge = remember(matchedScore) {
        val g = matchedScore?.goals
        if (g?.host != null && g.guest != null) {
            "${SportsRepository.toPersianDigits(g.host)}-${SportsRepository.toPersianDigits(g.guest)}"
        } else {
            null
        }
    }
    val chipShape = RoundedCornerShape(12.dp)
    val bgColor = when {
        isPlaying -> Color(0xFF0E2A38)
        isSelected && isDark -> Color(0xFF231842)
        isSelected -> PlPlum
        isDark -> Color(0xFF141222)
        else -> Color(0xFFF3F1FA)
    }
    val borderColor = when {
        isPlaying -> BroadcastCyan.copy(alpha = 0.85f)
        isSelected && isDark -> BeinVioletBright.copy(alpha = 0.85f)
        isSelected -> PlPlum
        isDark -> Color.White.copy(alpha = 0.10f)
        else -> PlPlum.copy(alpha = 0.18f)
    }
    val textColor = when {
        isSelected || isPlaying || isDark -> Color.White
        else -> Color(0xFF1B1430)
    }

    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(chipShape)
            .background(bgColor)
            .border(width = if (isSelected || isPlaying) 1.2.dp else 0.8.dp, color = borderColor, shape = chipShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("live_channel_chip_${game.key}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Channel number tag (CH 1, CH 2...)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(
                    when {
                        isPlaying -> BroadcastCyan
                        isSelected -> LiveCrimson
                        else -> LiveCrimson.copy(alpha = if (isDark) 0.28f else 0.16f)
                    }
                )
                .padding(horizontal = 5.dp, vertical = 1.dp)
        ) {
            Text(
                text = SportsRepository.toPersianDigits(channelNumber),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Black,
                color = if (isPlaying) Color(0xFF07131A)
                else if (isSelected) Color.White
                else LiveCrimson
            )
        }

        if (resolvedTeams != null && (game.hostLogoUrl.isNotBlank() || game.guestLogoUrl.isNotBlank())) {
            TeamLogo(
                logoUrl = game.hostLogoUrl,
                teamName = resolvedTeams.first,
                size = 16.dp,
                highlightBorder = false
            )
        }

        Text(
            text = shortLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (scoreBadge != null) {
            Text(
                text = scoreBadge,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.Black,
                color = if (isSelected || isPlaying || isDark) PlCyanAccent else PlPlum
            )
        }
    }
}

/**
 * Creative "Broadcast Control-Room Arena Monitor" Card for currently live broadcasts:
 * - Upper Cinema Stage with TV camera viewfinder corner ticks, poster or Dual-Club Stadium Floodlights,
 *   Studio ON-AIR Tally capsule (live minute or clock), and centered Apple Liquid Glass Play button.
 * - Grid-breaking Dual-Club Horizon Bridge with overlapping Club Crest Medallions and live score/VS pill.
 * - Lower Smoked Obsidian Studio Dock with bold Persian team names & Apple TV+ Play CTA.
 */
@Composable
fun LiveBroadcastMonitorCard(
    game: MergedBroadcastGame,
    matchedScore: MatchSummary?,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    channelNumber: Int? = null
) {
    val context = LocalContext.current
    val resolvedTeams = remember(game.title, game.hostName, game.guestName) {
        if (game.hostName.isNotBlank() && game.guestName.isNotBlank()) {
            game.hostName to game.guestName
        } else {
            parseBroadcastMatchTeams(game.title)
        }
    }
    val kitPair = remember(resolvedTeams) {
        resolvedTeams?.let { (h, g) -> resolveMatchKitPair(h, g) }
    }
    val displayTime = remember(game.time) {
        SportsRepository.resolveBestDisplayClockTime(game.time)
            .ifBlank { SportsRepository.toPersianDigits(game.time) }
    }
    val liveMinuteText = remember(matchedScore) {
        val raw = matchedScore?.liveTime?.trim().orEmpty()
        when {
            raw.isBlank() -> null
            raw.contains("نیمه") || raw.contains("وقت") || raw.contains("پنالتی") -> raw
            raw.endsWith("'") || raw.endsWith("′") -> SportsRepository.toPersianDigits(raw)
            else -> "${SportsRepository.toPersianDigits(raw)}′"
        }
    }
    val hostGoals = matchedScore?.goals?.host
    val guestGoals = matchedScore?.goals?.guest
    val hasLiveScore = hostGoals != null && guestGoals != null

    val hostColor = kitPair?.first?.primary ?: BeinVioletBright
    val guestColor = kitPair?.second?.primary ?: BroadcastCyan

    val blinkState = rememberDeferredLivePulseStates(
        label = "liveMonitorCardBlink_${game.key}",
        minAlpha = 0.18f,
        blinkDurationMs = 540
    ).first

    val cardShape = RoundedCornerShape(22.dp)
    val cacheKey = "${game.posterUrl}_live_monitor"
    val posterRequest = remember(game.posterUrl) {
        if (game.posterUrl.isBlank()) null
        else ImageRequest.Builder(context)
            .data(game.posterUrl)
            .size(640, 360)
            .allowRgb565(true)
            .addHeader("User-Agent", SportsRepository.BROWSER_USER_AGENT)
            .addHeader("Referer", SportsRepository.refererForImageUrl(game.posterUrl))
            .addHeader("Accept", SportsRepository.IMAGE_ACCEPT_HEADER)
            .crossfade(false)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(game.posterUrl)
            .build()
    }
    var posterLoaded by remember(game.posterUrl) {
        val cached = game.posterUrl.isNotBlank() &&
            Coil.imageLoader(context).memoryCache?.get(MemoryCache.Key(cacheKey)) != null
        mutableStateOf(cached)
    }

    val textShadow = remember {
        Shadow(
            color = Color.Black.copy(alpha = 0.65f),
            offset = Offset(0f, 1.5f),
            blurRadius = 6f
        )
    }
    val horizonBrush = remember(hostColor, guestColor) {
        Brush.horizontalGradient(
            colors = listOf(
                hostColor.copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.50f),
                guestColor.copy(alpha = 0.85f)
            )
        )
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(176.dp)
            .bouncyClickable(pressedScale = 0.985f, onClick = onClick)
            .testTag("merged_game_${game.key}"),
        shape = cardShape,
        color = Color(0xFF0A0A14),
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(cardShape)
                .drawWithContent {
                    drawContent()
                    // Outer live tally / active neon border
                    val radiusPx = 22.dp.toPx()
                    if (isActive) {
                        drawRoundRect(
                            color = BroadcastCyan.copy(alpha = 0.92f),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    } else {
                        drawRoundRect(
                            color = LiveCrimson.copy(alpha = 0.24f + 0.56f * blinkState.value),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }
        ) {
            // 1. UPPER CINEMA STAGE (0..126.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .align(Alignment.TopCenter)
            ) {
                if (!posterLoaded || posterRequest == null) {
                    StadiumFloodlightClashBackdrop(
                        hostColor = hostColor,
                        guestColor = guestColor,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (posterRequest != null) {
                    AsyncImage(
                        model = posterRequest,
                        contentDescription = game.title,
                        contentScale = ContentScale.Crop,
                        onSuccess = { posterLoaded = true },
                        onError = { posterLoaded = false },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Studio cinematic gradient + TV Camera Viewfinder Corner Brackets (cached!)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val scrimBrush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color(0xA6080912),
                                    0.38f to Color(0x2E080912),
                                    0.80f to Color(0xCC0A0A14),
                                    1f to Color(0xFF0A0A14)
                                )
                            )
                            val inset = 9.dp.toPx()
                            val arm = 10.dp.toPx()
                            val strokeW = 1.3.dp.toPx()
                            val bracketColor = if (isActive) {
                                BroadcastCyan.copy(alpha = 0.72f)
                            } else {
                                Color.White.copy(alpha = 0.28f)
                            }
                            onDrawBehind {
                                drawRect(brush = scrimBrush)
                                // Top-Left viewfinder L-bracket
                                drawLine(bracketColor, Offset(inset, inset), Offset(inset + arm, inset), strokeW, StrokeCap.Round)
                                drawLine(bracketColor, Offset(inset, inset), Offset(inset, inset + arm), strokeW, StrokeCap.Round)
                                // Top-Right viewfinder L-bracket
                                val r = size.width - inset
                                drawLine(bracketColor, Offset(r, inset), Offset(r - arm, inset), strokeW, StrokeCap.Round)
                                drawLine(bracketColor, Offset(r, inset), Offset(r, inset + arm), strokeW, StrokeCap.Round)
                            }
                        }
                )

                // Top Studio HUD Row
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 13.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Start: Studio ON-AIR Tally + Live Minute / Kickoff Clock
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xC90B0B14))
                            .border(0.8.dp, LiveCrimson.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .size(6.5.dp)
                                .testTag("game_logo_live_mark_${game.key}")
                        ) {
                            drawCircle(
                                color = LiveCrimson.copy(alpha = 0.30f + 0.70f * blinkState.value),
                                radius = size.minDimension / 2f
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.35f + 0.65f * blinkState.value),
                                radius = size.minDimension * 0.22f
                            )
                        }
                        Text(
                            text = "زنده",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            maxLines = 1
                        )

                        val hudClock = liveMinuteText ?: displayTime.takeIf { it.isNotBlank() }
                        if (hudClock != null) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(10.dp)
                                    .background(Color.White.copy(alpha = 0.25f))
                            )
                            if (liveMinuteText == null) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = "ساعت بازی",
                                    tint = BroadcastCyan,
                                    modifier = Modifier.size(10.5.dp)
                                )
                            }
                            Text(
                                text = hudClock,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.ExtraBold,
                                color = if (liveMinuteText != null) PlCyanAccent else Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                modifier = Modifier.testTag("game_time_${game.key}")
                            )
                        }
                    }

                    // End: Competition Emblem + League Title (only when a real league title exists)
                    if (game.leagueTitle.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0xB80B0C16))
                                .border(0.7.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 8.dp, vertical = 3.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LeagueCompetitionBadge(
                                leagueTitle = game.leagueTitle,
                                leagueLogoUrl = game.leagueLogoUrl,
                                sportId = game.sportId,
                                size = 16.dp,
                                borderWidth = 0.8.dp,
                                modifier = Modifier.testTag("game_logo_container_${game.key}")
                            )
                            Text(
                                text = game.leagueTitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Optical Center Apple Liquid Glass Play Circle floating over the arena artwork
                ApplePlayCircleButton(
                    size = 44.dp,
                    isActive = isActive,
                    style = ApplePlayStyle.FROSTED_DARK,
                    contentDescription = if (isActive) "در حال پخش" else "پخش",
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = (-2).dp)
                )
            }

            // 2. LOWER SMOKED OBSIDIAN STUDIO DOCK (bottom 58.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .align(Alignment.BottomCenter)
                    .drawWithCache {
                        val dockBg = Brush.verticalGradient(
                            colors = listOf(Color(0xFF0E0D1B), Color(0xFF090912))
                        )
                        val leftTint = Brush.radialGradient(
                            colors = listOf(hostColor.copy(alpha = 0.18f), Color.Transparent),
                            center = Offset(size.width * 0.15f, 0f),
                            radius = (size.width * 0.45f).coerceAtLeast(1f)
                        )
                        val rightTint = Brush.radialGradient(
                            colors = listOf(guestColor.copy(alpha = 0.18f), Color.Transparent),
                            center = Offset(size.width * 0.85f, 0f),
                            radius = (size.width * 0.45f).coerceAtLeast(1f)
                        )
                        onDrawBehind {
                            drawRect(brush = dockBg)
                            drawRect(brush = leftTint)
                            drawRect(brush = rightTint)
                        }
                    }
            ) {
                // Luminous Dual-Club Horizon Seam
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(horizonBrush)
                )

                // Compact Dock Content (cleanly aligned under floating crests)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 14.dp,
                            end = 14.dp,
                            top = if (resolvedTeams != null) 21.dp else 10.dp,
                            bottom = 9.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (resolvedTeams != null) {
                        val (hostName, guestName) = resolvedTeams
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = hostName,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.5.sp,
                                    shadow = textShadow
                                ),
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                textAlign = TextAlign.Start,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = guestName,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.5.sp,
                                    shadow = textShadow
                                ),
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Text(
                            text = game.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 13.5.sp,
                                shadow = textShadow
                            ),
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 3. GRID-BREAKING FLOATING CREST MEDALLIONS & SCORE / VS BRIDGE (straddling the horizon seam!)
            if (resolvedTeams != null) {
                val (hostName, guestName) = resolvedTeams
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-39).dp)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Host Floating Club Medallion
                    FloatingClubMedallion(
                        logoUrl = game.hostLogoUrl,
                        teamName = hostName,
                        clubColor = hostColor
                    )

                    // Center Floating Scoreboard Capsule OR VS Emblem
                    if (hasLiveScore) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF191233), Color(0xFF28194D), Color(0xFF191233))
                                    )
                                )
                                .border(1.2.dp, PlCyanAccent.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 13.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = SportsRepository.toPersianDigits(hostGoals ?: 0),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                            Text(
                                text = ":",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                color = PlCyanAccent
                            )
                            Text(
                                text = SportsRepository.toPersianDigits(guestGoals ?: 0),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 15.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xEB151226))
                                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "VS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    letterSpacing = 1.2.sp
                                ),
                                fontWeight = FontWeight.Black,
                                color = Color.White.copy(alpha = 0.90f)
                            )
                        }
                    }

                    // Guest Floating Club Medallion
                    FloatingClubMedallion(
                        logoUrl = game.guestLogoUrl,
                        teamName = guestName,
                        clubColor = guestColor
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingClubMedallion(
    logoUrl: String,
    teamName: String,
    clubColor: Color
) {
    val rimBrush = remember(clubColor) {
        Brush.verticalGradient(
            colors = listOf(
                clubColor.copy(alpha = 0.95f),
                Color.White.copy(alpha = 0.35f)
            )
        )
    }
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color(0xFF121120))
            .border(1.5.dp, rimBrush, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        TeamLogo(
            logoUrl = logoUrl,
            teamName = teamName,
            size = 30.dp,
            highlightBorder = false
        )
    }
}

/**
 * Bespoke Stadium Night Floodlight Clash canvas (`drawWithCache`) used when a live match has no poster URL:
 * renders diagonal club-colored stadium floodlight cones + subtle translucent pitch geometry.
 */
@Composable
private fun StadiumFloodlightClashBackdrop(
    hostColor: Color,
    guestColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val baseBrush = Brush.linearGradient(
                colors = listOf(Color(0xFF0B0A16), Color(0xFF151029), Color(0xFF0A0B14))
            )
            val leftBeamPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.42f, 0f)
                lineTo(w * 0.62f, h)
                lineTo(0f, h)
                close()
            }
            val rightBeamPath = Path().apply {
                moveTo(w * 0.58f, 0f)
                lineTo(w, 0f)
                lineTo(w, h)
                lineTo(w * 0.38f, h)
                close()
            }
            val leftBeamBrush = Brush.linearGradient(
                colors = listOf(hostColor.copy(alpha = 0.52f), Color.Transparent),
                start = Offset(0f, 0f),
                end = Offset(w * 0.55f, h)
            )
            val rightBeamBrush = Brush.linearGradient(
                colors = listOf(guestColor.copy(alpha = 0.52f), Color.Transparent),
                start = Offset(w, 0f),
                end = Offset(w * 0.45f, h)
            )
            val pitchLineColor = Color.White.copy(alpha = 0.09f)
            val pitchStroke = Stroke(width = 1.2.dp.toPx())
            val center = Offset(w * 0.5f, h * 0.54f)
            val circleRadius = (h * 0.38f).coerceAtLeast(1f)

            onDrawBehind {
                drawRect(brush = baseBrush)
                drawPath(path = leftBeamPath, brush = leftBeamBrush)
                drawPath(path = rightBeamPath, brush = rightBeamBrush)
                // Subtle tactical pitch halfway line & center circle
                drawLine(
                    color = pitchLineColor,
                    start = Offset(w * 0.5f, 0f),
                    end = Offset(w * 0.5f, h),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(
                    color = pitchLineColor,
                    radius = circleRadius,
                    center = center,
                    style = pitchStroke
                )
                drawCircle(
                    color = pitchLineColor,
                    radius = 2.5.dp.toPx(),
                    center = center
                )
            }
        }
    )
}
