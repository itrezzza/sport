package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.data.model.NewsArticle
import com.example.data.model.StoryUiState
import com.example.data.network.SportsRepository
import com.example.ui.components.BroadcastSectionHeader
import com.example.ui.components.CinematicNewsHeroSlider
import com.example.ui.components.EmptyCrestLottie
import com.example.ui.components.LiveScoresPullRefreshIndicator
import com.example.ui.components.MatchSkeletonLoader
import com.example.ui.components.MatchSkeletonVariant
import com.example.ui.components.NewsCoverImage
import com.example.ui.components.StadiumGlassCard
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.bouncyClickable
import com.example.ui.components.cleanPublishedTime
import com.example.ui.theme.BeinViolet
import com.example.ui.theme.BeinVioletBright
import com.example.ui.theme.BeinVioletDeep
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.MidnightBg
import com.example.ui.viewmodel.NewsUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(
    newsState: NewsUiState,
    onRefreshClick: () -> Unit,
    onArticleClick: (NewsArticle) -> Unit,
    storyState: StoryUiState = StoryUiState(),
    onOpenStory: (String) -> Unit = {},
    onRetryStories: () -> Unit = {},
    onSelectStoryChip: (String?) -> Unit = {},
    onLoadMoreStories: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val allArticles = newsState.articles
    val sliderArticles = newsState.sliderArticles

    val (heroArticles, leadFeatureArticle, feedArticles) = remember(allArticles, sliderArticles) {
        val photoFirst = allArticles.filter { it.imageUrl.isNotBlank() }
        val withoutPhoto = allArticles.filter { it.imageUrl.isBlank() }
        val ordered = photoFirst + withoutPhoto

        val hero = if (sliderArticles.isNotEmpty()) {
            sliderArticles
        } else {
            ordered.take(5)
        }
        val used = hero.mapTo(mutableSetOf()) { it.id }

        val remainingAfterHero = allArticles.filter { it.id !in used }
        val lead = remainingAfterHero.firstOrNull { it.imageUrl.isNotBlank() }
        if (lead != null) used.add(lead.id)

        val feed = allArticles.filter { it.id !in used }
        NewsLayoutBuckets(hero, lead, feed)
    }

    val pullRefreshState = rememberPullToRefreshState()
    val hasAnyLoaded = allArticles.isNotEmpty() || sliderArticles.isNotEmpty()
    val isDark = LocalIsDarkTheme.current

    PullToRefreshBox(
        isRefreshing = newsState.isLoading && hasAnyLoaded,
        onRefresh = onRefreshClick,
        state = pullRefreshState,
        indicator = {
            LiveScoresPullRefreshIndicator(
                state = pullRefreshState,
                isRefreshing = newsState.isLoading && hasAnyLoaded,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        modifier = modifier
            .fillMaxSize()
            .testTag("news_pull_to_refresh")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 700.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("news_lazy_column"),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item(key = "ad_news") { com.example.CrmAdBanner(placement = "news") }
                if (newsState.isLoading && !hasAnyLoaded) {
                    item(key = "news_loading_skeleton") {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            MatchSkeletonLoader(variant = MatchSkeletonVariant.HERO_CARD)
                            MatchSkeletonLoader(variant = MatchSkeletonVariant.LIST_ROWS)
                        }
                    }
                } else if (heroArticles.isEmpty() && allArticles.isEmpty()) {
                    item(key = "news_empty") {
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
                                    text = newsState.errorMessage ?: "خبری پیدا نشد.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = onRefreshClick,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text("تلاش دوباره", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item(key = "news_story_strip_fallback") {
                        NewsStoryStripSection(
                            storyState = storyState,
                            onOpenStory = onOpenStory,
                            onRetryStories = onRetryStories,
                            onSelectChip = onSelectStoryChip,
                            onLoadMoreStories = onLoadMoreStories
                        )
                    }
                } else {
                    item(key = "news_hero_slider", contentType = "hero_slider") {
                        StaggeredEntrance(index = 0) {
                            CinematicNewsHeroSlider(
                                articles = heroArticles,
                                onArticleClick = onArticleClick
                            )
                        }
                    }

                    item(key = "news_story_strip", contentType = "story_strip") {
                        NewsStoryStripSection(
                            storyState = storyState,
                            onOpenStory = onOpenStory,
                            onRetryStories = onRetryStories,
                            onSelectChip = onSelectStoryChip,
                            onLoadMoreStories = onLoadMoreStories
                        )
                    }

                    val totalRemaining = feedArticles.size + if (leadFeatureArticle != null) 1 else 0
                    if (totalRemaining > 0) {
                        item(key = "news_feed_header") {
                            BroadcastSectionHeader(
                                title = "آخرین خبرها",
                                badgeText = "${SportsRepository.toPersianDigits(totalRemaining)} خبر",
                                accentColors = listOf(BeinVioletBright, BroadcastCyan),
                                modifier = Modifier.padding(horizontal = 16.dp),
                                trailing = {
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .clickable(enabled = !newsState.isLoading, onClick = onRefreshClick)
                                            .testTag("news_refresh_button"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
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
                                                contentDescription = "به‌روزرسانی اخبار",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            )
                        }

                        if (leadFeatureArticle != null) {
                            item(key = "news_lead_${leadFeatureArticle.id}", contentType = "news_lead") {
                                StaggeredEntrance(index = 1) {
                                    EditorialLeadFeatureCard(
                                        article = leadFeatureArticle,
                                        onClick = { onArticleClick(leadFeatureArticle) },
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }

                        if (isWide) {
                            val rows = feedArticles.chunked(2)
                            items(
                                count = rows.size,
                                key = { "news_grid_${rows[it].first().id}" },
                                contentType = { "news_grid_row" }
                            ) { rowIdx ->
                                val pair = rows[rowIdx]
                                StaggeredEntrance(index = rowIdx + 2) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        pair.forEach { article ->
                                            NewsEditorialCard(
                                                article = article,
                                                onClick = { onArticleClick(article) },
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
                            items(
                                count = feedArticles.size,
                                key = { "news_item_${feedArticles[it].id}" },
                                contentType = { "news_row" }
                            ) { idx ->
                                val article = feedArticles[idx]
                                StaggeredEntrance(index = (idx + 2).coerceAtMost(8)) {
                                    NewsEditorialCard(
                                        article = article,
                                        onClick = { onArticleClick(article) },
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "news_bottom_pad") {
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }
        }
    }
}

private data class NewsLayoutBuckets(
    val hero: List<NewsArticle>,
    val leadFeature: NewsArticle?,
    val feed: List<NewsArticle>
)

@Composable
private fun EditorialLeadFeatureCard(
    article: NewsArticle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val publishedTime = article.cleanPublishedTime()

    StadiumGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .bouncyClickable(pressedScale = 0.98f, onClick = onClick)
            .testTag("news_card_${article.id}"),
        shape = RoundedCornerShape(24.dp),
        accentColor = MaterialTheme.colorScheme.primary
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            ) {
                NewsCoverImage(
                    imageUrl = article.imageUrl,
                    contentDescription = article.title,
                    targetWidthPx = 720,
                    targetHeightPx = 420,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.16f),
                                    Color.Transparent,
                                    Color(0xFF090710).copy(alpha = 0.62f)
                                )
                            )
                        )
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF17102B).copy(alpha = 0.85f),
                    border = BorderStroke(0.8.dp, BroadcastCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "گزارش ویژه",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = BroadcastCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleMedium.copy(lineHeight = 25.sp),
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (article.summary.isNotBlank()) {
                    Text(
                        text = article.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (publishedTime.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = publishedTime,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Brush.horizontalGradient(listOf(BeinVioletDeep, BeinViolet)))
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "مطالعه خبر",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = BroadcastCyan,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsEditorialCard(
    article: NewsArticle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val publishedTime = article.cleanPublishedTime()

    StadiumGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .bouncyClickable(pressedScale = 0.98f, onClick = onClick)
            .testTag("news_card_${article.id}"),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NewsCoverImage(
                imageUrl = article.imageUrl,
                contentDescription = article.title,
                targetWidthPx = 320,
                targetHeightPx = 250,
                modifier = Modifier
                    .width(112.dp)
                    .height(88.dp)
                    .clip(RoundedCornerShape(15.dp))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleSmall.copy(lineHeight = 20.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (article.summary.isNotBlank()) {
                    Text(
                        text = article.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (publishedTime.isNotBlank()) {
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
                            text = publishedTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NewsReaderModal(
    article: NewsArticle,
    articleBody: String,
    isLoadingBody: Boolean,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val publishedTime = article.cleanPublishedTime()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(296.dp)
            ) {
                NewsCoverImage(
                    imageUrl = article.imageUrl,
                    contentDescription = article.title,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.50f),
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MidnightBg.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("close_news_reader_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (publishedTime.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = publishedTime,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Text(
                    text = article.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onBackground
                )

                if (article.summary.isNotBlank()) {
                    StadiumGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        accentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(78.dp)
                                    .background(Brush.verticalGradient(listOf(BeinVioletBright, BroadcastCyan)))
                            )
                            Text(
                                text = article.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                if (isLoadingBody) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else if (articleBody.isNotBlank()) {
                    Text(
                        text = SportsRepository.toPersianDigits(articleBody),
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 30.sp),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
