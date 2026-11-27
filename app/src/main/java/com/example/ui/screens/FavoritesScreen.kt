package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.FavoriteTeam
import com.example.data.model.LeagueGroup
import com.example.data.model.MatchEntry
import com.example.data.model.MatchSummary
import com.example.data.model.NotificationSettings
import com.example.data.model.TeamInfo
import com.example.data.model.TeamSearchResult
import com.example.data.model.WatchedMatch
import com.example.data.model.WorldTeamDirectory
import com.example.data.network.SportsRepository
import com.example.ui.components.EmptyCrestLottie
import com.example.ui.components.PlBroadcastBrightPurple
import com.example.ui.components.PlBroadcastDarkPurple
import com.example.ui.components.PlBroadcastDeepPlum
import com.example.ui.components.PlCyanAccent
import com.example.ui.components.PremierLeagueBroadcastMatchRow
import com.example.ui.components.PremierLeagueClubHeaderBand
import com.example.ui.components.PremierLeagueSectionTick
import com.example.ui.components.TeamLogo
import com.example.ui.components.bouncyClickable
import com.example.ui.viewmodel.TeamSearchUiState

@Composable
fun FavoritesScreen(
    favoriteTeams: List<FavoriteTeam>,
    leagues: List<LeagueGroup>,
    watchedMatches: List<WatchedMatch>,
    notificationSettings: NotificationSettings,
    onToggleFavoriteTeam: (TeamInfo, String, Int) -> Unit,
    onTeamClick: (TeamInfo, String, Int) -> Unit,
    onMatchClick: (MatchSummary, String, Int) -> Unit,
    onToggleWatchMatch: (MatchSummary, String) -> Unit,
    onUnwatchMatch: (String) -> Unit,
    onUpdateNotificationSettings: (NotificationSettings) -> Unit,
    onSendTestNotification: () -> Unit,
    modifier: Modifier = Modifier,
    teamSearchState: TeamSearchUiState = TeamSearchUiState(),
    onTeamSearchQueryChange: (String) -> Unit = {}
) {
    var localQuery by rememberSaveable { mutableStateOf(teamSearchState.query) }
    val activeQuery = if (teamSearchState.query.isNotEmpty() || localQuery.isEmpty()) {
        teamSearchState.query.ifEmpty { localQuery }
    } else {
        localQuery
    }

    val favoriteCanonicalKeys = remember(favoriteTeams) {
        favoriteTeams.map { WorldTeamDirectory.canonicalKey(it.name) }.toSet()
    }
    val watchedIds = remember(watchedMatches) {
        watchedMatches.map { it.id }.toSet()
    }

    val activeLeagueTeams = remember(leagues) {
        val seen = linkedMapOf<String, TeamSearchResult>()
        leagues.forEach { league ->
            league.matches.forEach { match ->
                listOf(match.host, match.guest).forEach { team ->
                    val key = WorldTeamDirectory.canonicalKey(team.name)
                    if (key.isNotBlank() && !seen.containsKey(key)) {
                        seen[key] = TeamSearchResult(team, league.title, league.sport)
                    }
                }
            }
        }
        WorldTeamDirectory.featuredPopularTeams(limit = 14).forEach { popular ->
            val key = WorldTeamDirectory.canonicalKey(popular.team.name)
            if (key.isNotBlank() && !seen.containsKey(key)) {
                seen[key] = popular
            }
        }
        seen.values.take(22)
    }

    val displayedTeams = remember(activeQuery, teamSearchState.results, activeLeagueTeams) {
        val cleanQ = activeQuery.trim()
        if (cleanQ.isBlank()) {
            activeLeagueTeams
        } else if (teamSearchState.results.isNotEmpty()) {
            teamSearchState.results
        } else {
            val normQ = WorldTeamDirectory.normalize(cleanQ)
            val combined = linkedMapOf<String, TeamSearchResult>()
            activeLeagueTeams.filter {
                val n = WorldTeamDirectory.normalize(it.team.name)
                val l = WorldTeamDirectory.normalize(it.leagueTitle)
                n.contains(normQ) || l.contains(normQ) || WorldTeamDirectory.areTeamNamesEquivalent(it.team.name, cleanQ)
            }.forEach { item ->
                combined[WorldTeamDirectory.canonicalKey(item.team.name)] = item
            }
            WorldTeamDirectory.search(cleanQ, limit = 18).forEach { item ->
                val key = WorldTeamDirectory.canonicalKey(item.team.name)
                if (!combined.containsKey(key)) combined[key] = item
            }
            combined.values.toList()
        }
    }

    val hasExactSearchMatch = remember(activeQuery, displayedTeams) {
        val cleanQ = activeQuery.trim()
        val queryKey = WorldTeamDirectory.canonicalKey(cleanQ)
        queryKey.isNotEmpty() && displayedTeams.any {
            WorldTeamDirectory.canonicalKey(it.team.name) == queryKey
        }
    }

    val favoriteMatches = remember(leagues, favoriteCanonicalKeys) {
        if (favoriteCanonicalKeys.isEmpty()) {
            emptyList()
        } else {
            leagues.flatMap { league ->
                league.matches.filter { m ->
                    WorldTeamDirectory.canonicalKey(m.host.name) in favoriteCanonicalKeys ||
                        WorldTeamDirectory.canonicalKey(m.guest.name) in favoriteCanonicalKeys
                }.map { m ->
                    MatchEntry(
                        match = m,
                        leagueTitle = league.title,
                        sport = league.sport,
                        leagueLogoUrl = league.logoUrl
                    )
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("favorites_screen"),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Followed Teams Rail
        item(key = "followed_teams_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FavoritesSectionHeader(
                    title = "تیم‌های محبوب من",
                    badgeText = if (favoriteTeams.isNotEmpty()) "${SportsRepository.toPersianDigits(favoriteTeams.size)} تیم" else null,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                if (favoriteTeams.isEmpty()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(18.dp),
                        color = PlBroadcastDeepPlum,
                        shadowElevation = 3.dp,
                        border = BorderStroke(1.dp, PlBroadcastBrightPurple.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EmptyCrestLottie(size = 54.dp)
                            Text(
                                text = "هنوز باشگاهی دنبال نکرده‌ای! نام هر تیمی که دوست داری را در کادر زیر جستجو و اضافه کن.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.82f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.testTag("favorites_followed_rail")
                    ) {
                        items(favoriteTeams, key = { "fav_${it.name}" }) { fav ->
                            Surface(
                                modifier = Modifier
                                    .width(134.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .bouncyClickable {
                                        onTeamClick(
                                            TeamInfo(name = fav.name, logoUrl = fav.logoUrl),
                                            fav.leagueTitle,
                                            fav.sport
                                        )
                                    }
                                    .testTag("favorite_team_card_${fav.name}"),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 3.dp,
                                border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    PremierLeagueClubHeaderBand(
                                        teamName = fav.name,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                    )
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            TeamLogo(
                                                logoUrl = fav.logoUrl,
                                                teamName = fav.name,
                                                size = 42.dp,
                                                highlightBorder = false,
                                                modifier = Modifier.align(Alignment.Center)
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = "حذف تیم محبوب",
                                                tint = PlCyanAccent,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(18.dp)
                                                    .clickable {
                                                        onToggleFavoriteTeam(
                                                            TeamInfo(name = fav.name, logoUrl = fav.logoUrl),
                                                            fav.leagueTitle,
                                                            fav.sport
                                                        )
                                                    }
                                                    .testTag("remove_fav_team_${fav.name}")
                                            )
                                        }
                                        Text(
                                            text = fav.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (fav.leagueTitle.isNotBlank()) {
                                            Text(
                                                text = fav.leagueTitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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

        // 2. Favorite Teams' Matches Feed using Premier League 2026 Broadcast Scoreboards
        if (favoriteMatches.isNotEmpty()) {
            item(key = "favorites_team_matches") {
                Column(
                    modifier = Modifier.testTag("favorites_team_matches"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FavoritesSectionHeader(
                        title = "بازی‌های تیم‌های محبوب",
                        badgeText = "${SportsRepository.toPersianDigits(favoriteMatches.size)} مسابقه",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    favoriteMatches.forEach { entry ->
                        val match = entry.match
                        PremierLeagueBroadcastMatchRow(
                            match = match,
                            sportId = entry.sport,
                            isWatched = match.id in watchedIds,
                            onClick = { onMatchClick(match, entry.leagueTitle, entry.sport) },
                            onToggleWatch = { onToggleWatchMatch(match, entry.leagueTitle) },
                            leagueTitle = entry.leagueTitle,
                            leagueLogoUrl = entry.leagueLogoUrl
                        )
                    }
                }
            }
        }

        // 3. Universal Team Search & Discovery (NOT limited to today's games)
        item(key = "team_discovery_section") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FavoritesSectionHeader(
                    title = "جستجو و افزودن هر تیم دلخواه",
                    badgeText = if (teamSearchState.isSearching) "در حال جستجو…" else null
                )

                OutlinedTextField(
                    value = activeQuery,
                    onValueChange = { updated ->
                        localQuery = updated
                        onTeamSearchQueryChange(updated)
                    },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "نام هر باشگاه یا تیم ملی (فارسی یا انگلیسی)…",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.58f)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = PlCyanAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (teamSearchState.isSearching) {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .size(16.dp),
                                    color = PlBroadcastBrightPurple,
                                    strokeWidth = 2.dp
                                )
                            }
                            if (activeQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        localQuery = ""
                                        onTeamSearchQueryChange("")
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "پاک کردن",
                                        tint = Color.White.copy(alpha = 0.80f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = PlCyanAccent,
                        focusedBorderColor = PlBroadcastBrightPurple,
                        unfocusedBorderColor = PlBroadcastBrightPurple.copy(alpha = 0.45f),
                        focusedContainerColor = PlBroadcastDeepPlum,
                        unfocusedContainerColor = PlBroadcastDeepPlum.copy(alpha = 0.92f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("favorites_team_search_input")
                )

                if (activeQuery.isBlank()) {
                    if (displayedTeams.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(displayedTeams, key = { "disc_${it.team.name}" }) { item ->
                                val isFav = WorldTeamDirectory.canonicalKey(item.team.name) in favoriteCanonicalKeys
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = if (isFav) PlBroadcastDarkPurple
                                    else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                    shadowElevation = if (isFav) 3.dp else 1.dp,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isFav) PlBroadcastBrightPurple
                                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable {
                                            onToggleFavoriteTeam(item.team, item.leagueTitle, item.sport)
                                        }
                                        .testTag("discover_team_${item.team.name}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TeamLogo(logoUrl = item.team.logoUrl, teamName = item.team.name, size = 24.dp)
                                        Text(
                                            text = item.team.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isFav) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                        Icon(
                                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                            contentDescription = null,
                                            tint = if (isFav) PlCyanAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Premier League Broadcast Global Team Search Results List
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("favorites_search_results_card"),
                        shape = RoundedCornerShape(16.dp),
                        color = PlBroadcastDeepPlum,
                        border = BorderStroke(1.dp, PlBroadcastBrightPurple.copy(alpha = 0.45f)),
                        shadowElevation = 4.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Top Premier League gradient stripe
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(PlBroadcastBrightPurple, PlCyanAccent, PlBroadcastBrightPurple)
                                        )
                                    )
                            )

                            displayedTeams.take(10).forEachIndexed { idx, item ->
                                val isFav = WorldTeamDirectory.canonicalKey(item.team.name) in favoriteCanonicalKeys
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onToggleFavoriteTeam(item.team, item.leagueTitle, item.sport)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("discover_team_${item.team.name}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    TeamLogo(
                                        logoUrl = item.team.logoUrl,
                                        teamName = item.team.name,
                                        size = 32.dp,
                                        highlightBorder = isFav
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.team.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.leagueTitle.isNotBlank()) {
                                            Text(
                                                text = item.leagueTitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.65f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = if (isFav) PlBroadcastBrightPurple else PlBroadcastDarkPurple,
                                        border = BorderStroke(
                                            0.8.dp,
                                            if (isFav) PlCyanAccent else PlBroadcastBrightPurple.copy(alpha = 0.55f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                                contentDescription = null,
                                                tint = if (isFav) PlCyanAccent else Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (isFav) "محبوب" else "افزودن",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                                if (idx < minOf(displayedTeams.size, 10) - 1) {
                                    HorizontalDivider(
                                        thickness = 0.7.dp,
                                        color = Color.White.copy(alpha = 0.10f),
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }

                            // Allow adding ANY custom team name directly if not an exact match
                            val trimmed = activeQuery.trim()
                            val alreadyFavorite = WorldTeamDirectory.canonicalKey(trimmed) in favoriteCanonicalKeys
                            if (trimmed.length >= 2 && !hasExactSearchMatch && !alreadyFavorite) {
                                if (displayedTeams.isNotEmpty()) {
                                    HorizontalDivider(
                                        thickness = 0.7.dp,
                                        color = Color.White.copy(alpha = 0.12f)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(PlBroadcastDarkPurple.copy(alpha = 0.75f))
                                        .clickable {
                                            onToggleFavoriteTeam(
                                                TeamInfo(name = trimmed, logoUrl = ""),
                                                "تیم منتخب",
                                                1
                                            )
                                            localQuery = ""
                                            onTeamSearchQueryChange("")
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                        .testTag("favorites_add_custom_team_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(PlBroadcastBrightPurple),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "افزودن «$trimmed» به تیم‌های محبوب",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = if (teamSearchState.isSearching) "در حال جستجوی نتایج بیشتر…" else "دنبال‌کردن مستقیم حتی خارج از بازی‌های امروز",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PlCyanAccent.copy(alpha = 0.88f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Watched Matches Alerts (Premier League Broadcast Card)
        if (watchedMatches.isNotEmpty()) {
            item(key = "favorites_watched_section") {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("favorites_watched_matches"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FavoritesSectionHeader(
                        title = "هشدارهای فعال مسابقات",
                        badgeText = "${SportsRepository.toPersianDigits(watchedMatches.size)} بازی"
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = PlBroadcastDeepPlum,
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, PlBroadcastBrightPurple.copy(alpha = 0.45f))
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(PlBroadcastBrightPurple, PlCyanAccent)
                                        )
                                    )
                            )
                            watchedMatches.forEachIndexed { idx, watched ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${watched.hostName} ـ ${watched.guestName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = watched.leagueTitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.68f)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onUnwatchMatch(watched.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.NotificationsOff,
                                            contentDescription = stringResource(R.string.cd_unwatch_match),
                                            tint = Color.White.copy(alpha = 0.80f)
                                        )
                                    }
                                }
                                if (idx < watchedMatches.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 0.8.dp,
                                        color = Color.White.copy(alpha = 0.12f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Smart Notification Settings Panel — Premier League Broadcast Graphic Identity
        item(key = "favorites_notification_prefs") {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .testTag("favorites_notifications_panel"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PremierLeagueBroadcastSettingsCard(
                    notificationSettings = notificationSettings,
                    onUpdateNotificationSettings = onUpdateNotificationSettings,
                    onSendTestNotification = onSendTestNotification
                )
            }
        }

        item(key = "favorites_bottom_pad") {
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun PremierLeagueBroadcastSettingsCard(
    notificationSettings: NotificationSettings,
    onUpdateNotificationSettings: (NotificationSettings) -> Unit,
    onSendTestNotification: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = PlBroadcastDeepPlum,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, PlBroadcastBrightPurple.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Premier League 2026 signature neon stripe
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(PlBroadcastBrightPurple, PlCyanAccent, PlBroadcastBrightPurple)
                        )
                    )
            )

            // Premier League Dark Purple Broadcast Header Banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(PlBroadcastDarkPurple, Color(0xFF4D106B), PlBroadcastDarkPurple)
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PlBroadcastBrightPurple.copy(alpha = 0.30f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = PlCyanAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "تنظیمات اعلان و یادآور",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Text(
                            text = "کنترل زندهٔ هشدارهای مسابقه و گل‌ها",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.74f)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (notificationSettings.enabled) PlBroadcastBrightPurple else Color.White.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (notificationSettings.enabled) "ON AIR" else "OFF",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp
                        ),
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Master Switch Row
                BroadcastSettingsToggleRow(
                    title = "فعال‌سازی هشدارهای ورزشی",
                    subtitle = "دریافت یادآور شروع بازی و اعلان گل‌ها",
                    checked = notificationSettings.enabled,
                    onCheckedChange = {
                        onUpdateNotificationSettings(notificationSettings.copy(enabled = it))
                    },
                    switchTag = "fav_notifications_master_switch"
                )

                if (notificationSettings.enabled) {
                    HorizontalDivider(thickness = 0.8.dp, color = Color.White.copy(alpha = 0.12f))

                    BroadcastSettingsToggleRow(
                        title = "یادآور پیش از سوت آغاز",
                        subtitle = "اعلان هوشمند پیش از شروع مسابقه",
                        checked = notificationSettings.notifyOnKickoff,
                        onCheckedChange = {
                            onUpdateNotificationSettings(notificationSettings.copy(notifyOnKickoff = it))
                        }
                    )

                    if (notificationSettings.notifyOnKickoff) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.28f))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                0 to "لحظهٔ شروع",
                                5 to "۵ دقیقه قبل",
                                15 to "۱۵ دقیقه قبل"
                            ).forEach { (minutes, label) ->
                                val selected = notificationSettings.kickoffLeadMinutes == minutes
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (selected) PlBroadcastBrightPurple else Color.Transparent,
                                    border = if (selected) BorderStroke(0.8.dp, PlCyanAccent.copy(alpha = 0.65f)) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable {
                                            onUpdateNotificationSettings(
                                                notificationSettings.copy(kickoffLeadMinutes = minutes)
                                            )
                                        }
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Black else FontWeight.Medium,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.8.dp, color = Color.White.copy(alpha = 0.10f))

                    BroadcastSettingsToggleRow(
                        title = "اعلان تغییر نتیجه و گل زنده",
                        subtitle = "اطلاع‌رسانی لحظه‌ای هنگام ثبت گل یا پایان بازی",
                        checked = notificationSettings.notifyOnScoreChange,
                        onCheckedChange = {
                            onUpdateNotificationSettings(notificationSettings.copy(notifyOnScoreChange = it))
                        }
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    // Premier League Broadcast Test Notification CTA
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, PlBroadcastBrightPurple.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(PlBroadcastDarkPurple, Color(0xFF5A1682), PlBroadcastDarkPurple)
                                )
                            )
                            .clickable(onClick = onSendTestNotification)
                            .testTag("fav_test_notification_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = PlCyanAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "ارسال اعلان آزمایشی",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BroadcastSettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (checked) PlCyanAccent else Color.White.copy(alpha = 0.22f))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.68f)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PlBroadcastBrightPurple,
                uncheckedThumbColor = Color.White.copy(alpha = 0.72f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.16f),
                uncheckedBorderColor = Color.White.copy(alpha = 0.28f)
            ),
            modifier = if (switchTag != null) Modifier.testTag(switchTag) else Modifier
        )
    }
}

@Composable
private fun FavoritesSectionHeader(
    title: String,
    badgeText: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PremierLeagueSectionTick()
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        if (!badgeText.isNullOrBlank()) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
