package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SportsVolleyball
import androidx.compose.material.icons.rounded.Stadium
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LeagueGroup
import com.example.data.model.MatchSummary
import com.example.data.model.ScoreFilter
import com.example.data.model.SportCategory
import com.example.data.network.SportsRepository
import com.example.ui.components.EmptyCrestLottie
import com.example.ui.components.LeagueCompetitionBadge
import com.example.ui.components.LivePulseBeacon
import com.example.ui.components.LiveScoresPullRefreshIndicator
import com.example.ui.components.MatchSkeletonLoader
import com.example.ui.components.MatchSkeletonVariant
import com.example.ui.components.PremierLeagueBroadcastMatchRow
import com.example.ui.components.StadiumFilterPill
import com.example.ui.components.StadiumGlassCard
import com.example.ui.components.StadiumSearchField
import com.example.ui.components.rememberReducedMotionEnabled
import com.example.ui.theme.BeinViolet
import com.example.ui.theme.BeinVioletBright
import com.example.ui.theme.BeinVioletDeep
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonGlow
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.viewmodel.ScoresUiState

private enum class ScoreScheduleFilter(val labelFa: String) {
    ALL("همه"),
    UPCOMING("پیش‌رو"),
    FINISHED("پایان‌یافته")
}

private fun sportIcon(category: SportCategory): ImageVector = when (category) {
    SportCategory.ALL -> Icons.Rounded.GridView
    SportCategory.FOOTBALL -> Icons.Rounded.SportsSoccer
    SportCategory.VOLLEYBALL -> Icons.Rounded.SportsVolleyball
    SportCategory.BASKETBALL -> Icons.Rounded.SportsBasketball
    SportCategory.FUTSAL -> Icons.Rounded.Stadium
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoresScreen(
    scoresState: ScoresUiState,
    watchedMatchIds: Set<String>,
    onFilterChange: (ScoreFilter) -> Unit,
    onSportChange: (SportCategory) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefreshClick: () -> Unit,
    onMatchClick: (MatchSummary, String, Int) -> Unit,
    onToggleWatchMatch: (MatchSummary, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchOpen by rememberSaveable { mutableStateOf(scoresState.searchQuery.isNotBlank()) }
    var scheduleFilter by rememberSaveable { mutableStateOf(ScoreScheduleFilter.ALL) }
    val collapsedLeagues = remember { mutableStateMapOf<String, Boolean>() }
    val query = scoresState.searchQuery.trim()
    val listState = rememberLazyListState()

    val liveInSportCount = remember(scoresState.leagues, scoresState.sportCategory) {
        var live = 0
        scoresState.leagues.forEach { league ->
            val matchesSport = scoresState.sportCategory.sportId == null ||
                league.sport == scoresState.sportCategory.sportId
            if (matchesSport) {
                league.matches.forEach { if (it.isLive) live++ }
            }
        }
        live
    }

    val filteredLeagues = remember(
        scoresState.leagues,
        scoresState.sportCategory,
        scoresState.filter,
        scheduleFilter,
        query
    ) {
        scoresState.leagues.mapNotNull { league ->
            val sportMatches = scoresState.sportCategory.sportId == null ||
                league.sport == scoresState.sportCategory.sportId
            if (!sportMatches) return@mapNotNull null

            val visibleMatches = league.matches.filter { m ->
                val liveOk = scoresState.filter == ScoreFilter.ALL || m.isLive
                val scheduleOk = if (scoresState.filter == ScoreFilter.LIVE) {
                    true
                } else {
                    when (scheduleFilter) {
                        ScoreScheduleFilter.ALL -> true
                        ScoreScheduleFilter.UPCOMING -> !m.isLive && m.goals == null
                        ScoreScheduleFilter.FINISHED -> !m.isLive && m.goals != null
                    }
                }
                val queryOk = query.isBlank() ||
                    league.title.contains(query, ignoreCase = true) ||
                    m.host.name.contains(query, ignoreCase = true) ||
                    m.guest.name.contains(query, ignoreCase = true)
                liveOk && scheduleOk && queryOk
            }
            if (visibleMatches.isEmpty()) null else league.copy(matches = visibleMatches)
        }
    }

    val pullRefreshState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = scoresState.isManualScoreSyncing,
        onRefresh = onRefreshClick,
        state = pullRefreshState,
        indicator = {
            LiveScoresPullRefreshIndicator(
                state = pullRefreshState,
                isRefreshing = scoresState.isManualScoreSyncing,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("scores_pull_to_refresh")
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)
        ) {
            item(key = "ad_scores") { com.example.CrmAdBanner(placement = "scores") }
            // 1. Tactile Sport Pill Selector Bar
            item(key = "scores_sport_tabs", contentType = "sport_tabs") {
                ScoresSportTabBar(
                    selectedCategory = scoresState.sportCategory,
                    onSelectCategory = onSportChange
                )
            }

            // 2. Glass Broadcast Filter & Live Sync Toolbar
            item(key = "scores_toolbar", contentType = "toolbar") {
                ScoresBroadcastToolbar(
                    scoresState = scoresState,
                    liveInSportCount = liveInSportCount,
                    scheduleFilter = scheduleFilter,
                    searchOpen = searchOpen,
                    onSelectAll = {
                        scheduleFilter = ScoreScheduleFilter.ALL
                        onFilterChange(ScoreFilter.ALL)
                    },
                    onSelectLive = {
                        scheduleFilter = ScoreScheduleFilter.ALL
                        onFilterChange(ScoreFilter.LIVE)
                    },
                    onSelectSchedule = { target ->
                        scheduleFilter = target
                        if (scoresState.filter != ScoreFilter.ALL) {
                            onFilterChange(ScoreFilter.ALL)
                        }
                    },
                    onToggleSearch = {
                        if (searchOpen) {
                            onSearchChange("")
                            searchOpen = false
                        } else {
                            searchOpen = true
                        }
                    },
                    onSearchChange = onSearchChange,
                    onRefreshClick = onRefreshClick
                )
            }

            // 3. Competition Groups & Broadcast Match Scoreboards
            if (scoresState.isLoading && scoresState.leagues.isEmpty()) {
                item(key = "scores_loading", contentType = "loading") {
                    MatchSkeletonLoader(variant = MatchSkeletonVariant.LEAGUE_BOARD)
                }
            } else if (filteredLeagues.isEmpty()) {
                item(key = "scores_empty", contentType = "empty") {
                    ScoresEmptyState(
                        isLiveFilter = scoresState.filter == ScoreFilter.LIVE,
                        hasQuery = query.isNotBlank(),
                        hasScheduleFilter = scheduleFilter != ScoreScheduleFilter.ALL,
                        onResetFilters = {
                            if (query.isNotBlank()) onSearchChange("")
                            if (scoresState.filter == ScoreFilter.LIVE) onFilterChange(ScoreFilter.ALL)
                            if (scheduleFilter != ScoreScheduleFilter.ALL) scheduleFilter = ScoreScheduleFilter.ALL
                        }
                    )
                }
            } else {
                filteredLeagues.forEachIndexed { leagueIdx, league ->
                    val leagueKey = "${league.sport}_${league.title}"
                    val isExpanded = collapsedLeagues[leagueKey] != true
                    val liveCountInLeague = league.matches.count { it.isLive }

                    item(
                        key = "league_hdr_$leagueKey",
                        contentType = "league_header"
                    ) {
                        if (leagueIdx > 0) {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                        CompetitionSectionHeaderCard(
                            league = league,
                            liveCount = liveCountInLeague,
                            expanded = isExpanded,
                            onToggleExpand = {
                                collapsedLeagues[leagueKey] = isExpanded
                            }
                        )
                    }

                    if (isExpanded) {
                        itemsIndexed(
                            items = league.matches,
                            key = { matchIdx, match ->
                                "match_${leagueKey}_${match.id.ifBlank { matchIdx.toString() }}_$matchIdx"
                            },
                            contentType = { _, match ->
                                if (match.isLive) "pl_score_live" else "pl_score_static"
                            }
                        ) { _, match ->
                            PremierLeagueBroadcastMatchRow(
                                match = match,
                                sportId = league.sport,
                                isWatched = match.id in watchedMatchIds,
                                onClick = { onMatchClick(match, league.title, league.sport) },
                                onToggleWatch = { onToggleWatchMatch(match, league.title) },
                                leagueTitle = league.title,
                                leagueLogoUrl = league.logoUrl
                            )
                        }
                    }
                }
            }

            item(key = "scores_bottom_pad", contentType = "spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ScoresSportTabBar(
    selectedCategory: SportCategory,
    onSelectCategory: (SportCategory) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SportCategory.entries.forEach { category ->
            val selected = selectedCategory == category
            StadiumFilterPill(
                label = category.labelFa,
                selected = selected,
                onClick = { onSelectCategory(category) },
                icon = sportIcon(category),
                modifier = Modifier.testTag("sport_chip_${category.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun ScoresBroadcastToolbar(
    scoresState: ScoresUiState,
    liveInSportCount: Int,
    scheduleFilter: ScoreScheduleFilter,
    searchOpen: Boolean,
    onSelectAll: () -> Unit,
    onSelectLive: () -> Unit,
    onSelectSchedule: (ScoreScheduleFilter) -> Unit,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onRefreshClick: () -> Unit
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val isDark = LocalIsDarkTheme.current
    val isLiveSelected = scoresState.filter == ScoreFilter.LIVE
    val isAllSelected = scoresState.filter == ScoreFilter.ALL && scheduleFilter == ScoreScheduleFilter.ALL
    val isUpcomingSelected = scoresState.filter == ScoreFilter.ALL && scheduleFilter == ScoreScheduleFilter.UPCOMING
    val isFinishedSelected = scoresState.filter == ScoreFilter.ALL && scheduleFilter == ScoreScheduleFilter.FINISHED

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StadiumGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    ScoreFilterSegmentPill(
                        label = "همه",
                        selected = isAllSelected,
                        onClick = onSelectAll,
                        modifier = Modifier.testTag("score_filter_all")
                    )
                    ScoreFilterSegmentPill(
                        label = if (liveInSportCount > 0) {
                            "زنده (${SportsRepository.toPersianDigits(liveInSportCount)})"
                        } else {
                            "زنده"
                        },
                        selected = isLiveSelected,
                        isLive = true,
                        onClick = onSelectLive,
                        modifier = Modifier.testTag("score_filter_live")
                    )
                    ScoreFilterSegmentPill(
                        label = "پیش‌رو",
                        selected = isUpcomingSelected,
                        onClick = { onSelectSchedule(ScoreScheduleFilter.UPCOMING) },
                        modifier = Modifier.testTag("score_schedule_upcoming")
                    )
                    ScoreFilterSegmentPill(
                        label = "پایان‌یافته",
                        selected = isFinishedSelected,
                        onClick = { onSelectSchedule(ScoreScheduleFilter.FINISHED) },
                        modifier = Modifier.testTag("score_schedule_finished")
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (scoresState.lastUpdatedTime.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onRefreshClick)
                                .testTag("scores_live_polling_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "به‌روزرسانی",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = scoresState.lastUpdatedTime,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = onToggleSearch)
                            .testTag("scores_toggle_search"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (searchOpen || scoresState.searchQuery.isNotEmpty()) {
                                        MaterialTheme.colorScheme.primary
                                    } else if (isDark) {
                                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = if (searchOpen) "بستن جستجو" else "جستجو",
                                tint = if (searchOpen || scoresState.searchQuery.isNotEmpty()) Color.White
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = searchOpen || scoresState.searchQuery.isNotEmpty(),
            enter = expandVertically(tween(if (reducedMotion) 0 else 180)) + fadeIn(tween(if (reducedMotion) 0 else 150)),
            exit = shrinkVertically(tween(if (reducedMotion) 0 else 140)) + fadeOut(tween(if (reducedMotion) 0 else 110))
        ) {
            StadiumSearchField(
                query = scoresState.searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "جستجوی تیم یا رقابت...",
                inputTestTag = "scores_search_input"
            )
        }
    }
}

@Composable
private fun ScoreFilterSegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLive: Boolean = false
) {
    val shape = RoundedCornerShape(12.dp)
    val bgBrush = when {
        selected && isLive -> Brush.horizontalGradient(listOf(LiveCrimson, LiveCrimsonGlow))
        selected -> Brush.horizontalGradient(listOf(BeinVioletDeep, BeinViolet))
        else -> Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .then(
                if (selected) {
                    Modifier.border(0.8.dp, Color.White.copy(alpha = 0.25f), shape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (isLive) {
            LivePulseBeacon(
                color = if (selected) Color.White else LiveCrimson,
                size = 5.dp
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontFeatureSettings = "tnum"
            ),
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun CompetitionSectionHeaderCard(
    league: LeagueGroup,
    liveCount: Int,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotionEnabled()
    val hasLive = liveCount > 0
    val chevronAngleState = animateFloatAsState(
        targetValue = if (expanded) 0f else 180f,
        animationSpec = tween(if (reducedMotion) 0 else 180),
        label = "plLeagueChevron"
    )

    StadiumGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        accentColor = if (hasLive) LiveCrimson else null,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onToggleExpand()
        },
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (hasLive) {
                            Brush.verticalGradient(listOf(LiveCrimson, LiveCrimsonGlow))
                        } else {
                            Brush.verticalGradient(listOf(BeinVioletBright, BroadcastCyan))
                        }
                    )
            )

            LeagueCompetitionBadge(
                leagueTitle = league.title,
                leagueLogoUrl = league.logoUrl,
                sportId = league.sport,
                size = 26.dp,
                borderWidth = 1.2.dp
            )

            Text(
                text = league.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Black
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (hasLive) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = LiveCrimson.copy(alpha = 0.16f),
                    border = BorderStroke(0.8.dp, LiveCrimson.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LivePulseBeacon(size = 4.5.dp)
                        Text(
                            text = SportsRepository.toPersianDigits(liveCount),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 10.5.sp
                            ),
                            color = if (LocalIsDarkTheme.current) Color(0xFFFFC5D0) else LiveCrimson
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
            ) {
                Text(
                    text = SportsRepository.toPersianDigits(league.matches.size),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "بستن لیگ" else "باز کردن لیگ",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = chevronAngleState.value }
            )
        }
    }
}

@Composable
private fun ScoresEmptyState(
    isLiveFilter: Boolean,
    hasQuery: Boolean,
    hasScheduleFilter: Boolean,
    onResetFilters: () -> Unit
) {
    StadiumGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmptyCrestLottie(size = 56.dp)
            Text(
                text = when {
                    hasQuery -> "مسابقه‌ای مطابق با جستجوی شما پیدا نشد."
                    isLiveFilter -> "در این لحظه بازی زنده‌ای در جریان نیست."
                    else -> "مسابقه‌ای با این فیلتر پیدا نشد."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (isLiveFilter || hasQuery || hasScheduleFilter) {
                Button(
                    onClick = onResetFilters,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("scores_empty_reset_button")
                ) {
                    Text(
                        text = if (hasQuery) "پاک کردن جستجو" else "نمایش همهٔ بازی‌ها",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
