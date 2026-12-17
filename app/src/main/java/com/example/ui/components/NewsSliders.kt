package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.NewsArticle
import com.example.ui.theme.BeinViolet
import com.example.ui.theme.BeinVioletBright
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.MidnightBg
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal fun NewsArticle.cleanPublishedTime(): String {
    val trimmed = publishedAtFa.trim()
    return if (trimmed.isBlank() || trimmed == "تازه") "" else trimmed
}

@Composable
fun CinematicNewsHeroSlider(
    articles: List<NewsArticle>,
    onArticleClick: (NewsArticle) -> Unit,
    modifier: Modifier = Modifier
) {
    if (articles.isEmpty()) return
    val reducedMotion = rememberReducedMotionEnabled()
    val pagerState = rememberPagerState(pageCount = { articles.size })
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(articles.size, isDragged, reducedMotion) {
        if (articles.size <= 1 || isDragged || reducedMotion) return@LaunchedEffect
        while (isActive) {
            delay(4800L)
            if (!pagerState.isScrollInProgress && articles.size > 1) {
                val next = (pagerState.currentPage + 1) % articles.size
                pagerState.animateScrollToPage(
                    page = next,
                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("news_hero_slider"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("news_hero_pager")
        ) { page ->
            val article = articles[page]
            ClassicNewsHeroSlideCard(
                article = article,
                onClick = { onArticleClick(article) }
            )
        }

        if (articles.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(articles.size) { index ->
                    val isActive = index == pagerState.currentPage
                    val dotWidth by animateDpAsState(
                        targetValue = if (isActive) 26.dp else 7.dp,
                        animationSpec = tween(if (reducedMotion) 0 else 220),
                        label = "heroDotWidth"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (isActive) {
                            BeinViolet
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        animationSpec = tween(if (reducedMotion) 0 else 220),
                        label = "heroDotColor"
                    )
                    Box(
                        modifier = Modifier
                            .width(dotWidth)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (isActive) {
                                    Brush.horizontalGradient(listOf(BeinViolet, BroadcastCyan))
                                } else {
                                    Brush.horizontalGradient(listOf(dotColor, dotColor))
                                }
                            )
                            .clickable {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = index,
                                        animationSpec = tween(
                                            if (reducedMotion) 0 else 400,
                                            easing = FastOutSlowInEasing
                                        )
                                    )
                                }
                            }
                            .testTag("news_hero_indicator_$index")
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassicNewsHeroSlideCard(
    article: NewsArticle,
    onClick: () -> Unit
) {
    val publishedTime = article.cleanPublishedTime()
    val cardShape = RoundedCornerShape(26.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(cardShape)
            .bouncyClickable(pressedScale = 0.985f, onClick = onClick)
            .testTag("news_hero_card_${article.id}"),
        shape = cardShape,
        color = MidnightBg,
        shadowElevation = 4.dp,
        border = BorderStroke(
            1.dp,
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.24f),
                    BeinViolet.copy(alpha = 0.30f),
                    Color.Transparent
                )
            )
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(258.dp)
        ) {
            NewsCoverImage(
                imageUrl = article.imageUrl,
                contentDescription = article.title,
                targetWidthPx = 720,
                targetHeightPx = 440,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color(0xFF090710).copy(alpha = 0.45f),
                                0.38f to Color.Transparent,
                                0.68f to Color(0xFF0A0714).copy(alpha = 0.78f),
                                1f to Color(0xFF090710).copy(alpha = 0.98f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        lineHeight = 27.sp
                    ),
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("news_hero_title_${article.id}")
                )

                if (publishedTime.isNotBlank()) {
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
                            text = publishedTime,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.86f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun NewsCoverImage(
    imageUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    targetWidthPx: Int = 480,
    targetHeightPx: Int = 360
) {
    val context = LocalContext.current
    val request = remember(imageUrl, targetWidthPx, targetHeightPx) {
        if (imageUrl.isBlank()) null
        else ImageRequest.Builder(context)
            .data(imageUrl)
            .size(targetWidthPx, targetHeightPx)
            .allowRgb565(true)
            .crossfade(false)
            .memoryCacheKey("${imageUrl}_${targetWidthPx}x${targetHeightPx}")
            .diskCacheKey(imageUrl)
            .build()
    }

    Box(modifier = modifier) {
        NewsMinimalPlaceholder(modifier = Modifier.fillMaxSize())
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
internal fun NewsMinimalPlaceholder(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(
                    Color(0xFF1F1338),
                    Color(0xFF120D22)
                )
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Newspaper,
            contentDescription = null,
            tint = BeinVioletBright.copy(alpha = 0.80f),
            modifier = Modifier.size(28.dp)
        )
    }
}
