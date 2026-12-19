package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.ui.components.BroadcastSectionHeader
import com.example.ui.components.EmptyCrestLottie
import com.example.ui.components.PremierLeagueBroadcastMatchRow
import com.example.ui.components.StadiumGlassCard
import com.example.ui.components.StadiumSearchField
import com.example.ui.components.TeamLogo
import com.example.ui.components.bouncyClickable
import com.example.ui.theme.BeinViolet
import com.example.ui.theme.BeinVioletBright
import com.example.ui.theme.BeinVioletDeep
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SolarGold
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

    val isDark = LocalIsDarkTheme.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("favorites_screen"),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "ad_favorites") { com.example.CrmAdBanner(placement = "favorites") }
        // 1. Followed Teams Rail
        item(key = "followed_teams_section", contentType = "followed_teams_section") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BroadcastSectionHeader(
                    title = "تیم‌های محبوب من",
                    badgeText = if (favoriteTeams.isNotEmpty()) "${SportsRepository.toPersianDigits(favoriteTeams.size)} تیم" else null,
                    accentColors = listOf(SolarGold, BeinVioletBright),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                if (favoriteTeams.isEmpty()) {
                    StadiumGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(22.dp),
                        accentColor = MaterialTheme.colorScheme.primary,
                        contentPadding = PaddingValues(22.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EmptyCrestLottie(size = 56.dp)
                            Text(
                                text = "هنوز باشگاهی دنبال نکرده‌ای! نام هر تیمی که دوست داری را در کادر زیر جستجو و به لیست خود اضافه کن.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.testTag("favorites_followed_rail")
                    ) {
                        items(
                            items = favoriteTeams,
                            key = { "fav_${it.name}" },
                            contentType = { "fav_team_card" }
                        ) { fav ->
                            StadiumGlassCard(
                                modifier = Modifier
                                    .width(142.dp)
                                    .bouncyClickable {
                                        onTeamClick(
                                            TeamInfo(name = fav.name, logoUrl = fav.logoUrl),
                                            fav.leagueTitle,
                                            fav.sport
                                        )
                                    }
                                    .testTag("favorite_team_card_${fav.name}"),
                                shape = RoundedCornerShape(22.dp),
                                accentColor = MaterialTheme.colorScheme.primary
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .background(
                                                Brush.horizontalGradient(listOf(BeinVioletDeep, BeinVioletBright, BroadcastCyan))
                                            )
                                    )
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .align(Alignment.Center)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.radialGradient(
                                                            listOf(
                                                                BeinViolet.copy(alpha = if (isDark) 0.28f else 0.14f),
                                                                Color.Transparent
                                                            )
                                                        )
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                TeamLogo(
                                                    logoUrl = fav.logoUrl,
                                                    teamName = fav.name,
                                                    size = 44.dp,
                                                    highlightBorder = false
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = "حذف تیم محبوب",
                                                tint = SolarGold,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(20.dp)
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
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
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

        // 2. Favorite Teams' Matches Feed
        if (favoriteMatches.isNotEmpty()) {
            item(key = "favorites_team_matches_header", contentType = "section_header") {
                BroadcastSectionHeader(
                    title = "بازی‌های تیم‌های محبوب",
                    badgeText = "${SportsRepository.toPersianDigits(favoriteMatches.size)} مسابقه",
                    accentColors = listOf(BroadcastCyan, BeinVioletBright),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("favorites_team_matches")
                )
            }
            items(
                items = favoriteMatches,
                key = { entry -> "fav_match_${entry.sport}_${entry.match.id.ifBlank { "${entry.match.host.name}_${entry.match.guest.name}" }}" },
                contentType = { entry -> if (entry.match.isLive) "pl_score_live" else "pl_score_static" }
            ) { entry ->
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

        // 3. Universal Team Search & Discovery
        item(key = "team_discovery_section", contentType = "team_discovery") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BroadcastSectionHeader(
                    title = "جستجو و افزودن تیم دلخواه",
                    badgeText = if (teamSearchState.isSearching) "در حال جستجو…" else null,
                    accentColors = listOf(BeinVioletBright, BroadcastCyan),
                    trailing = if (teamSearchState.isSearching) {
                        {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else null
                )

                StadiumSearchField(
                    query = activeQuery,
                    onQueryChange = { updated ->
                        localQuery = updated
                        onTeamSearchQueryChange(updated)
                    },
                    placeholder = "نام هر باشگاه یا تیم ملی (فارسی یا انگلیسی)...",
                    inputTestTag = "favorites_team_search_input"
                )

                if (activeQuery.isBlank()) {
                    if (displayedTeams.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = displayedTeams,
                                key = { "disc_${it.team.name}" },
                                contentType = { "discover_team_chip" }
                            ) { item ->
                                val isFav = WorldTeamDirectory.canonicalKey(item.team.name) in favoriteCanonicalKeys
                                val chipShape = RoundedCornerShape(999.dp)
                                Row(
                                    modifier = Modifier
                                        .clip(chipShape)
                                        .background(
                                            if (isFav) {
                                                Brush.horizontalGradient(listOf(BeinVioletDeep, BeinViolet))
                                            } else {
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                                                    )
                                                )
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (isFav) BeinVioletBright.copy(alpha = 0.65f)
                                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                            chipShape
                                        )
                                        .clickable {
                                            onToggleFavoriteTeam(item.team, item.leagueTitle, item.sport)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("discover_team_${item.team.name}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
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
                                        tint = if (isFav) SolarGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    StadiumGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("favorites_search_results_card"),
                        shape = RoundedCornerShape(20.dp),
                        accentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .background(
                                        Brush.horizontalGradient(listOf(BeinVioletDeep, BeinVioletBright, BroadcastCyan))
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
                                        .padding(horizontal = 14.dp, vertical = 11.dp)
                                        .testTag("discover_team_${item.team.name}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    TeamLogo(
                                        logoUrl = item.team.logoUrl,
                                        teamName = item.team.name,
                                        size = 34.dp,
                                        highlightBorder = isFav
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.team.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.leagueTitle.isNotBlank()) {
                                            Text(
                                                text = item.leagueTitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isFav) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(
                                            0.8.dp,
                                            if (isFav) BeinVioletBright
                                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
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
                                                tint = if (isFav) SolarGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (isFav) "محبوب" else "افزودن",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isFav) Color.White else MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                                if (idx < minOf(displayedTeams.size, 10) - 1) {
                                    HorizontalDivider(
                                        thickness = 0.7.dp,
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }

                            val trimmed = activeQuery.trim()
                            val alreadyFavorite = WorldTeamDirectory.canonicalKey(trimmed) in favoriteCanonicalKeys
                            if (trimmed.length >= 2 && !hasExactSearchMatch && !alreadyFavorite) {
                                if (displayedTeams.isNotEmpty()) {
                                    HorizontalDivider(
                                        thickness = 0.7.dp,
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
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
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Brush.horizontalGradient(listOf(BeinVioletDeep, BeinViolet))),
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
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (teamSearchState.isSearching) "در حال جستجوی نتایج بیشتر…" else "دنبال‌کردن مستقیم حتی خارج از بازی‌های امروز",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Watched Matches Alerts
        if (watchedMatches.isNotEmpty()) {
            item(key = "favorites_watched_section", contentType = "watched_matches") {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("favorites_watched_matches"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BroadcastSectionHeader(
                        title = "هشدارهای فعال مسابقات",
                        badgeText = "${SportsRepository.toPersianDigits(watchedMatches.size)} بازی",
                        accentColors = listOf(BroadcastCyan, BeinVioletBright)
                    )
                    StadiumGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        accentColor = MaterialTheme.colorScheme.secondary
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            watchedMatches.forEachIndexed { idx, watched ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${watched.hostName} ـ ${watched.guestName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = watched.leagueTitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { onUnwatchMatch(watched.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.NotificationsOff,
                                            contentDescription = stringResource(R.string.cd_unwatch_match),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (idx < watchedMatches.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 0.8.dp,
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Smart Notification Control Hub
        item(key = "favorites_notification_prefs", contentType = "notification_prefs") {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .testTag("favorites_notifications_panel"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NotificationControlHubCard(
                    notificationSettings = notificationSettings,
                    onUpdateNotificationSettings = onUpdateNotificationSettings,
                    onSendTestNotification = onSendTestNotification
                )
            }
        }

        item(key = "favorites_bottom_pad", contentType = "spacer") {
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun NotificationControlHubCard(
    notificationSettings: NotificationSettings,
    onUpdateNotificationSettings: (NotificationSettings) -> Unit,
    onSendTestNotification: () -> Unit
) {
    StadiumGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        accentColor = MaterialTheme.colorScheme.primary,
        elevated = true
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(
                        Brush.horizontalGradient(listOf(BeinVioletDeep, BeinVioletBright, BroadcastCyan))
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                    .padding(horizontal = 14.dp, vertical = 13.dp),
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
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(BeinVioletDeep, BeinViolet))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "تنظیمات اعلان و یادآور",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "کنترل زندهٔ هشدارهای مسابقه و گل‌ها",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (notificationSettings.enabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = if (notificationSettings.enabled) "فعال" else "خاموش",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        fontWeight = FontWeight.Black,
                        color = if (notificationSettings.enabled) Color.White
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    )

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
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                0 to "لحظهٔ شروع",
                                5 to "۵ دقیقه قبل",
                                15 to "۱۵ دقیقه قبل"
                            ).forEach { (minutes, label) ->
                                val selected = notificationSettings.kickoffLeadMinutes == minutes
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (selected) {
                                                Brush.horizontalGradient(listOf(BeinVioletDeep, BeinViolet))
                                            } else {
                                                Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                            }
                                        )
                                        .clickable {
                                            onUpdateNotificationSettings(
                                                notificationSettings.copy(kickoffLeadMinutes = minutes)
                                            )
                                        }
                                        .padding(vertical = 9.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    )

                    BroadcastSettingsToggleRow(
                        title = "تغییر نتیجه و گل‌های زنده",
                        subtitle = "اعلان فوری هنگام ثبت گل یا پایان بازی",
                        checked = notificationSettings.notifyOnScoreChange,
                        onCheckedChange = {
                            onUpdateNotificationSettings(notificationSettings.copy(notifyOnScoreChange = it))
                        }
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.horizontalGradient(listOf(BeinVioletDeep, BeinViolet)))
                            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
                            .clickable(onClick = onSendTestNotification),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = BroadcastCyan,
                                modifier = Modifier.size(18.dp)
                            )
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
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = if (switchTag != null) Modifier.testTag(switchTag) else Modifier
        )
    }
}
