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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FavoriteTeam
import com.example.data.model.LeagueGroup
import com.example.data.model.MatchEntry
import com.example.data.model.MatchSummary
import com.example.data.model.NotificationSettings
import com.example.data.model.TeamInfo
import com.example.data.model.WatchedMatch
import com.example.data.network.SportsRepository
import com.example.ui.components.EmptyCrestLottie
import com.example.ui.components.PlCyanAccent
import com.example.ui.components.PlPlum
import com.example.ui.components.PremierLeagueBroadcastMatchRow
import com.example.ui.components.PremierLeagueClubHeaderBand
import com.example.ui.components.PremierLeagueSectionTick
import com.example.ui.components.TeamLogo
import com.example.ui.components.bouncyClickable
import com.example.ui.theme.LiveCrimson

private data class DiscoverableTeam(
    val team: TeamInfo,
    val leagueTitle: String,
    val sport: Int
)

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
    modifier: Modifier = Modifier
) {
    var teamQuery by rememberSaveable { mutableStateOf("") }
    val favoriteNames = remember(favoriteTeams) {
        favoriteTeams.map { it.name.lowercase() }.toSet()
    }
    val watchedIds = remember(watchedMatches) {
        watchedMatches.map { it.id }.toSet()
    }

    val discoverableTeams = remember(leagues, teamQuery) {
        val seen = linkedMapOf<String, DiscoverableTeam>()
        leagues.forEach { league ->
            league.matches.forEach { match ->
                listOf(match.host, match.guest).forEach { team ->
                    val key = team.name.trim().lowercase()
                    if (key.isNotBlank() && !seen.containsKey(key)) {
                        seen[key] = DiscoverableTeam(team, league.title, league.sport)
                    }
                }
            }
        }
        val cleanQ = teamQuery.trim()
        seen.values
            .filter { cleanQ.isBlank() || it.team.name.contains(cleanQ, ignoreCase = true) || it.leagueTitle.contains(cleanQ, ignoreCase = true) }
            .take(18)
    }

    val favoriteMatches = remember(leagues, favoriteNames) {
        if (favoriteNames.isEmpty()) {
            emptyList()
        } else {
            leagues.flatMap { league ->
                league.matches.filter { m ->
                    favoriteNames.any { fav ->
                        m.host.name.equals(fav, ignoreCase = true) ||
                            m.guest.name.equals(fav, ignoreCase = true)
                    }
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
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        shadowElevation = 3.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.62f))
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EmptyCrestLottie(size = 56.dp)
                            Text(
                                text = "هنوز باشگاهی دنبال نکرده‌ای! از لیست زیر تیم محبوبت را انتخاب کن.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    // Authentic Premier League 2026 team-kit chevron banner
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

        // 3. Team Discovery Picker
        item(key = "team_discovery_section") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FavoritesSectionHeader(title = "افزودن باشگاه از لیگ‌های امروز")

                OutlinedTextField(
                    value = teamQuery,
                    onValueChange = { teamQuery = it },
                    singleLine = true,
                    placeholder = { Text("جستجوی نام باشگاه یا لیگ…", style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = if (teamQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { teamQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "پاک کردن", modifier = Modifier.size(16.dp))
                            }
                        }
                    } else null,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.62f),
                        focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("favorites_team_search_input")
                )

                if (discoverableTeams.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(discoverableTeams, key = { "disc_${it.team.name}" }) { item ->
                            val isFav = item.team.name.lowercase() in favoriteNames
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = if (isFav) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                                else MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                shadowElevation = if (isFav) 3.dp else 1.dp,
                                border = BorderStroke(
                                    1.dp,
                                    if (isFav) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.62f)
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
                                        color = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = if (isFav) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                        contentDescription = null,
                                        tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Watched Matches Alerts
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
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                        shadowElevation = 4.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.62f))
                    ) {
                        Column {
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
                                            fontWeight = FontWeight.Bold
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
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Smart Notification Preferences Panel
        item(key = "favorites_notification_prefs") {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .testTag("favorites_notifications_panel"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FavoritesSectionHeader(title = "تنظیمات اعلان و یادآور")

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.62f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("فعال‌سازی هشدارهای ورزشی", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "دریافت یادآور شروع بازی و اعلان گل‌ها",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = notificationSettings.enabled,
                                onCheckedChange = {
                                    onUpdateNotificationSettings(notificationSettings.copy(enabled = it))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("fav_notifications_master_switch")
                            )
                        }

                        if (notificationSettings.enabled) {
                            HorizontalDivider(thickness = 0.8.dp, color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("یادآور پیش از سوت آغاز", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = notificationSettings.notifyOnKickoff,
                                    onCheckedChange = {
                                        onUpdateNotificationSettings(notificationSettings.copy(notifyOnKickoff = it))
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }

                            if (notificationSettings.notifyOnKickoff) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        0 to "لحظهٔ شروع",
                                        5 to "۵ دقیقه قبل",
                                        15 to "۱۵ دقیقه قبل"
                                    ).forEach { (minutes, label) ->
                                        FilterChip(
                                            selected = notificationSettings.kickoffLeadMinutes == minutes,
                                            onClick = {
                                                onUpdateNotificationSettings(
                                                    notificationSettings.copy(kickoffLeadMinutes = minutes)
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.primary
                                            ),
                                            label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("اعلان تغییر نتیجه و گل زنده", style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = notificationSettings.notifyOnScoreChange,
                                    onCheckedChange = {
                                        onUpdateNotificationSettings(notificationSettings.copy(notifyOnScoreChange = it))
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                        checkedTrackColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }

                            OutlinedButton(
                                onClick = onSendTestNotification,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("fav_test_notification_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("ارسال اعلان آزمایشی", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        item(key = "favorites_bottom_pad") {
            Spacer(modifier = Modifier.height(14.dp))
        }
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
