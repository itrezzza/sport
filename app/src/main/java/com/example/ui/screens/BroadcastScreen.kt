package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.BroadcastFilter
import com.example.data.model.BroadcastSource
import com.example.data.model.MergedBroadcastGame
import com.example.data.network.SportsRepository
import com.example.ui.components.BroadcastPlayerController
import com.example.ui.components.BroadcastPlayerStage
import com.example.ui.components.FeaturedMatchSlider
import com.example.ui.components.LivePulseDot
import com.example.ui.components.LiveScoresPullRefreshIndicator
import com.example.ui.components.PlCyanAccent
import com.example.ui.components.PlPlum
import com.example.ui.components.PremierLeagueClubHeaderBand
import com.example.ui.components.PremierLeagueSectionTick
import com.example.ui.components.rememberDeferredLivePulseStates
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.TeamBadge
import com.example.ui.components.bouncyClickable
import com.example.ui.theme.LiveCrimson
import com.example.ui.viewmodel.BroadcastUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BroadcastScreen(
    broadcastState: BroadcastUiState,
    onFilterChange: (BroadcastFilter) -> Unit,
    onMergedGameClick: (MergedBroadcastGame) -> Unit,
    onSelectQuality: (Int) -> Unit,
    onToggleFullscreen: (Boolean) -> Unit,
    onClosePlayer: () -> Unit,
    onPlayerError: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefreshPrograms: () -> Unit,
    modifier: Modifier = Modifier,
    playerController: BroadcastPlayerController? = null
) {
    var searchOpen by rememberSaveable { mutableStateOf(broadcastState.searchQuery.isNotBlank()) }
    val query = broadcastState.searchQuery.trim()
    val filteredGames = remember(broadcastState.mergedGames, broadcastState.filter, query) {
        broadcastState.mergedGames.filter { game ->
            val sourceOk = when (broadcastState.filter) {
                BroadcastFilter.ALL -> true
                BroadcastFilter.ANTEN -> game.sources.containsKey(BroadcastSource.ANTEN)
                BroadcastFilter.APARAT -> game.sources.containsKey(BroadcastSource.APARAT)
            }
            val queryOk = query.isBlank() || game.title.contains(query, ignoreCase = true)
            sourceOk && queryOk
        }
    }
    val liveGames = remember(filteredGames) {
        filteredGames
            .filter { it.isLive }
            .sortedBy { game ->
                SportsRepository.broadcastSortKeyMinutes(game.time, isTomorrow = false, isLive = true)
            }
    }
    val todayScheduledGames = remember(filteredGames) {
        filteredGames
            .filter { !it.isLive && !it.isTomorrow }
            .sortedBy { game ->
                SportsRepository.broadcastSortKeyMinutes(game.time, isTomorrow = false)
            }
    }
    val tomorrowScheduledGames = remember(filteredGames) {
        filteredGames
            .filter { !it.isLive && it.isTomorrow }
            .sortedBy { game ->
                SportsRepository.broadcastSortKeyMinutes(game.time, isTomorrow = true)
            }
    }
    val wideOrderedGames = remember(liveGames, todayScheduledGames, tomorrowScheduledGames) {
        liveGames + todayScheduledGames + tomorrowScheduledGames
    }

    val isHighlightPlaying = broadcastState.activeProgramId?.startsWith("highlight_") == true
    val isPlayerActive = !isHighlightPlaying &&
        (broadcastState.activeProgramId != null || !broadcastState.streamUrl.isNullOrBlank())
    val listState = rememberLazyListState()
    LaunchedEffect(broadcastState.activeProgramId) {
        if (!isHighlightPlaying && broadcastState.activeProgramId != null) {
            listState.animateScrollToItem(0)
        }
    }

    val pullRefreshState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = broadcastState.isLoadingPrograms,
        onRefresh = onRefreshPrograms,
        state = pullRefreshState,
        indicator = {
            LiveScoresPullRefreshIndicator(
                state = pullRefreshState,
                isRefreshing = broadcastState.isLoadingPrograms,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("broadcast_pull_to_refresh")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 840.dp && maxHeight >= 500.dp

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("broadcast_lazy_column"),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            if (isWide) {
                item(key = "wide_workspace") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1.3f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AnimatedContent(
                                targetState = isPlayerActive,
                                transitionSpec = {
                                    fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                                },
                                label = "wideBroadcastHeroSwap"
                            ) { playing ->
                                if (playing) {
                                    BroadcastPlayerStage(
                                        activeProgramId = broadcastState.activeProgramId,
                                        programTitle = broadcastState.activeProgramTitle,
                                        sourceLabel = broadcastState.activeSourceLabel,
                                        playerStatus = broadcastState.playerStatus,
                                        streamUrl = broadcastState.streamUrl,
                                        qualities = broadcastState.qualities,
                                        activeQualityIndex = broadcastState.activeQualityIndex,
                                        isFullscreen = broadcastState.isFullscreen,
                                        onSelectQuality = onSelectQuality,
                                        onToggleFullscreen = onToggleFullscreen,
                                        onClosePlayer = onClosePlayer,
                                        onPlayerError = onPlayerError,
                                        controller = playerController
                                    )
                                } else {
                                    FeaturedMatchSlider(
                                        games = broadcastState.mergedGames,
                                        isLoading = broadcastState.isLoadingPrograms,
                                        onGameClick = onMergedGameClick
                                    )
                                }
                            }
                            BroadcastFeedHeader(
                                broadcastState = broadcastState,
                                itemCount = filteredGames.size,
                                searchOpen = searchOpen,
                                onToggleSearch = {
                                    if (searchOpen) {
                                        onSearchChange("")
                                        searchOpen = false
                                    } else {
                                        searchOpen = true
                                    }
                                },
                                onFilterChange = onFilterChange,
                                onSearchChange = onSearchChange,
                                onRefreshPrograms = onRefreshPrograms
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (wideOrderedGames.isEmpty()) {
                                EmptyProgramsBox(
                                    if (query.isNotBlank()) "مسابقه‌ای با این جستجو پیدا نشد."
                                    else "مسابقه‌ای برای پخش امروز و فردا پیدا نشد."
                                )
                            } else {
                                wideOrderedGames.forEach { game ->
                                    BroadcastGameCard(
                                        game = game,
                                        isActive = broadcastState.activeProgramId != null &&
                                            game.sources.values.any { it.id == broadcastState.activeProgramId },
                                        onClick = { onMergedGameClick(game) }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                item(key = "broadcast_hero_stage") {
                    AnimatedContent(
                        targetState = isPlayerActive,
                        transitionSpec = {
                            (fadeIn(tween(240)) + expandVertically(tween(260))) togetherWith
                                (fadeOut(tween(180)) + shrinkVertically(tween(200)))
                        },
                        label = "compactBroadcastHeroSwap"
                    ) { playing ->
                        if (playing) {
                            BroadcastPlayerStage(
                                activeProgramId = broadcastState.activeProgramId,
                                programTitle = broadcastState.activeProgramTitle,
                                sourceLabel = broadcastState.activeSourceLabel,
                                playerStatus = broadcastState.playerStatus,
                                streamUrl = broadcastState.streamUrl,
                                qualities = broadcastState.qualities,
                                activeQualityIndex = broadcastState.activeQualityIndex,
                                isFullscreen = broadcastState.isFullscreen,
                                onSelectQuality = onSelectQuality,
                                onToggleFullscreen = onToggleFullscreen,
                                onClosePlayer = onClosePlayer,
                                onPlayerError = onPlayerError,
                                modifier = Modifier.padding(horizontal = 16.dp),
                                controller = playerController
                            )
                        } else {
                            FeaturedMatchSlider(
                                games = broadcastState.mergedGames,
                                isLoading = broadcastState.isLoadingPrograms,
                                onGameClick = onMergedGameClick
                            )
                        }
                    }
                }

                item(key = "program_header") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        BroadcastFeedHeader(
                            broadcastState = broadcastState,
                            itemCount = filteredGames.size,
                            searchOpen = searchOpen,
                            onToggleSearch = {
                                if (searchOpen) {
                                    onSearchChange("")
                                    searchOpen = false
                                } else {
                                    searchOpen = true
                                }
                            },
                            onFilterChange = onFilterChange,
                            onSearchChange = onSearchChange,
                            onRefreshPrograms = onRefreshPrograms
                        )
                    }
                }

                if (broadcastState.isLoadingPrograms && filteredGames.isEmpty()) {
                    item(key = "loading_programs") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (filteredGames.isEmpty()) {
                    item(key = "empty_merged") {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            EmptyProgramsBox(
                                if (query.isNotBlank()) "مسابقه‌ای با این جستجو پیدا نشد."
                                else "مسابقه‌ای برای پخش امروز و فردا پیدا نشد."
                            )
                        }
                    }
                } else {
                    if (liveGames.isNotEmpty()) {
                        item(key = "live_section_label") {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremierLeagueSectionTick(isLive = true)
                                Text(
                                    text = "در حال پخش زنده",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                        items(liveGames.size, key = { "live_${liveGames[it].key}" }) { idx ->
                            val game = liveGames[idx]
                            val isActive = broadcastState.activeProgramId != null &&
                                game.sources.values.any { it.id == broadcastState.activeProgramId }
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                StaggeredEntrance(index = idx) {
                                    BroadcastGameCard(
                                        game = game,
                                        isActive = isActive,
                                        onClick = { onMergedGameClick(game) }
                                    )
                                }
                            }
                        }
                    }

                    if (todayScheduledGames.isNotEmpty()) {
                        if (liveGames.isNotEmpty() || tomorrowScheduledGames.isNotEmpty()) {
                            item(key = "scheduled_today_section_label") {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PremierLeagueSectionTick()
                                    Text(
                                        text = "برنامهٔ مسابقات امروز",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        }
                        items(todayScheduledGames.size, key = { "sched_today_${todayScheduledGames[it].key}" }) { idx ->
                            val game = todayScheduledGames[idx]
                            val isActive = broadcastState.activeProgramId != null &&
                                game.sources.values.any { it.id == broadcastState.activeProgramId }
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                StaggeredEntrance(index = idx + liveGames.size) {
                                    BroadcastGameCard(
                                        game = game,
                                        isActive = isActive,
                                        onClick = { onMergedGameClick(game) }
                                    )
                                }
                            }
                        }
                    }

                    if (tomorrowScheduledGames.isNotEmpty()) {
                        item(key = "scheduled_tomorrow_section_label") {
                            Row(
                                modifier = Modifier
                                    .padding(horizontal = 16.dp, vertical = 2.dp)
                                    .testTag("tomorrow_section_header"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PremierLeagueSectionTick()
                                Text(
                                    text = "برنامهٔ مسابقات فردا",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                        items(tomorrowScheduledGames.size, key = { "sched_tmrw_${tomorrowScheduledGames[it].key}" }) { idx ->
                            val game = tomorrowScheduledGames[idx]
                            val isActive = broadcastState.activeProgramId != null &&
                                game.sources.values.any { it.id == broadcastState.activeProgramId }
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                StaggeredEntrance(index = idx + liveGames.size + todayScheduledGames.size) {
                                    BroadcastGameCard(
                                        game = game,
                                        isActive = isActive,
                                        onClick = { onMergedGameClick(game) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
        }
    }
}

@Composable
private fun BroadcastFeedHeader(
    broadcastState: BroadcastUiState,
    itemCount: Int,
    searchOpen: Boolean,
    onToggleSearch: () -> Unit,
    onFilterChange: (BroadcastFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefreshPrograms: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onRefreshPrograms)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "به‌روزرسانی پخش‌ها",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = SportsRepository.toPersianDigits(itemCount),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("broadcast_toggle_search")
                ) {
                    Icon(
                        imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = if (searchOpen) "بستن جستجو" else "جستجو",
                        tint = if (searchOpen) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = searchOpen || broadcastState.searchQuery.isNotEmpty(),
            enter = expandVertically(tween(220)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
        ) {
            OutlinedTextField(
                value = broadcastState.searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = { Text("جستجوی مسابقه یا تیم…", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                trailingIcon = if (broadcastState.searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "پاک کردن", modifier = Modifier.size(16.dp))
                        }
                    }
                } else null,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("broadcast_search_input")
            )
        }
    }
}

@Composable
private fun BroadcastGameCard(
    game: MergedBroadcastGame,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val thumbUrl = game.posterUrl

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .bouncyClickable(onClick = onClick)
            .testTag("merged_game_${game.key}"),
        shape = RoundedCornerShape(15.dp),
        color = if (isActive) {
            PlPlum.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        tonalElevation = if (isActive) 3.dp else 1.dp,
        border = BorderStroke(
            width = if (isActive) 1.3.dp else 0.7.dp,
            color = if (isActive) PlCyanAccent
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Premier League 2026 Broadcast top chevron accent band
            PremierLeagueClubHeaderBand(
                teamName = game.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            val cardBgColor = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surface
            }
            val livePulsePair = if (game.isLive) {
                rememberDeferredLivePulseStates(
                    label = "liveGameLogoBlink_${game.key}",
                    minAlpha = 0.06f,
                    blinkDurationMs = 480
                )
            } else null

            Box(
                modifier = Modifier.testTag("game_logo_container_${game.key}"),
                contentAlignment = Alignment.Center
            ) {
                when {
                    thumbUrl.isNotBlank() -> {
                        var thumbLoaded by remember(thumbUrl) { mutableStateOf(false) }
                        val thumbRequest = remember(thumbUrl) {
                            ImageRequest.Builder(context)
                                .data(thumbUrl)
                                .size(162, 162)
                                .addHeader("User-Agent", SportsRepository.BROWSER_USER_AGENT)
                                .addHeader("Referer", SportsRepository.refererForImageUrl(thumbUrl))
                                .addHeader("Accept", SportsRepository.IMAGE_ACCEPT_HEADER)
                                .crossfade(false)
                                .memoryCacheKey("${thumbUrl}_162")
                                .diskCacheKey(thumbUrl)
                                .build()
                        }
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .then(
                                    if (livePulsePair != null) {
                                        val blinkState = livePulsePair.first
                                        Modifier.drawWithContent {
                                            drawContent()
                                            val strokePx = 1.8.dp.toPx()
                                            val radiusPx = 15.dp.toPx()
                                            drawRoundRect(
                                                color = LiveCrimson.copy(alpha = 0.30f + 0.70f * blinkState.value),
                                                cornerRadius = CornerRadius(radiusPx, radiusPx),
                                                style = Stroke(width = strokePx)
                                            )
                                        }
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!thumbLoaded) {
                                GameVisualFallbackBadge(game = game)
                            }
                            AsyncImage(
                                model = thumbRequest,
                                contentDescription = game.title,
                                contentScale = ContentScale.Crop,
                                onSuccess = { thumbLoaded = true },
                                onError = { thumbLoaded = false },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    game.hostLogoUrl.isNotBlank() || game.guestLogoUrl.isNotBlank() -> {
                        Box(
                            modifier = Modifier
                                .size(width = 56.dp, height = 44.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .then(
                                    if (livePulsePair != null) {
                                        val blinkState = livePulsePair.first
                                        Modifier
                                            .background(LiveCrimson.copy(alpha = 0.08f))
                                            .drawWithContent {
                                                drawContent()
                                                val strokePx = 1.6.dp.toPx()
                                                val radiusPx = 13.dp.toPx()
                                                drawRoundRect(
                                                    color = LiveCrimson.copy(alpha = 0.30f + 0.70f * blinkState.value),
                                                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                                                    style = Stroke(width = strokePx)
                                                )
                                            }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            TeamBadge(
                                logoUrl = game.hostLogoUrl,
                                teamName = game.title,
                                size = 27.dp,
                                modifier = Modifier.align(Alignment.CenterStart)
                            )
                            TeamBadge(
                                logoUrl = game.guestLogoUrl,
                                teamName = game.title,
                                size = 27.dp,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .offset(x = (-2).dp)
                            )
                        }
                    }
                    else -> {
                        GameVisualFallbackBadge(game = game)
                    }
                }

                if (livePulsePair != null) {
                    BlinkingLiveLogoBeacon(
                        cardBgColor = cardBgColor,
                        blinkAlphaState = livePulsePair.first,
                        radarProgressState = livePulsePair.second,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 8.dp, y = (-8).dp)
                            .testTag("game_logo_live_mark_${game.key}")
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                if (game.leagueTitle.isNotBlank()) {
                    Text(
                        text = game.leagueTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (livePulsePair != null) {
                        val blinkState = livePulsePair.first
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = LiveCrimson
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Canvas(modifier = Modifier.size(6.dp)) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = blinkState.value),
                                        radius = size.minDimension / 2f
                                    )
                                }
                                Text(
                                    text = "زنده",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    } else if (game.isTomorrow) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = PlPlum
                        ) {
                            Text(
                                text = "فردا",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = PlCyanAccent,
                                modifier = Modifier
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                    .testTag("game_day_${game.key}")
                            )
                        }
                    }
                    val displayTime = remember(game.time) {
                        SportsRepository.resolveBestDisplayClockTime(game.time)
                            .ifBlank { SportsRepository.toPersianDigits(game.time) }
                    }
                    if (displayTime.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = PlPlum,
                            modifier = Modifier.testTag("game_time_${game.key}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = "ساعت بازی",
                                    tint = PlCyanAccent,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = displayTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = if (isActive) PlCyanAccent else PlPlum,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isActive) Icons.Rounded.Equalizer else Icons.Rounded.PlayArrow,
                        contentDescription = if (isActive) "در حال پخش" else "تماشا",
                        tint = if (isActive) PlPlum else PlCyanAccent,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun BlinkingLiveLogoBeacon(
    cardBgColor: Color,
    blinkAlphaState: State<Float>,
    radarProgressState: State<Float>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(24.dp)) {
        val blinkAlpha = blinkAlphaState.value
        val radarProgress = radarProgressState.value
        val maxRadius = size.minDimension / 2f
        val coreRadius = 5.dp.toPx()
        val cutoutRadius = 6.8.dp.toPx()
        val radarRadius = coreRadius + (maxRadius - coreRadius) * radarProgress
        val radarAlpha = (1f - radarProgress) * 0.80f

        // Expanding outer crimson pulse wave
        drawCircle(
            color = LiveCrimson.copy(alpha = radarAlpha),
            radius = radarRadius
        )
        // Cutout ring to separate beacon cleanly from the match logo/poster
        drawCircle(
            color = cardBgColor,
            radius = cutoutRadius
        )
        // Dim dark-red base so the LED lamp visibly turns ON and OFF
        drawCircle(
            color = LiveCrimson.copy(alpha = 0.22f),
            radius = coreRadius
        )
        // Blinking live crimson LED core
        drawCircle(
            color = LiveCrimson.copy(alpha = blinkAlpha),
            radius = coreRadius * (0.86f + 0.14f * blinkAlpha)
        )
        // Bright white glint at peak blink
        drawCircle(
            color = Color.White.copy(alpha = ((blinkAlpha - 0.25f) / 0.75f).coerceIn(0f, 0.9f)),
            radius = 1.9.dp.toPx()
        )
    }
}

@Composable
private fun GameVisualFallbackBadge(game: MergedBroadcastGame) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (game.isLive) MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            ),
        contentAlignment = Alignment.Center
    ) {
        if (game.isLive) {
            LivePulseDot(color = LiveCrimson, size = 8.dp)
        } else {
            Icon(
                imageVector = Icons.Rounded.LiveTv,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun EmptyProgramsBox(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(28.dp)
        )
    }
}
