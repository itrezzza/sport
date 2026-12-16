package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.MatchHighlightItem
import com.example.data.network.SportsRepository
import com.example.ui.components.BroadcastPlayerController
import com.example.ui.components.BroadcastPlayerStage
import com.example.ui.components.BroadcastSectionHeader
import com.example.ui.components.EmptyCrestLottie
import com.example.ui.components.LiveScoresPullRefreshIndicator
import com.example.ui.components.StadiumGlassCard
import com.example.ui.components.StadiumSearchField
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.bouncyClickable
import com.example.ui.components.rememberBroadcastShimmerBrush
import com.example.ui.theme.BeinViolet
import com.example.ui.theme.BeinVioletBright
import com.example.ui.theme.BeinVioletDeep
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MidnightBg
import com.example.ui.viewmodel.BroadcastUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HighlightsScreen(
    broadcastState: BroadcastUiState,
    onHighlightClick: (MatchHighlightItem) -> Unit,
    onToggleFullscreen: (Boolean) -> Unit,
    onClosePlayer: () -> Unit,
    onPlayerError: (String) -> Unit,
    onRefreshHighlights: () -> Unit,
    modifier: Modifier = Modifier,
    playerController: BroadcastPlayerController? = null
) {
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val trimmedQuery = searchQuery.trim()

    val filteredHighlights = remember(broadcastState.highlights, trimmedQuery) {
        if (trimmedQuery.isBlank()) {
            broadcastState.highlights
        } else {
            val normQ = trimmedQuery.replace('ي', 'ی').replace('ك', 'ک')
            broadcastState.highlights.filter { item ->
                item.title.replace('ي', 'ی').replace('ك', 'ک')
                    .contains(normQ, ignoreCase = true)
            }
        }
    }

    val isHighlightPlayerActive = broadcastState.activeProgramId?.startsWith("highlight_") == true
    val listState = rememberLazyListState()
    LaunchedEffect(broadcastState.activeProgramId) {
        if (isHighlightPlayerActive) {
            listState.animateScrollToItem(0)
        }
    }

    val pullRefreshState = rememberPullToRefreshState()

    PullToRefreshBox(
        isRefreshing = broadcastState.isLoadingHighlights && broadcastState.highlights.isNotEmpty(),
        onRefresh = onRefreshHighlights,
        state = pullRefreshState,
        indicator = {
            LiveScoresPullRefreshIndicator(
                state = pullRefreshState,
                isRefreshing = broadcastState.isLoadingHighlights && broadcastState.highlights.isNotEmpty(),
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("highlights_pull_to_refresh")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 700.dp

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("highlights_lazy_column"),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "highlights_header") {
                    HighlightsScreenHeader(
                        totalCount = filteredHighlights.size,
                        isLoading = broadcastState.isLoadingHighlights,
                        searchOpen = searchOpen,
                        searchQuery = searchQuery,
                        onToggleSearch = {
                            if (searchOpen) {
                                searchQuery = ""
                                searchOpen = false
                            } else {
                                searchOpen = true
                            }
                        },
                        onSearchChange = { searchQuery = it },
                        onRefreshClick = onRefreshHighlights
                    )
                }

                if (isHighlightPlayerActive) {
                    item(key = "highlights_player_stage") {
                        BroadcastPlayerStage(
                            activeProgramId = broadcastState.activeProgramId,
                            programTitle = broadcastState.activeProgramTitle,
                            sourceLabel = broadcastState.activeSourceLabel,
                            playerStatus = broadcastState.playerStatus,
                            streamUrl = broadcastState.streamUrl,
                            qualities = emptyList(),
                            activeQualityIndex = 0,
                            isFullscreen = broadcastState.isFullscreen,
                            onSelectQuality = {},
                            onToggleFullscreen = onToggleFullscreen,
                            onClosePlayer = onClosePlayer,
                            onPlayerError = onPlayerError,
                            modifier = Modifier.padding(horizontal = 16.dp),
                            controller = playerController
                        )
                    }
                }

                if (broadcastState.isLoadingHighlights && broadcastState.highlights.isEmpty()) {
                    item(key = "highlights_loading_skeleton") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("highlights_loading_skeleton"),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HighlightHeroSkeleton()
                            repeat(3) {
                                HighlightRowSkeleton()
                            }
                        }
                    }
                } else if (filteredHighlights.isEmpty()) {
                    item(key = "highlights_empty") {
                        StadiumGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            shape = RoundedCornerShape(22.dp),
                            contentPadding = PaddingValues(28.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                EmptyCrestLottie(size = 62.dp)
                                Text(
                                    text = if (trimmedQuery.isNotBlank()) {
                                        "خلاصه بازی با این عنوان پیدا نشد."
                                    } else {
                                        "ویدیوی خلاصه بازی در دسترس نیست."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = {
                                        if (trimmedQuery.isNotBlank()) {
                                            searchQuery = ""
                                        } else {
                                            onRefreshHighlights()
                                        }
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text(
                                        text = if (trimmedQuery.isNotBlank()) "نمایش همه" else "تلاش دوباره",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val showHeroCard = !isHighlightPlayerActive && trimmedQuery.isBlank()
                    val heroItem = if (showHeroCard) filteredHighlights.first() else null
                    val listItems = if (heroItem != null) filteredHighlights.drop(1) else filteredHighlights

                    if (heroItem != null) {
                        item(key = "highlight_hero_${heroItem.id}") {
                            StaggeredEntrance(index = 0) {
                                FeaturedHighlightHeroCard(
                                    item = heroItem,
                                    isActive = broadcastState.activeProgramId == "highlight_${heroItem.id}",
                                    onClick = { onHighlightClick(heroItem) },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }

                    if (isWide) {
                        val rows = listItems.chunked(2)
                        items(rows.size, key = { "hl_grid_${rows[it].first().id}" }) { rowIdx ->
                            val pair = rows[rowIdx]
                            StaggeredEntrance(index = (rowIdx + 1).coerceAtMost(8)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { item ->
                                        HighlightEditorialRowCard(
                                            item = item,
                                            isActive = broadcastState.activeProgramId == "highlight_${item.id}",
                                            onClick = { onHighlightClick(item) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        items(listItems.size, key = { "hl_row_${listItems[it].id}" }) { idx ->
                            val item = listItems[idx]
                            StaggeredEntrance(index = (idx + 1).coerceAtMost(8)) {
                                HighlightEditorialRowCard(
                                    item = item,
                                    isActive = broadcastState.activeProgramId == "highlight_${item.id}",
                                    onClick = { onHighlightClick(item) },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }

                item(key = "highlights_bottom_pad") {
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
        }
    }
}

@Composable
private fun HighlightsScreenHeader(
    totalCount: Int,
    isLoading: Boolean,
    searchOpen: Boolean,
    searchQuery: String,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onRefreshClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        BroadcastSectionHeader(
            title = "خلاصه بازی‌ها",
            subtitle = if (totalCount > 0) "${SportsRepository.toPersianDigits(totalCount)} ویدیوی آمادهٔ پخش" else null,
            accentColors = listOf(BeinVioletBright, BroadcastCyan),
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = onToggleSearch)
                            .testTag("highlights_toggle_search"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (searchOpen || searchQuery.isNotEmpty()) MaterialTheme.colorScheme.primary
                                    else if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    1.dp,
                                    if (searchOpen || searchQuery.isNotEmpty()) BeinVioletBright
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = if (searchOpen) "بستن جستجو" else "جستجوی خلاصه بازی",
                                tint = if (searchOpen || searchQuery.isNotEmpty()) Color.White
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(enabled = !isLoading, onClick = onRefreshClick)
                            .testTag("highlights_refresh_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "به‌روزرسانی خلاصه بازی‌ها",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        )

        AnimatedVisibility(
            visible = searchOpen || searchQuery.isNotEmpty(),
            enter = expandVertically(tween(220)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
        ) {
            StadiumSearchField(
                query = searchQuery,
                onQueryChange = onSearchChange,
                placeholder = "جستجوی تیم یا خلاصه بازی...",
                inputTestTag = "highlights_search_input"
            )
        }
    }
}

@Composable
private fun FeaturedHighlightHeroCard(
    item: MatchHighlightItem,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(26.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .bouncyClickable(pressedScale = 0.985f, onClick = onClick)
            .testTag("match_highlight_card_${item.id}"),
        shape = cardShape,
        color = MidnightBg,
        shadowElevation = if (isActive) 14.dp else 8.dp,
        border = BorderStroke(
            width = if (isActive) 1.6.dp else 1.dp,
            brush = if (isActive) {
                Brush.horizontalGradient(listOf(BroadcastCyan, BeinVioletBright))
            } else {
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.25f),
                        BeinViolet.copy(alpha = 0.30f),
                        Color.Transparent
                    )
                )
            }
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9.5f)
        ) {
            HighlightPosterImage(
                posterUrl = item.posterUrl,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color(0xFF090710).copy(alpha = 0.45f),
                                0.36f to Color.Transparent,
                                0.70f to Color(0xFF0A0714).copy(alpha = 0.80f),
                                1f to Color(0xFF090710).copy(alpha = 0.98f)
                            )
                        )
                    )
            )

            // Top-start editorial highlight pill
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (isActive) BroadcastCyan else Color(0xFF18112C).copy(alpha = 0.86f),
                border = BorderStroke(
                    0.8.dp,
                    if (isActive) Color.White else BeinVioletBright.copy(alpha = 0.50f)
                ),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(13.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Rounded.Equalizer else Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (isActive) Color(0xFF041A24) else BroadcastCyan,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isActive) "در حال پخش" else "برگزیده",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = if (isActive) Color(0xFF041A24) else Color.White
                    )
                }
            }

            // Center glowing play emblem
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) {
                                Brush.linearGradient(listOf(BroadcastCyan, Color(0xFF0EA5E9)))
                            } else {
                                Brush.linearGradient(listOf(BeinVioletDeep, BeinViolet))
                            }
                        )
                        .border(1.2.dp, Color.White.copy(alpha = 0.40f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Rounded.Equalizer else Icons.Rounded.PlayArrow,
                        contentDescription = "پخش خلاصه بازی",
                        tint = if (isActive) Color(0xFF041A24) else Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            if (item.duration.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF0B0816).copy(alpha = 0.88f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(13.dp)
                        .testTag("highlight_duration_${item.id}")
                ) {
                    Text(
                        text = item.duration,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        lineHeight = 24.sp
                    ),
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (item.publishedAtFa.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = BroadcastCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = item.publishedAtFa,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightEditorialRowCard(
    item: MatchHighlightItem,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StadiumGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .bouncyClickable(pressedScale = 0.98f, onClick = onClick)
            .testTag("match_highlight_card_${item.id}"),
        shape = RoundedCornerShape(20.dp),
        accentColor = if (isActive) BroadcastCyan else null,
        elevated = isActive,
        contentPadding = PaddingValues(11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(142.dp)
                    .height(86.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(MidnightBg)
            ) {
                HighlightPosterImage(
                    posterUrl = item.posterUrl,
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0xFF090710).copy(alpha = 0.72f)
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) {
                                Brush.linearGradient(listOf(BroadcastCyan, Color(0xFF0EA5E9)))
                            } else {
                                Brush.linearGradient(listOf(BeinVioletDeep.copy(alpha = 0.92f), BeinViolet.copy(alpha = 0.92f)))
                            }
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.38f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Rounded.Equalizer else Icons.Rounded.PlayArrow,
                        contentDescription = "پخش خلاصه بازی",
                        tint = if (isActive) Color(0xFF041A24) else Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (item.duration.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF090710).copy(alpha = 0.86f),
                        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.20f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .testTag("highlight_duration_${item.id}")
                    ) {
                        Text(
                            text = item.duration,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isActive) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = BroadcastCyan.copy(alpha = 0.20f),
                        border = BorderStroke(0.8.dp, BroadcastCyan.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "در حال پخش",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = BroadcastCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(lineHeight = 20.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (item.publishedAtFa.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = item.publishedAtFa,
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

@Composable
private fun HighlightPosterImage(
    posterUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val request = remember(posterUrl) {
        if (posterUrl.isBlank()) null
        else ImageRequest.Builder(context)
            .data(posterUrl)
            .addHeader("User-Agent", SportsRepository.BROWSER_USER_AGENT)
            .addHeader("Referer", SportsRepository.refererForImageUrl(posterUrl))
            .addHeader("Accept", SportsRepository.IMAGE_ACCEPT_HEADER)
            .crossfade(260)
            .memoryCacheKey(posterUrl)
            .diskCacheKey(posterUrl)
            .build()
    }

    var imageLoaded by remember(posterUrl) { mutableStateOf(false) }
    Box(modifier = modifier) {
        if (!imageLoaded || request == null) {
            HighlightBackdropFallback(modifier = Modifier.fillMaxSize())
        }
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onSuccess = { imageLoaded = true },
                onError = { imageLoaded = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun HighlightBackdropFallback(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(
                    Color(0xFF1F1338),
                    Color(0xFF110C21)
                )
            )
        )
    )
}

@Composable
private fun HighlightHeroSkeleton() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9.5f)
            .clip(RoundedCornerShape(26.dp))
            .background(rememberBroadcastShimmerBrush())
    )
}

@Composable
private fun HighlightRowSkeleton() {
    StadiumGlassCard(
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(142.dp)
                    .height(86.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(rememberBroadcastShimmerBrush())
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(rememberBroadcastShimmerBrush())
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(11.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(rememberBroadcastShimmerBrush())
                )
            }
        }
    }
}
