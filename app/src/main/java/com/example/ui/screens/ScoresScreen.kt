package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.ui.components.LivePulseIndicator
import com.example.ui.components.LiveScoresPullRefreshIndicator
import com.example.ui.components.MatchSkeletonLoader
import com.example.ui.components.MatchSkeletonVariant
import com.example.ui.components.PlCyanAccent
import com.example.ui.components.PlPlum
import com.example.ui.components.PremierLeagueBroadcastMatchRow
import com.example.ui.components.rememberReducedMotionEnabled
import com.example.ui.theme.LiveCrimson
import com.example.ui.viewmodel.ScoresUiState

private enum class ScoreScheduleFilter(val labelFa: String) {
    ALL("همه"),
    UPCOMING("پیش‌رو"),
    FINISHED("پایان‌یافته")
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
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // 1. Minimalist sport tabs bar
            item(key = "scores_sport_tabs", contentType = "sport_tabs") {
                ScoresSportTabBar(
                    selectedCategory = scoresState.sportCategory,
                    onSelectCategory = onSportChange
                )
            }

            // 2. Clean single-row broadcast filter & search toolbar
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

            // 3. Premier League 2026 broadcast scoreboard leagues (fully virtualized)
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
                    val hasLiveInLeague = league.matches.any { it.isLive }

                    item(
                        key = "league_hdr_$leagueKey",
                        contentType = "league_header"
                    ) {
                        if (leagueIdx > 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        PremierLeagueSectionHeader(
                            league = league,
                            hasLive = hasLiveInLeague,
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
    val reducedMotion = rememberReducedMotionEnabled()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SportCategory.entries.forEach { category ->
                val selected = selectedCategory == category
                val textColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    animationSpec = tween(if (reducedMotion) 0 else 150),
                    label = "sportTabTextColor"
                )
                val underlineWidth by animateDpAsState(
                    targetValue = if (selected) 24.dp else 0.dp,
                    animationSpec = tween(if (reducedMotion) 0 else 160),
                    label = "sportTabUnderlineWidth"
                )

                Column(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onSelectCategory(category) }
                        .padding(top = 8.dp, bottom = 5.dp)
                        .testTag("sport_chip_${category.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = category.labelFa,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .width(underlineWidth)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(PlCyanAccent)
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        )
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
    val isLiveSelected = scoresState.filter == ScoreFilter.LIVE
    val isAllSelected = scoresState.filter == ScoreFilter.ALL && scheduleFilter == ScoreScheduleFilter.ALL
    val isUpcomingSelected = scoresState.filter == ScoreFilter.ALL && scheduleFilter == ScoreScheduleFilter.UPCOMING
    val isFinishedSelected = scoresState.filter == ScoreFilter.ALL && scheduleFilter == ScoreScheduleFilter.FINISHED

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BroadcastFilterPill(
                    label = "همه",
                    selected = isAllSelected,
                    onClick = onSelectAll,
                    modifier = Modifier.testTag("score_filter_all")
                )
                BroadcastFilterPill(
                    label = if (liveInSportCount > 0) {
                        "زنده (${SportsRepository.toPersianDigits(liveInSportCount)})"
                    } else {
                        "زنده"
                    },
                    selected = isLiveSelected,
                    showLiveDot = true,
                    onClick = onSelectLive,
                    modifier = Modifier.testTag("score_filter_live")
                )
                BroadcastFilterPill(
                    label = "پیش‌رو",
                    selected = isUpcomingSelected,
                    onClick = { onSelectSchedule(ScoreScheduleFilter.UPCOMING) },
                    modifier = Modifier.testTag("score_schedule_upcoming")
                )
                BroadcastFilterPill(
                    label = "پایان‌یافته",
                    selected = isFinishedSelected,
                    onClick = { onSelectSchedule(ScoreScheduleFilter.FINISHED) },
                    modifier = Modifier.testTag("score_schedule_finished")
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (scoresState.lastUpdatedTime.isNotBlank()) {
                    Text(
                        text = scoresState.lastUpdatedTime,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onRefreshClick)
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("scores_live_polling_badge")
                    )
                }

                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier
                        .size(36.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("scores_toggle_search")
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
        }

        AnimatedVisibility(
            visible = searchOpen || scoresState.searchQuery.isNotEmpty(),
            enter = expandVertically(tween(if (reducedMotion) 0 else 160)) + fadeIn(tween(if (reducedMotion) 0 else 140)),
            exit = shrinkVertically(tween(if (reducedMotion) 0 else 130)) + fadeOut(tween(if (reducedMotion) 0 else 110))
        ) {
            OutlinedTextField(
                value = scoresState.searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = {
                    Text(
                        text = "جستجوی تیم یا لیگ…",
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
                trailingIcon = if (scoresState.searchQuery.isNotEmpty()) {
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
                    focusedBorderColor = PlPlum,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .testTag("scores_search_input")
            )
        }
    }
}

@Composable
private fun BroadcastFilterPill(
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
        label = "broadcastFilterBg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
        animationSpec = tween(if (reducedMotion) 0 else 140),
        label = "broadcastFilterText"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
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

/**
 * Clean, no-background-box league section header matching the app's strict visual rules
 * with a sleek Premier League broadcast accent tick.
 */
@Composable
private fun PremierLeagueSectionHeader(
    league: LeagueGroup,
    hasLive: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotionEnabled()
    val chevronAngleState = animateFloatAsState(
        targetValue = if (expanded) 0f else 180f,
        animationSpec = tween(if (reducedMotion) 0 else 150),
        label = "plLeagueChevron"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggleExpand()
            }
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(if (hasLive) LiveCrimson else PlCyanAccent)
        )

        LeagueCompetitionBadge(
            leagueTitle = league.title,
            leagueLogoUrl = league.logoUrl,
            sportId = league.sport,
            size = 22.dp,
            borderWidth = 1.2.dp
        )

        Text(
            text = league.title,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = SportsRepository.toPersianDigits(league.matches.size),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
        )

        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = if (expanded) "بستن لیگ" else "باز کردن لیگ",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { rotationZ = chevronAngleState.value }
        )
    }
}

@Composable
private fun ScoresEmptyState(
    isLiveFilter: Boolean,
    hasQuery: Boolean,
    hasScheduleFilter: Boolean,
    onResetFilters: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            EmptyCrestLottie(size = 54.dp)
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
                TextButton(
                    onClick = onResetFilters,
                    modifier = Modifier.testTag("scores_empty_reset_button")
                ) {
                    Text(
                        text = if (hasQuery) "پاک کردن جستجو" else "نمایش همهٔ بازی‌ها",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
