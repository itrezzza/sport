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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LiveTv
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.CrmAdBanner
import com.example.data.model.BroadcastFilter
import com.example.data.model.BroadcastMatchTelemetry
import com.example.data.model.BroadcastSource
import com.example.data.model.LeagueGroup
import com.example.data.model.MatchSummary
import com.example.data.model.MergedBroadcastGame
import com.example.data.network.SportsRepository
import com.example.ui.components.ApplePlayCircleButton
import com.example.ui.components.ApplePlayStyle
import com.example.ui.components.BroadcastPlayerController
import com.example.ui.components.BroadcastPlayerStage
import com.example.ui.components.FeaturedMatchSlider
import com.example.ui.components.LeagueCompetitionBadge
import com.example.ui.components.LiveBroadcastMonitorCard
import com.example.ui.components.LiveBroadcastStudioDeck
import com.example.ui.components.LiveBroadcastStudioHeader
import com.example.ui.components.LivePulseIndicator
import com.example.ui.components.LiveScoresPullRefreshIndicator
import com.example.ui.components.PlCyanAccent
import com.example.ui.components.PlPlum
import com.example.ui.components.PlPlumDeep
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.TeamKitPalette
import com.example.ui.components.TeamLogo
import com.example.ui.components.bouncyClickable
import com.example.ui.components.parseBroadcastMatchTeams
import com.example.ui.components.rememberReducedMotionEnabled
import com.example.ui.components.resolveLiveScoreForBroadcastGame
import com.example.ui.components.resolveMatchKitPair
import com.example.ui.theme.BeinViolet
import com.example.ui.theme.BeinVioletDeep
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.viewmodel.BroadcastUiState

private enum class BroadcastScheduleTab {
    ALL, LIVE, TODAY, TOMORROW
}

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
    playerController: BroadcastPlayerController? = null,
    broadcastTelemetry: BroadcastMatchTelemetry = BroadcastMatchTelemetry(),
    liveScoreLeagues: List<LeagueGroup> = emptyList(),
    onOpenMatchDetail: ((MatchSummary, String, Int) -> Unit)? = null,
    isChatOpen: Boolean = false,
    onToggleChat: (() -> Unit)? = null,
    chatOverlayContent: (@Composable BoxScope.() -> Unit)? = null
) {
    var scheduleTab by rememberSaveable { mutableStateOf(BroadcastScheduleTab.ALL) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var liveDeckMode by rememberSaveable { mutableStateOf(true) }

    val query = broadcastState.searchQuery.trim()
    val filteredGames = remember(broadcastState.mergedGames, broadcastState.filter, query) {
        broadcastState.mergedGames.filter { game ->
            val sourceOk = when (broadcastState.filter) {
                BroadcastFilter.ALL -> true
                BroadcastFilter.ANTEN -> game.sources.containsKey(BroadcastSource.ANTEN)
                BroadcastFilter.APARAT -> game.sources.containsKey(BroadcastSource.APARAT)
            }
            val queryOk = query.isBlank() ||
                game.title.contains(query, ignoreCase = true) ||
                game.leagueTitle.contains(query, ignoreCase = true)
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

    val visibleLiveGames = remember(liveGames, scheduleTab) {
        when (scheduleTab) {
            BroadcastScheduleTab.ALL, BroadcastScheduleTab.LIVE -> liveGames
            BroadcastScheduleTab.TODAY, BroadcastScheduleTab.TOMORROW -> emptyList()
        }
    }
    val visibleTodayGames = remember(todayScheduledGames, scheduleTab) {
        when (scheduleTab) {
            BroadcastScheduleTab.ALL, BroadcastScheduleTab.TODAY -> todayScheduledGames
            BroadcastScheduleTab.LIVE, BroadcastScheduleTab.TOMORROW -> emptyList()
        }
    }
    val visibleTomorrowGames = remember(tomorrowScheduledGames, scheduleTab) {
        when (scheduleTab) {
            BroadcastScheduleTab.ALL, BroadcastScheduleTab.TOMORROW -> tomorrowScheduledGames
            BroadcastScheduleTab.LIVE, BroadcastScheduleTab.TODAY -> emptyList()
        }
    }
    val wideOrderedGames = remember(visibleLiveGames, visibleTodayGames, visibleTomorrowGames) {
        visibleLiveGames + visibleTodayGames + visibleTomorrowGames
    }
    val liveScoresByGameKey = remember(visibleLiveGames, liveScoreLeagues) {
        if (visibleLiveGames.isEmpty() || liveScoreLeagues.isEmpty()) {
            emptyMap()
        } else {
            buildMap(visibleLiveGames.size) {
                visibleLiveGames.forEach { game ->
                    resolveLiveScoreForBroadcastGame(game, liveScoreLeagues)?.let { match ->
                        put(game.key, match)
                    }
                }
            }
        }
    }
    val hasAnyVisibleGames = visibleLiveGames.isNotEmpty() ||
        visibleTodayGames.isNotEmpty() ||
        visibleTomorrowGames.isNotEmpty()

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
                contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                      Column {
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
                                            controller = playerController,
                                            isChatOpen = isChatOpen,
                                            onToggleChat = onToggleChat,
                                            chatOverlayContent = chatOverlayContent,
                                            telemetry = broadcastTelemetry,
                                            onOpenMatchDetail = onOpenMatchDetail,
                                            enablePremierLeagueBroadcastHud = true
                                        )
                                        CrmAdBanner()
                                      }
                                    } else {
                                      Column {
                                        FeaturedMatchSlider(
                                            games = broadcastState.mergedGames,
                                            isLoading = broadcastState.isLoadingPrograms,
                                            onGameClick = onMergedGameClick
                                        )
                                        CrmAdBanner()
                                      }
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                BroadcastScheduleToolbar(
                                    selectedTab = scheduleTab,
                                    liveCount = liveGames.size,
                                    hasTomorrow = tomorrowScheduledGames.isNotEmpty(),
                                    searchOpen = searchOpen,
                                    searchQuery = broadcastState.searchQuery,
                                    onSelectTab = { scheduleTab = it },
                                    onToggleSearch = {
                                        if (searchOpen) {
                                            onSearchChange("")
                                            searchOpen = false
                                        } else {
                                            searchOpen = true
                                        }
                                    },
                                    onSearchChange = onSearchChange
                                )
                                if (wideOrderedGames.isEmpty()) {
                                    EmptyProgramsBox(
                                        if (query.isNotBlank()) "مسابقه‌ای با این جستجو پیدا نشد."
                                        else if (scheduleTab == BroadcastScheduleTab.LIVE) "در حال حاضر پخش زنده‌ای در جریان نیست."
                                        else "مسابقه‌ای برای پخش امروز و فردا پیدا نشد."
                                    )
                                } else {
                                    wideOrderedGames.forEach { game ->
                                        BroadcastGameCard(
                                            game = game,
                                            matchedScore = liveScoresByGameKey[game.key],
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
                              Column {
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
                                    controller = playerController,
                                    isChatOpen = isChatOpen,
                                    onToggleChat = onToggleChat,
                                    chatOverlayContent = chatOverlayContent,
                                    telemetry = broadcastTelemetry,
                                    onOpenMatchDetail = onOpenMatchDetail,
                                    enablePremierLeagueBroadcastHud = true
                                )
                                CrmAdBanner()
                              }
                            } else {
                              Column {
                                FeaturedMatchSlider(
                                    games = broadcastState.mergedGames,
                                    isLoading = broadcastState.isLoadingPrograms,
                                    onGameClick = onMergedGameClick
                                )
                                CrmAdBanner()
                              }
                            }
                        }
                    }

                    item(key = "broadcast_toolbar") {
                        BroadcastScheduleToolbar(
                            selectedTab = scheduleTab,
                            liveCount = liveGames.size,
                            hasTomorrow = tomorrowScheduledGames.isNotEmpty(),
                            searchOpen = searchOpen,
                            searchQuery = broadcastState.searchQuery,
                            onSelectTab = { scheduleTab = it },
                            onToggleSearch = {
                                if (searchOpen) {
                                    onSearchChange("")
                                    searchOpen = false
                                } else {
                                    searchOpen = true
                                }
                            },
                            onSearchChange = onSearchChange
                        )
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
                    } else if (!hasAnyVisibleGames) {
                        item(key = "empty_merged") {
                            Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                EmptyProgramsBox(
                                    when {
                                        query.isNotBlank() -> "مسابقه‌ای با این جستجو پیدا نشد."
                                        scheduleTab == BroadcastScheduleTab.LIVE -> "در حال حاضر پخش زنده‌ای در جریان نیست."
                                        scheduleTab == BroadcastScheduleTab.TOMORROW -> "برنامه‌ای برای پخش فردا ثبت نشده است."
                                        else -> "مسابقه‌ای برای پخش امروز و فردا پیدا نشد."
                                    }
                                )
                            }
                        }
                    } else {
                        if (visibleLiveGames.isNotEmpty()) {
                            val showDeckLayout = visibleLiveGames.size >= 2 &&
                                scheduleTab == BroadcastScheduleTab.ALL &&
                                liveDeckMode

                            item(key = "live_section_label", contentType = "live_studio_header") {
                                LiveBroadcastStudioHeader(
                                    liveCount = visibleLiveGames.size,
                                    showLayoutToggle = visibleLiveGames.size >= 2 && scheduleTab == BroadcastScheduleTab.ALL,
                                    isDeckMode = liveDeckMode,
                                    onToggleLayout = { liveDeckMode = !liveDeckMode }
                                )
                            }

                            if (showDeckLayout) {
                                item(key = "live_studio_deck", contentType = "live_studio_deck") {
                                    LiveBroadcastStudioDeck(
                                        liveGames = visibleLiveGames,
                                        liveScoresByKey = liveScoresByGameKey,
                                        activeProgramId = broadcastState.activeProgramId,
                                        onGameClick = onMergedGameClick
                                    )
                                }
                            } else {
                                items(
                                    count = visibleLiveGames.size,
                                    key = { "live_${visibleLiveGames[it].key}" },
                                    contentType = { "broadcast_live_monitor" }
                                ) { idx ->
                                    val game = visibleLiveGames[idx]
                                    val isActive = broadcastState.activeProgramId != null &&
                                        game.sources.values.any { it.id == broadcastState.activeProgramId }
                                    Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                        StaggeredEntrance(index = idx) {
                                            LiveBroadcastMonitorCard(
                                                game = game,
                                                matchedScore = liveScoresByGameKey[game.key],
                                                channelNumber = idx + 1,
                                                isActive = isActive,
                                                onClick = { onMergedGameClick(game) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (visibleTodayGames.isNotEmpty()) {
                            if (visibleLiveGames.isNotEmpty() || visibleTomorrowGames.isNotEmpty() || scheduleTab == BroadcastScheduleTab.TODAY) {
                                item(key = "scheduled_today_section_label", contentType = "section_header") {
                                    BroadcastSectionHeader(
                                        title = "برنامهٔ مسابقات امروز",
                                        count = visibleTodayGames.size,
                                        isLive = false
                                    )
                                }
                            }
                            items(
                                count = visibleTodayGames.size,
                                key = { "sched_today_${visibleTodayGames[it].key}" },
                                contentType = { "broadcast_ticket_card" }
                            ) { idx ->
                                val game = visibleTodayGames[idx]
                                val isActive = broadcastState.activeProgramId != null &&
                                    game.sources.values.any { it.id == broadcastState.activeProgramId }
                                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                    StaggeredEntrance(index = idx + visibleLiveGames.size) {
                                        BroadcastGameCard(
                                            game = game,
                                            isActive = isActive,
                                            onClick = { onMergedGameClick(game) }
                                        )
                                    }
                                }
                            }
                        }

                        if (visibleTomorrowGames.isNotEmpty()) {
                            item(key = "scheduled_tomorrow_section_label", contentType = "section_header") {
                                BroadcastSectionHeader(
                                    title = "برنامهٔ مسابقات فردا",
                                    count = visibleTomorrowGames.size,
                                    isLive = false,
                                    modifier = Modifier.testTag("tomorrow_section_header")
                                )
                            }
                            items(
                                count = visibleTomorrowGames.size,
                                key = { "sched_tmrw_${visibleTomorrowGames[it].key}" },
                                contentType = { "broadcast_ticket_card" }
                            ) { idx ->
                                val game = visibleTomorrowGames[idx]
                                val isActive = broadcastState.activeProgramId != null &&
                                    game.sources.values.any { it.id == broadcastState.activeProgramId }
                                Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                                    StaggeredEntrance(index = idx + visibleLiveGames.size + visibleTodayGames.size) {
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
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun BroadcastScheduleToolbar(
    selectedTab: BroadcastScheduleTab,
    liveCount: Int,
    hasTomorrow: Boolean,
    searchOpen: Boolean,
    searchQuery: String,
    onSelectTab: (BroadcastScheduleTab) -> Unit,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit
) {
    val reducedMotion = rememberReducedMotionEnabled()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BroadcastToolbarPill(
                    label = "همه",
                    selected = selectedTab == BroadcastScheduleTab.ALL,
                    onClick = { onSelectTab(BroadcastScheduleTab.ALL) },
                    modifier = Modifier.testTag("broadcast_filter_all")
                )
                BroadcastToolbarPill(
                    label = if (liveCount > 0) "زنده (${SportsRepository.toPersianDigits(liveCount)})" else "زنده",
                    selected = selectedTab == BroadcastScheduleTab.LIVE,
                    onClick = { onSelectTab(BroadcastScheduleTab.LIVE) },
                    showLiveDot = true,
                    modifier = Modifier.testTag("broadcast_filter_live")
                )
                BroadcastToolbarPill(
                    label = "امروز",
                    selected = selectedTab == BroadcastScheduleTab.TODAY,
                    onClick = { onSelectTab(BroadcastScheduleTab.TODAY) },
                    modifier = Modifier.testTag("broadcast_filter_today")
                )
                if (hasTomorrow) {
                    BroadcastToolbarPill(
                        label = "فردا",
                        selected = selectedTab == BroadcastScheduleTab.TOMORROW,
                        onClick = { onSelectTab(BroadcastScheduleTab.TOMORROW) },
                        modifier = Modifier.testTag("broadcast_filter_tomorrow")
                    )
                }
            }

            IconButton(
                onClick = onToggleSearch,
                modifier = Modifier
                    .size(36.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("broadcast_toggle_search")
            ) {
                Icon(
                    imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = if (searchOpen) "بستن جستجو" else "جستجو",
                    tint = if (searchOpen) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = searchOpen || searchQuery.isNotEmpty(),
            enter = expandVertically(tween(if (reducedMotion) 0 else 160)) + fadeIn(tween(if (reducedMotion) 0 else 140)),
            exit = shrinkVertically(tween(if (reducedMotion) 0 else 130)) + fadeOut(tween(if (reducedMotion) 0 else 110))
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = {
                    Text(
                        text = "جستجوی مسابقه، تیم یا لیگ…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "پاک کردن",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else null,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BeinViolet,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .testTag("broadcast_search_input")
            )
        }
    }
}

@Composable
private fun BroadcastToolbarPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showLiveDot: Boolean = false
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val containerColor by animateColorAsState(
        targetValue = if (selected) PlPlum else Color.Transparent,
        animationSpec = tween(if (reducedMotion) 0 else 140),
        label = "broadcastToolbarPillBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
        animationSpec = tween(if (reducedMotion) 0 else 140),
        label = "broadcastToolbarPillText"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (showLiveDot) {
            LivePulseIndicator(
                color = if (selected) PlCyanAccent else LiveCrimson,
                size = 4.5.dp
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontFeatureSettings = "tnum"
            ),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun BroadcastSectionHeader(
    title: String,
    count: Int,
    isLive: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(15.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(
                    Brush.verticalGradient(
                        if (isLive) listOf(LiveCrimson, Color(0xFFFF6B8A))
                        else listOf(BeinViolet, BroadcastCyan)
                    )
                )
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp),
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isLive) LiveCrimson.copy(alpha = 0.14f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
        ) {
            Text(
                text = SportsRepository.toPersianDigits(count),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontFeatureSettings = "tnum"
                ),
                fontWeight = FontWeight.ExtraBold,
                color = if (isLive) LiveCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

/**
 * Dual-tier Sports TV Broadcast Card:
 * - LIVE matches render as cinematic widescreen DAZN/Apple-TV style Broadcast Channel Cards
 *   backed by each match's unique poster artwork (or dual-club stadium mesh) so every live tile feels rich & distinct.
 * - Upcoming matches render as sleek Diagonal-Cut TV Program Cards featuring a crisp angled
 *   poster/club-split visual thumbnail on the start edge, official competition emblem, team logos, and glossy play CTA.
 */
@Composable
private fun BroadcastGameCard(
    game: MergedBroadcastGame,
    isActive: Boolean,
    onClick: () -> Unit,
    matchedScore: MatchSummary? = null
) {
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

    if (game.isLive) {
        LiveBroadcastMonitorCard(
            game = game,
            matchedScore = matchedScore,
            isActive = isActive,
            onClick = onClick
        )
    } else {
        ScheduledBroadcastTicketCard(
            game = game,
            resolvedTeams = resolvedTeams,
            kitPair = kitPair,
            displayTime = displayTime,
            isActive = isActive,
            onClick = onClick
        )
    }
}


/**
 * Sleek Diagonal-Bevel TV Program Card for scheduled Today & Tomorrow broadcasts:
 * Every card carries its own real match poster (or dynamic dual-club angled split) on the start edge,
 * giving rich visual variety without monotonous dark walls or bland generic boxes.
 */
@Composable
private fun ScheduledBroadcastTicketCard(
    game: MergedBroadcastGame,
    resolvedTeams: Pair<String, String>?,
    kitPair: Pair<TeamKitPalette, TeamKitPalette>?,
    displayTime: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val cardShape = RoundedCornerShape(16.dp)

    val slantedThumbShape = remember(isRtl) {
        GenericShape { size, _ ->
            val cut = size.width * 0.14f
            if (isRtl) {
                // Start edge is right, inner beveled edge is left
                moveTo(cut, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            } else {
                // Start edge is left, inner beveled edge is right
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width - cut, size.height)
                lineTo(0f, size.height)
                close()
            }
        }
    }

    val posterRequest = remember(game.posterUrl) {
        if (game.posterUrl.isBlank()) null
        else ImageRequest.Builder(context)
            .data(game.posterUrl)
            .size(280, 220)
            .allowRgb565(true)
            .addHeader("User-Agent", SportsRepository.BROWSER_USER_AGENT)
            .addHeader("Referer", SportsRepository.refererForImageUrl(game.posterUrl))
            .addHeader("Accept", SportsRepository.IMAGE_ACCEPT_HEADER)
            .crossfade(false)
            .memoryCacheKey("${game.posterUrl}_ticket")
            .diskCacheKey(game.posterUrl)
            .build()
    }

    val cardBaseColor = if (isDark) Color(0xFF151223) else Color(0xFFFFFFFF)
    val accentTint = kitPair?.first?.primary ?: BeinViolet

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(94.dp)
            .bouncyClickable(pressedScale = 0.985f, onClick = onClick)
            .testTag("merged_game_${game.key}"),
        shape = cardShape,
        color = cardBaseColor,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 0.9.dp,
            color = if (isActive) BroadcastCyan
            else if (isDark) Color.White.copy(alpha = 0.10f)
            else accentTint.copy(alpha = 0.20f)
        ),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val sheenBrush = Brush.horizontalGradient(
                        colors = listOf(
                            accentTint.copy(alpha = if (isDark) 0.14f else 0.07f),
                            Color.Transparent
                        )
                    )
                    onDrawBehind {
                        drawRect(brush = sheenBrush)
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Angled TV Broadcast Visual Thumbnail (Poster or Dual-Club Split Crest Stage)
            Box(
                modifier = Modifier
                    .width(98.dp)
                    .fillMaxHeight()
                    .clip(slantedThumbShape)
            ) {
                var posterLoaded by remember(game.posterUrl) { mutableStateOf(false) }

                if (!posterLoaded || posterRequest == null) {
                    DiagonalClubSplitVisual(
                        hostKit = kitPair?.first,
                        guestKit = kitPair?.second,
                        hostLogoUrl = game.hostLogoUrl,
                        guestLogoUrl = game.guestLogoUrl,
                        hostName = resolvedTeams?.first.orEmpty(),
                        guestName = resolvedTeams?.second.orEmpty(),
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

                // Bottom frosted dark scrim for crisp time pill on the artwork
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xDE090A12))
                            )
                        )
                )

                // Tomorrow tag at top-start of thumbnail
                if (game.isTomorrow) {
                    Text(
                        text = "فردا",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        fontWeight = FontWeight.Black,
                        color = PlPlumDeep,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(PlCyanAccent)
                            .padding(horizontal = 6.dp, vertical = 1.5.dp)
                            .testTag("game_day_${game.key}")
                    )
                }

                // Kickoff time anchored cleanly at bottom of thumbnail
                if (displayTime.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                            .testTag("game_time_${game.key}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = "ساعت بازی",
                            tint = PlCyanAccent,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = displayTime,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }

            // 2. Crisp Broadcast Matchup / Show Details
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top competition row with real LeagueCompetitionBadge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LeagueCompetitionBadge(
                        leagueTitle = game.leagueTitle,
                        leagueLogoUrl = game.leagueLogoUrl,
                        sportId = game.sportId,
                        size = 19.dp,
                        borderWidth = 1.dp,
                        modifier = Modifier.testTag("game_logo_container_${game.key}")
                    )
                    Text(
                        text = game.leagueTitle.ifBlank { "پخش زنده ورزشی" },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) BroadcastCyan.copy(alpha = 0.88f) else PlPlum.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Center Matchup or Program Title
                if (resolvedTeams != null) {
                    val (hostName, guestName) = resolvedTeams
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TeamLogo(
                                logoUrl = game.hostLogoUrl,
                                teamName = hostName,
                                size = 20.dp,
                                highlightBorder = false
                            )
                            Text(
                                text = hostName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TeamLogo(
                                logoUrl = game.guestLogoUrl,
                                teamName = guestName,
                                size = 20.dp,
                                highlightBorder = false
                            )
                            Text(
                                text = guestName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }

            // 3. Apple Liquid Glass Circular Play Button
            ApplePlayCircleButton(
                size = 38.dp,
                isActive = isActive,
                style = ApplePlayStyle.APPLE_SURFACE,
                contentDescription = if (isActive) "در حال پخش" else "تماشا",
                modifier = Modifier.padding(end = 11.dp)
            )
        }
    }
}


/**
 * Vibrant diagonal 2-club split artwork for scheduled broadcast thumbnails when a poster image isn't provided.
 */
@Composable
private fun DiagonalClubSplitVisual(
    hostKit: TeamKitPalette?,
    guestKit: TeamKitPalette?,
    hostLogoUrl: String,
    guestLogoUrl: String,
    hostName: String,
    guestName: String,
    modifier: Modifier = Modifier
) {
    val c1 = hostKit?.primary ?: BeinVioletDeep
    val c2 = guestKit?.primary ?: PlPlum
    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val diagonalRight = Path().apply {
                moveTo(w * 0.62f, 0f)
                lineTo(w, 0f)
                lineTo(w, h)
                lineTo(w * 0.38f, h)
                close()
            }
            val darkOverlay = Color.Black.copy(alpha = 0.24f)
            val lineColor = Color.White.copy(alpha = 0.32f)
            val lineStart = Offset(w * 0.62f, 0f)
            val lineEnd = Offset(w * 0.38f, h)
            val lineWidth = 1.2.dp.toPx()

            onDrawBehind {
                drawRect(color = c1)
                drawPath(diagonalRight, color = c2)
                drawRect(color = darkOverlay)
                drawLine(color = lineColor, start = lineStart, end = lineEnd, strokeWidth = lineWidth)
            }
        },
        contentAlignment = Alignment.Center
    ) {
        if (hostLogoUrl.isNotBlank() || guestLogoUrl.isNotBlank()) {
            Row(
                modifier = Modifier.padding(bottom = 14.dp, start = 6.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TeamLogo(
                    logoUrl = hostLogoUrl,
                    teamName = hostName,
                    size = 24.dp,
                    highlightBorder = false
                )
                TeamLogo(
                    logoUrl = guestLogoUrl,
                    teamName = guestName,
                    size = 24.dp,
                    highlightBorder = false
                )
            }
        } else {
            Icon(
                imageVector = Icons.Rounded.LiveTv,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .padding(bottom = 10.dp)
                    .size(24.dp)
            )
        }
    }
}

@Composable
private fun EmptyProgramsBox(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.9.dp, BeinViolet.copy(alpha = 0.22f)),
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
