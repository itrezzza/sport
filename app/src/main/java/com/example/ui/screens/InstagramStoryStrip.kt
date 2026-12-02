package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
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
import com.example.data.model.StoryItem
import com.example.data.model.StoryUiState
import com.example.ui.components.NewsCoverImage
import com.example.ui.components.PlBroadcastBrightPurple
import com.example.ui.components.PlCyanAccent
import com.example.ui.components.PlPlum
import com.example.ui.components.PremierLeagueSectionTick
import com.example.ui.components.bouncyClickable
import com.example.ui.theme.MidnightBg
import kotlinx.coroutines.flow.distinctUntilChanged

private val StoryRingWarm = Color(0xFFFF3D77)

/**
 * Pure Instagram-style circular «استوری» tray rendered directly below the main News hero banner.
 * Self-contained with zero external redirects or separate feed page navigation.
 */
@Composable
fun NewsStoryStripSection(
    storyState: StoryUiState,
    onOpenStory: (String) -> Unit,
    onRetryStories: () -> Unit,
    onSelectChip: (String?) -> Unit = {},
    onLoadMoreStories: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val accentColor = if (isDark) PlCyanAccent else PlPlum
    val railState = rememberLazyListState()

    LaunchedEffect(storyState.selectedChipId) {
        if (railState.firstVisibleItemIndex > 0) {
            railState.scrollToItem(0)
        }
    }

    // Paginate horizontally via validated next_page as the user nears the end of the story rings
    LaunchedEffect(railState, storyState.nextPageUrl, storyState.isLoadingMore, storyState.paginationErrorMessage) {
        snapshotFlow {
            val info = railState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && lastVisible >= total - 3
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd &&
                    storyState.nextPageUrl != null &&
                    !storyState.isLoading &&
                    !storyState.isRefreshing &&
                    !storyState.isLoadingMore &&
                    storyState.paginationErrorMessage == null
                ) {
                    onLoadMoreStories()
                }
            }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("news_story_strip_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Minimal Section Header: «استوری» (no redirect CTA)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PremierLeagueSectionTick()
                Text(
                    text = stringResource(R.string.story_section_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (storyState.isRefreshing || storyState.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = accentColor
                )
            }
        }

        // Dynamic API filter chips right in the story strip when available
        if (storyState.chips.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("news_story_chips_row")
            ) {
                item(key = "strip_chip_all") {
                    val selected = storyState.selectedChipId == null
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectChip(null) },
                        label = {
                            Text(
                                text = stringResource(R.string.story_chip_all),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("news_story_chip_all")
                    )
                }
                items(storyState.chips, key = { "strip_chip_${it.id}" }) { chip ->
                    val selected = storyState.selectedChipId == chip.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectChip(chip.id) },
                        label = {
                            Text(
                                text = chip.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("news_story_chip_${chip.id}")
                    )
                }
            }
        }

        when {
            storyState.isLoading && storyState.items.isEmpty() -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(5) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.width(76.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                            )
                            Box(
                                modifier = Modifier
                                    .width(54.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            )
                        }
                    }
                }
            }

            storyState.items.isNotEmpty() -> {
                LazyRow(
                    state = railState,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.testTag("news_story_preview_rail")
                ) {
                    items(
                        items = storyState.items,
                        key = { "story_ring_${it.id}" }
                    ) { story ->
                        InstagramStoryRingItem(
                            story = story,
                            isSeen = story.id in storyState.seenStoryIds,
                            onClick = { onOpenStory(story.id) }
                        )
                    }

                    if (storyState.isLoadingMore) {
                        item(key = "story_ring_loading_more") {
                            Box(
                                modifier = Modifier
                                    .width(54.dp)
                                    .height(74.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = accentColor
                                )
                            }
                        }
                    }
                }
            }

            storyState.errorMessage != null -> {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("news_story_error_card"),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = storyState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onRetryStories,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("news_story_retry_button")
                        ) {
                            Text(
                                text = stringResource(R.string.splash_retry),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            else -> {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.story_empty_short),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onRetryStories,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = stringResource(R.string.cd_refresh),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstagramStoryRingItem(
    story: StoryItem,
    isSeen: Boolean,
    onClick: () -> Unit
) {
    val ringBrush = remember(isSeen) {
        if (isSeen) {
            Brush.linearGradient(
                listOf(Color(0xFF6B7280).copy(alpha = 0.55f), Color(0xFF9CA3AF).copy(alpha = 0.45f))
            )
        } else {
            Brush.linearGradient(
                listOf(StoryRingWarm, PlBroadcastBrightPurple, PlCyanAccent)
            )
        }
    }
    val labelText = remember(story) {
        story.category?.takeIf { it.isNotBlank() }
            ?: story.video?.title?.takeIf { it.isNotBlank() }
            ?: story.displayText
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(78.dp)
            .bouncyClickable(pressedScale = 0.94f, onClick = onClick)
            .testTag("news_story_card_${story.id}")
    ) {
        Box(
            modifier = Modifier.size(76.dp),
            contentAlignment = Alignment.Center
        ) {
            // Outer Instagram gradient / seen ring
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .border(
                        width = if (isSeen) 1.6.dp else 2.6.dp,
                        brush = ringBrush,
                        shape = CircleShape
                    )
                    .padding(4.5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(MidnightBg)
            ) {
                NewsCoverImage(
                    imageUrl = story.displayImageUrl,
                    contentDescription = labelText.ifBlank { stringResource(R.string.sarzarb_title) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (story.hasVideo) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(2.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(PlBroadcastBrightPurple),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_story_video),
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Text(
            text = labelText.ifBlank { stringResource(R.string.sarzarb_title) },
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            fontWeight = if (isSeen) FontWeight.Normal else FontWeight.SemiBold,
            color = if (isSeen) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onBackground
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
