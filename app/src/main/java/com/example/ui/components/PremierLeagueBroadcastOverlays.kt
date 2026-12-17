package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.BroadcastMatchTelemetry
import com.example.data.model.BroadcastPlayerCardData
import com.example.data.model.LineupPlayer
import com.example.data.model.LineupSide
import com.example.data.model.MatchEvent
import com.example.data.model.MatchSummary
import com.example.data.model.StatEntry
import com.example.data.model.WorldTeamDirectory
import com.example.data.network.SportsRepository
import com.example.ui.theme.AmberCard
import com.example.ui.theme.GoldMotm
import com.example.ui.theme.LiveCrimson

// Premier League Broadcast TV Identity Colors
internal val PlBroadcastDarkPurple = Color(0xFF37003C)
internal val PlBroadcastDeepPlum = Color(0xFF210025)
internal val PlBroadcastBrightPurple = Color(0xFF963CFF)
internal val PlBroadcastPanelDark = Color(0xE0140A1C)
internal val PlBroadcastControlBarBg = Color(0xD6120B17)

enum class BroadcastInfoTab(val labelFa: String) {
    MATCH_INFO("اطلاعات بازی"),
    LINEUPS("ترکیب"),
    STATS("آمار")
}

@Immutable
data class BroadcastGoalBannerData(
    val scoringTeamName: String,
    val scoringTeamLogoUrl: String,
    val hostAbbr: String,
    val guestAbbr: String,
    val hostGoals: Int,
    val guestGoals: Int,
    val scorerName: String = "",
    val minuteLabel: String = ""
)

internal fun resolveBroadcastTeamAbbr(teamName: String): String {
    val raw = teamName.trim()
    if (raw.isBlank()) return "—"

    val hasPersianChars = raw.any { it in '\u0600'..'\u06FF' }
    val baseName = if (hasPersianChars) {
        raw
    } else {
        WorldTeamDirectory.findEntryByName(raw)?.persianName ?: raw
    }

    val clean = baseName
        .replace('ي', 'ی')
        .replace('ك', 'ک')
        .replace(Regex("\\s+"), " ")
        .trim()

    val normalized = clean
        .removePrefix("باشگاه فوتبال ")
        .removePrefix("باشگاه ")
        .removePrefix("تیم فوتبال ")
        .removePrefix("تیم ملی ")
        .trim()
        .ifBlank { clean }

    val compactKey = WorldTeamDirectory.normalize(normalized)
    return when {
        compactKey == "منچستر سیتی" || compactKey == "منچسترسیتی" -> "منچسترسیتی"
        compactKey == "منچستر یونایتد" || compactKey == "منچستریونایتد" -> "من‌یونایتد"
        compactKey == "اتلتیکو مادرید" -> "اتلتیکو"
        compactKey == "پاری سن ژرمن" || compactKey == "پاریس سن ژرمن" -> "پاریس"
        compactKey == "بروسیا دورتموند" || compactKey == "بوروسیا دورتموند" -> "دورتموند"
        compactKey == "بایر لورکوزن" -> "لورکوزن"
        compactKey == "اینتراخت فرانکفورت" -> "فرانکفورت"
        compactKey == "ناتینگهام فارست" -> "ناتینگهام"
        compactKey == "کریستال پالاس" -> "پالاس"
        compactKey == "تاتنهام هاتسپر" -> "تاتنهام"
        compactKey == "نیوکاسل یونایتد" -> "نیوکاسل"
        compactKey == "وستهام یونایتد" || compactKey == "وست هم یونایتد" -> "وستهام"
        compactKey == "ولورهمپتون واندررز" -> "ولورهمپتون"
        compactKey == "بایرن مونیخ" -> "بایرن"
        compactKey == "اینتر میلان" -> "اینتر"
        compactKey == "اث میلان" || compactKey == "ا ث میلان" -> "میلان"
        compactKey == "ااس رم" || compactKey == "ا اس رم" -> "رم"
        compactKey == "المپیک مارسی" -> "مارسی"
        compactKey == "المپیک لیون" -> "لیون"
        compactKey == "اسپورتینگ لیسبون" -> "اسپورتینگ"
        compactKey == "پی اس وی ایندهوون" -> "آیندهوون"
        compactKey == "اتلتیک بیلبائو" -> "بیلبائو"
        compactKey == "رئال سوسیداد" -> "سوسیداد"
        compactKey == "رئال بتیس" -> "بتیس"
        compactKey == "استقلال تهران" -> "استقلال"
        compactKey == "پرسپولیس تهران" -> "پرسپولیس"
        compactKey == "سپاهان اصفهان" -> "سپاهان"
        compactKey == "تراکتور تبریز" || compactKey == "تراکتورسازی" -> "تراکتور"
        compactKey == "فولاد خوزستان" -> "فولاد"
        compactKey == "ذوب اهن اصفهان" -> "ذوب‌آهن"
        compactKey == "گل گهر سیرجان" -> "گل‌گهر"
        compactKey == "ملوان بندرانزلی" || compactKey == "ملوان بندر انزلی" -> "ملوان"
        compactKey == "نساجی مازندران" -> "نساجی"
        compactKey == "الومینیوم اراک" -> "آلومینیوم"
        compactKey == "شمس اذر قزوین" -> "شمس آذر"
        compactKey == "چادرملو اردکان" -> "چادرملو"
        compactKey == "خیبر خرم اباد" -> "خیبر"
        compactKey == "هوادار تهران" -> "هوادار"
        else -> normalized
    }
}

/**
 * Top-left Premier League TV Broadcast Scoreboard Bug:
 * [Competition Crest + Title]  [HOME ABBR + Logo] [1 - 0] [AWAY ABBR + Logo] | [32:17]
 */
@Composable
fun BroadcastScoreboardOverlay(
    telemetry: BroadcastMatchTelemetry,
    programTitle: String,
    isLiveStream: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val match = telemetry.match
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        if (match == null) {
            // Real stream without a linked football livescore match: show authentic broadcast bug only (zero fake score!)
            Surface(
                modifier = modifier.testTag("broadcast_scoreboard_overlay"),
                shape = RoundedCornerShape(7.dp),
                color = PlBroadcastDarkPurple.copy(alpha = 0.92f),
                border = BorderStroke(0.8.dp, PlBroadcastBrightPurple.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (compact) 8.dp else 11.dp,
                        vertical = if (compact) 4.dp else 6.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (isLiveStream) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            LivePulseIndicator(color = LiveCrimson, size = 6.dp)
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = if (compact) 9.5.sp else 10.5.sp,
                                    letterSpacing = 0.6.sp
                                ),
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(12.dp)
                                .background(Color.White.copy(alpha = 0.25f))
                        )
                    }
                    Text(
                        text = programTitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (compact) 10.5.sp else 12.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = if (compact) 170.dp else 280.dp)
                    )
                }
            }
            return@CompositionLocalProvider
        }

        val (hostKit, guestKit) = remember(match.host.name, match.guest.name) {
            resolveMatchKitPair(match.host.name, match.guest.name)
        }
        val hostAbbr = remember(match.host.name) { resolveBroadcastTeamAbbr(match.host.name) }
        val guestAbbr = remember(match.guest.name) { resolveBroadcastTeamAbbr(match.guest.name) }
        val hostGoalsStr = remember(match.goals?.host) {
            match.goals?.host?.let { SportsRepository.toPersianDigits(it) } ?: "۰"
        }
        val guestGoalsStr = remember(match.goals?.guest) {
            match.goals?.guest?.let { SportsRepository.toPersianDigits(it) } ?: "۰"
        }
        val clockLabel = remember(match.isLive, match.liveTime, match.time, match.statusTitle) {
            when {
                match.isLive -> match.liveTime.ifBlank { "زنده" }
                match.goals != null -> match.statusTitle.ifBlank { "پایان" }
                else -> match.time.ifBlank { "LIVE" }
            }
        }
        val barHeight = if (compact) 28.dp else 34.dp
        val logoSize = if (compact) 18.dp else 22.dp
        val textSize = if (compact) 10.5.sp else 12.sp
        val scoreSize = if (compact) 13.sp else 15.5.sp

        Row(
            modifier = modifier.testTag("broadcast_scoreboard_overlay"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
        ) {
            // Left Competition Crest Badge
            LeagueCompetitionBadge(
                leagueTitle = telemetry.leagueTitle,
                leagueLogoUrl = telemetry.leagueLogoUrl,
                sportId = telemetry.sport,
                size = if (compact) 26.dp else 34.dp,
                borderWidth = 1.5.dp
            )

            // Main Premier League Scoreboard Bug Strip
            Row(
                modifier = Modifier
                    .height(barHeight)
                    .clip(RoundedCornerShape(6.dp))
                    .border(0.7.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(6.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Home Team Kit Wing
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(hostKit.primary)
                        .padding(horizontal = if (compact) 6.dp else 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = hostAbbr,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = textSize,
                            letterSpacing = 0.sp
                        ),
                        fontWeight = FontWeight.Black,
                        color = hostKit.contentOnPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = if (compact) 74.dp else 118.dp)
                    )
                    TeamLogo(
                        logoUrl = match.host.logoUrl,
                        teamName = match.host.name,
                        size = logoSize,
                        highlightBorder = false
                    )
                }

                // Center Dark Purple Score Cell
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(PlBroadcastDarkPurple)
                        .padding(horizontal = if (compact) 7.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RollingScoreText(
                        text = hostGoalsStr,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = scoreSize,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    Text(
                        text = "-",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = scoreSize),
                        fontWeight = FontWeight.Bold,
                        color = PlBroadcastBrightPurple
                    )
                    RollingScoreText(
                        text = guestGoalsStr,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = scoreSize,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }

                // Away Team Kit Wing
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(guestKit.primary)
                        .padding(horizontal = if (compact) 6.dp else 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = guestAbbr,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = textSize,
                            letterSpacing = 0.sp
                        ),
                        fontWeight = FontWeight.Black,
                        color = guestKit.contentOnPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = if (compact) 74.dp else 118.dp)
                    )
                    TeamLogo(
                        logoUrl = match.guest.logoUrl,
                        teamName = match.guest.name,
                        size = logoSize,
                        highlightBorder = false
                    )
                }

                // Match Clock + LIVE Indicator Cell
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(PlBroadcastDeepPlum, PlBroadcastDarkPurple)
                            )
                        )
                        .padding(horizontal = if (compact) 7.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (match.isLive || isLiveStream) {
                        LivePulseIndicator(color = LiveCrimson, size = if (compact) 4.5.dp else 5.5.dp)
                    }
                    Text(
                        text = clockLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = if (compact) 10.5.sp else 12.5.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Top-right TV broadcast watermark bug matching the reference broadcast screenshot:
 * LIVE + beIN SPORTS badge.
 */
@Composable
fun BroadcastChannelBug(
    isLive: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier.testTag("broadcast_channel_bug"),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (isLive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LivePulseIndicator(color = LiveCrimson, size = 5.dp)
                    Text(
                        text = "LIVE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (compact) 8.5.sp else 10.sp,
                            letterSpacing = 0.9.sp
                        ),
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            }
            Row(
                modifier = Modifier
                    .height(if (compact) 18.dp else 22.dp)
                    .clip(RoundedCornerShape(4.dp)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = 0.95f))
                        .padding(horizontal = if (compact) 5.dp else 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_bein_logo),
                        contentDescription = stringResource(R.string.cd_brand_logo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(if (compact) 11.dp else 14.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(PlBroadcastDarkPurple, PlBroadcastBrightPurple)
                            )
                        )
                        .padding(horizontal = if (compact) 5.dp else 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "SPORTS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (compact) 8.5.sp else 10.sp,
                            letterSpacing = 0.7.sp
                        ),
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Animated Premier League Broadcast GOAL! notification banner triggered on real live score increases.
 */
@Composable
fun BroadcastGoalNotificationBanner(
    banner: BroadcastGoalBannerData?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = banner != null,
        enter = slideInVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialOffsetY = { -it }
        ) + fadeIn(tween(220)),
        exit = slideOutVertically(
            animationSpec = tween(220),
            targetOffsetY = { -it }
        ) + fadeOut(tween(180)),
        modifier = modifier
    ) {
        if (banner != null) {
            val teamKit = remember(banner.scoringTeamName) {
                resolveTeamKitPalette(banner.scoringTeamName)
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PlBroadcastDarkPurple.copy(alpha = 0.96f),
                border = BorderStroke(1.5.dp, PlBroadcastBrightPurple),
                shadowElevation = 10.dp,
                modifier = Modifier.testTag("broadcast_goal_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(32.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(PlCyanAccent)
                    )
                    TeamLogo(
                        logoUrl = banner.scoringTeamLogoUrl,
                        teamName = banner.scoringTeamName,
                        size = 28.dp,
                        highlightBorder = false
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "GOAL! · گل!",
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.8.sp),
                                fontWeight = FontWeight.Black,
                                color = PlCyanAccent
                            )
                            if (banner.minuteLabel.isNotBlank()) {
                                Text(
                                    text = banner.minuteLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White.copy(alpha = 0.82f)
                                )
                            }
                        }
                        Text(
                            text = banner.scorerName.ifBlank { banner.scoringTeamName },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = teamKit.primary
                    ) {
                        Text(
                            text = "${SportsRepository.toPersianDigits(banner.hostGoals)} - ${SportsRepository.toPersianDigits(banner.guestGoals)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Black,
                            color = teamKit.contentOnPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Animated Premier League Lower-Third Player Information Overlay Card (bottom-left in landscape, inline in portrait).
 */
@Composable
fun BroadcastPlayerLowerThirdOverlay(
    playerCard: BroadcastPlayerCardData?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = playerCard != null,
        enter = slideInHorizontally(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialOffsetX = { -it }
        ) + fadeIn(tween(220)),
        exit = slideOutHorizontally(
            animationSpec = tween(220),
            targetOffsetX = { -it }
        ) + fadeOut(tween(180)),
        modifier = modifier
    ) {
        if (playerCard != null) {
            val teamKit = remember(playerCard.teamName) {
                resolveTeamKitPalette(playerCard.teamName)
            }
            val context = LocalContext.current
            var portraitLoaded by remember(playerCard.portraitUrl) { mutableStateOf(false) }
            val portraitRequest = remember(playerCard.portraitUrl, context) {
                if (playerCard.portraitUrl.isBlank()) null
                else ImageRequest.Builder(context)
                    .data(playerCard.portraitUrl)
                    .size(160, 160)
                    .crossfade(false)
                    .build()
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    shadowElevation = 8.dp,
                    border = BorderStroke(0.8.dp, PlBroadcastBrightPurple.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .widthIn(min = 236.dp, max = 310.dp)
                        .height(66.dp)
                        .clickable(onClick = onDismiss)
                        .testTag("broadcast_player_lower_third")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        PlBroadcastDeepPlum.copy(alpha = 0.96f),
                                        PlBroadcastDarkPurple.copy(alpha = 0.94f),
                                        Color(0xE64B1869)
                                    )
                                )
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Club color vertical accent edge
                        Box(
                            modifier = Modifier
                                .width(5.dp)
                                .fillMaxHeight()
                                .background(teamKit.primary)
                        )

                        Spacer(modifier = Modifier.width(9.dp))

                        // Team Crest
                        TeamLogo(
                            logoUrl = playerCard.teamLogoUrl,
                            teamName = playerCard.teamName.ifBlank { playerCard.playerName },
                            size = 34.dp,
                            highlightBorder = false
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(34.dp)
                                .background(Color.White.copy(alpha = 0.22f))
                        )

                        Spacer(modifier = Modifier.width(9.dp))

                        // Shirt Number + Name + Position/Role
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (playerCard.shirtNumber.isNotBlank()) {
                                    Text(
                                        text = SportsRepository.toPersianDigits(playerCard.shirtNumber),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        fontWeight = FontWeight.Black,
                                        color = PlCyanAccent
                                    )
                                }
                                Text(
                                    text = playerCard.playerName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (playerCard.positionLabel.isNotBlank()) {
                                Text(
                                    text = playerCard.positionLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Player Photo (or stylized club jersey badge fallback)
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(teamKit.primary.copy(alpha = 0.85f))
                                .border(1.4.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!portraitLoaded || portraitRequest == null) {
                                Text(
                                    text = playerCard.shirtNumber.ifBlank {
                                        playerCard.playerName.trim().firstOrNull()?.toString() ?: "★"
                                    }.let { SportsRepository.toPersianDigits(it) },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = teamKit.contentOnPrimary
                                )
                            }
                            if (portraitRequest != null) {
                                AsyncImage(
                                    model = portraitRequest,
                                    contentDescription = playerCard.playerName,
                                    contentScale = ContentScale.Crop,
                                    onSuccess = { portraitLoaded = true },
                                    onError = { portraitLoaded = false },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Semi-transparent dark Premier League Match Information Panel:
 * - Used as the collapsible right-side overlay panel in Landscape/Fullscreen
 * - Used directly below the video player in Portrait mode
 * Contains 3 tabs: Match Info, Lineups, Statistics.
 */
@Composable
fun BroadcastMatchInfoPanel(
    telemetry: BroadcastMatchTelemetry,
    isOverlayMode: Boolean,
    onSelectPlayer: (BroadcastPlayerCardData) -> Unit,
    onOpenFullDetails: ((MatchSummary, String, Int) -> Unit)?,
    modifier: Modifier = Modifier,
    onClosePanel: (() -> Unit)? = null
) {
    val match = telemetry.match ?: return
    var activeTab by remember(match.id) { mutableStateOf(BroadcastInfoTab.MATCH_INFO) }

    val (hostKit, guestKit) = remember(match.host.name, match.guest.name) {
        resolveMatchKitPair(match.host.name, match.guest.name)
    }

    val panelBg = if (isOverlayMode) PlBroadcastPanelDark else PlBroadcastDeepPlum.copy(alpha = 0.96f)
    val panelBorder = if (isOverlayMode) {
        BorderStroke(0.8.dp, PlBroadcastBrightPurple.copy(alpha = 0.45f))
    } else {
        BorderStroke(1.dp, PlBroadcastBrightPurple.copy(alpha = 0.40f))
    }

    Surface(
        modifier = modifier.testTag("broadcast_match_info_panel"),
        shape = RoundedCornerShape(14.dp),
        color = panelBg,
        border = panelBorder,
        shadowElevation = if (isOverlayMode) 10.dp else 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top 3 Broadcast Tabs (Match Info | Lineups | Stats)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.25f)),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BroadcastInfoTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) Color(0xFFD8B4FE) else Color.White.copy(alpha = 0.70f),
                        animationSpec = tween(160),
                        label = "broadcastTabText"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { activeTab = tab }
                            .background(
                                if (selected) PlBroadcastDarkPurple.copy(alpha = 0.72f) else Color.Transparent
                            )
                            .padding(top = 9.dp)
                            .testTag("broadcast_info_tab_${tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = tab.labelFa,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Spacer(modifier = Modifier.height(7.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (selected) PlBroadcastBrightPurple else Color.Transparent)
                        )
                    }
                }
                if (isOverlayMode && onClosePanel != null) {
                    IconButton(
                        onClick = onClosePanel,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("broadcast_panel_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.7.dp, color = Color.White.copy(alpha = 0.12f))

            // Scrollable Tab Body (in overlay mode scrolls internally; in portrait flows cleanly)
            val bodyModifier = if (isOverlayMode) {
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                label = "broadcastInfoTabContent",
                modifier = bodyModifier
            ) { tab ->
                when (tab) {
                    BroadcastInfoTab.MATCH_INFO -> BroadcastMatchInfoTabBody(
                        telemetry = telemetry,
                        match = match,
                        hostColor = hostKit.primary,
                        guestColor = guestKit.primary,
                        onSelectPlayer = onSelectPlayer,
                        onOpenFullDetails = onOpenFullDetails
                    )

                    BroadcastInfoTab.LINEUPS -> BroadcastLineupsTabBody(
                        telemetry = telemetry,
                        match = match,
                        onSelectPlayer = onSelectPlayer
                    )

                    BroadcastInfoTab.STATS -> BroadcastStatsTabBody(
                        telemetry = telemetry,
                        match = match,
                        hostColor = hostKit.primary,
                        guestColor = guestKit.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun BroadcastMatchInfoTabBody(
    telemetry: BroadcastMatchTelemetry,
    match: MatchSummary,
    hostColor: Color,
    guestColor: Color,
    onSelectPlayer: (BroadcastPlayerCardData) -> Unit,
    onOpenFullDetails: ((MatchSummary, String, Int) -> Unit)?
) {
    val hostGoals = match.goals?.host?.let { SportsRepository.toPersianDigits(it) } ?: "–"
    val guestGoals = match.goals?.guest?.let { SportsRepository.toPersianDigits(it) } ?: "–"

    val keyEvents = remember(telemetry.events) {
        telemetry.events
            .filter { ev ->
                ev.eventType == 1 ||
                    ev.description.contains("کارت زرد") ||
                    ev.description.contains("کارت قرمز")
            }
            .sortedByDescending { it.rawTime }
            .take(5)
    }

    val previewStats = remember(telemetry.detailInfo?.stats) {
        val all = telemetry.detailInfo?.stats.orEmpty()
        val prioritized = all.filter { st ->
            val t = st.title
            t.contains("مالکیت") || t.contains("در چارچوب") || t.contains("شوت") || t.contains("کرنر")
        }
        (prioritized.ifEmpty { all }).take(2)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // League Row
        if (telemetry.leagueTitle.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LeagueCompetitionBadge(
                    leagueTitle = telemetry.leagueTitle,
                    leagueLogoUrl = telemetry.leagueLogoUrl,
                    sportId = telemetry.sport,
                    size = 24.dp,
                    borderWidth = 1.2.dp
                )
                Text(
                    text = telemetry.leagueTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Teams + Live Score Rows
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            BroadcastPanelTeamScoreRow(
                teamName = match.host.name,
                logoUrl = match.host.logoUrl,
                scoreText = hostGoals
            )
            BroadcastPanelTeamScoreRow(
                teamName = match.guest.name,
                logoUrl = match.guest.logoUrl,
                scoreText = guestGoals
            )
        }

        HorizontalDivider(thickness = 0.7.dp, color = Color.White.copy(alpha = 0.14f))

        // Key Match Events (Goals + Yellow / Red Cards)
        if (telemetry.isLoadingDetails && keyEvents.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = PlBroadcastBrightPurple,
                    strokeWidth = 2.dp
                )
                Text(
                    text = "در حال دریافت رخدادها و آمار زنده…",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }
        } else if (keyEvents.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                keyEvents.forEach { ev ->
                    val isAway = ev.side == 1
                    val team = if (isAway) match.guest else match.host
                    val isGoal = ev.eventType == 1
                    val isRedCard = ev.description.contains("کارت قرمز")
                    val isYellowCard = ev.description.contains("کارت زرد")
                    val playerName = ev.strikerName.ifBlank {
                        ev.description.substringBefore("(").trim().take(28)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .clickable {
                                val lineup = if (isAway) telemetry.detailInfo?.guestLineup else telemetry.detailInfo?.hostLineup
                                val matchedPlayer = (lineup?.starters.orEmpty() + lineup?.bench.orEmpty())
                                    .firstOrNull {
                                        it.name.equals(playerName, ignoreCase = true) ||
                                            it.name.contains(playerName, ignoreCase = true)
                                    }
                                onSelectPlayer(
                                    BroadcastPlayerCardData(
                                        playerName = matchedPlayer?.name ?: playerName,
                                        shirtNumber = matchedPlayer?.shirtNumber.orEmpty(),
                                        positionLabel = when {
                                            isGoal -> "گلزن · دقیقهٔ ${SportsRepository.toPersianDigits(ev.time)}′"
                                            isRedCard -> "کارت قرمز · دقیقهٔ ${SportsRepository.toPersianDigits(ev.time)}′"
                                            isYellowCard -> "کارت زرد · دقیقهٔ ${SportsRepository.toPersianDigits(ev.time)}′"
                                            else -> ev.titleLabel
                                        },
                                        teamName = team.name,
                                        teamLogoUrl = team.logoUrl,
                                        portraitUrl = matchedPlayer?.portraitUrl.orEmpty()
                                    )
                                )
                            }
                            .padding(vertical = 3.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        when {
                            isGoal -> Icon(
                                imageVector = Icons.Rounded.SportsSoccer,
                                contentDescription = "گل",
                                tint = PlCyanAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            isRedCard -> Box(
                                modifier = Modifier
                                    .size(width = 9.dp, height = 13.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(LiveCrimson)
                            )
                            else -> Box(
                                modifier = Modifier
                                    .size(width = 9.dp, height = 13.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(AmberCard)
                            )
                        }

                        Text(
                            text = "${SportsRepository.toPersianDigits(ev.time)}′",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.78f)
                        )

                        Text(
                            text = if (isGoal && ev.strikerName.isNotBlank()) "${ev.strikerName} (گل)" else playerName,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            Text(
                text = "هنوز گل یا کارتی برای این مسابقه ثبت نشده است.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.62f)
            )
        }

        // Quick Preview Dual-Team Colored Stat Bars (Possession, Shots on Target)
        if (previewStats.isNotEmpty()) {
            HorizontalDivider(thickness = 0.7.dp, color = Color.White.copy(alpha = 0.14f))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BroadcastStatsTeamHeader(
                    match = match,
                    hostColor = hostColor,
                    guestColor = guestColor,
                    compact = true
                )
                previewStats.forEach { stat ->
                    BroadcastDualStatBar(
                        stat = stat,
                        hostColor = hostColor,
                        guestColor = guestColor
                    )
                }
            }
        }

        // "More Details >" Bright Purple Outlined CTA Button
        if (onOpenFullDetails != null && match.id.isNotBlank() && match.id.all(Char::isDigit)) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = PlBroadcastBrightPurple.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, PlBroadcastBrightPurple),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpenFullDetails(match, telemetry.leagueTitle, telemetry.sport) }
                    .testTag("broadcast_more_details_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "جزئیات بیشتر",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFD8B4FE)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = Color(0xFFD8B4FE),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BroadcastPanelTeamScoreRow(
    teamName: String,
    logoUrl: String,
    scoreText: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            TeamLogo(
                logoUrl = logoUrl,
                teamName = teamName,
                size = 24.dp,
                highlightBorder = false
            )
            Text(
                text = teamName,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = scoreText,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Black,
            color = Color.White
        )
    }
}

@Composable
private fun BroadcastDualStatBar(
    stat: StatEntry,
    hostColor: Color,
    guestColor: Color
) {
    val hostFraction = (stat.hostPercent / 100f).coerceIn(0.06f, 0.94f)
    val guestFraction = (1f - hostFraction).coerceIn(0.06f, 0.94f)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stat.title,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = Color.White.copy(alpha = 0.74f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = SportsRepository.toPersianDigits(stat.hostValue),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color.White.copy(alpha = 0.14f)),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(hostFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(99.dp))
                        .background(hostColor)
                )
                Box(
                    modifier = Modifier
                        .weight(guestFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(99.dp))
                        .background(guestColor)
                )
            }
            Text(
                text = SportsRepository.toPersianDigits(stat.guestValue),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        }
    }
}

@Composable
private fun BroadcastStatsTeamHeader(
    match: MatchSummary,
    hostColor: Color,
    guestColor: Color,
    compact: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = if (compact) 0.05f else 0.08f),
        border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (compact) "broadcast_preview_stats_team_header" else "broadcast_stats_team_header")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 8.dp else 10.dp,
                    vertical = if (compact) 6.dp else 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Host side (aligned directly above Start stat value & hostColor bar)
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(if (compact) 16.dp else 20.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(hostColor)
                )
                if (!compact) {
                    TeamLogo(
                        logoUrl = match.host.logoUrl,
                        teamName = match.host.name,
                        size = 20.dp,
                        highlightBorder = false
                    )
                }
                Text(
                    text = match.host.name,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (compact) 10.5.sp else 11.5.sp
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("broadcast_stats_host_team_name")
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(if (compact) 14.dp else 18.dp)
                    .background(Color.White.copy(alpha = 0.16f))
            )

            // Guest side (aligned directly above End stat value & guestColor bar)
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = match.guest.name,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (compact) 10.5.sp else 11.5.sp
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("broadcast_stats_guest_team_name")
                )
                if (!compact) {
                    TeamLogo(
                        logoUrl = match.guest.logoUrl,
                        teamName = match.guest.name,
                        size = 20.dp,
                        highlightBorder = false
                    )
                }
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(if (compact) 16.dp else 20.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(guestColor)
                )
            }
        }
    }
}

@Composable
private fun BroadcastStatsTabBody(
    telemetry: BroadcastMatchTelemetry,
    match: MatchSummary,
    hostColor: Color,
    guestColor: Color
) {
    val stats = telemetry.detailInfo?.stats.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BroadcastStatsTeamHeader(
            match = match,
            hostColor = hostColor,
            guestColor = guestColor,
            compact = false
        )

        if (telemetry.isLoadingDetails && stats.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = PlBroadcastBrightPurple,
                    strokeWidth = 2.5.dp
                )
            }
        } else if (stats.isEmpty()) {
            Text(
                text = "آمار تفکیکی برای این مسابقه هنوز در دسترس نیست.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.68f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
            )
        } else {
            stats.forEach { stat ->
                BroadcastDualStatBar(
                    stat = stat,
                    hostColor = hostColor,
                    guestColor = guestColor
                )
            }
        }
    }
}

internal fun stableGoalEventKey(event: com.example.data.model.MatchEvent): String {
    val normStriker = event.strikerName.trim().lowercase()
    return "${event.rawTime}|${event.time.trim()}|${event.side}|$normStriker|${event.hostScore}|${event.guestScore}"
}

internal fun resolveNewGoalEventForScore(
    events: List<com.example.data.model.MatchEvent>,
    hostGoals: Int,
    guestGoals: Int,
    scoringSide: Int,
    seenGoalKeys: Set<String>
): com.example.data.model.MatchEvent? {
    val goalEvents = events.filter { it.eventType == 1 }
    if (goalEvents.isEmpty()) return null

    // 1. Prefer an unseen goal event whose recorded matchResult matches the new score exactly
    val exactScoreMatch = goalEvents.lastOrNull { ev ->
        stableGoalEventKey(ev) !in seenGoalKeys &&
            ev.hostScore == hostGoals &&
            ev.guestScore == guestGoals
    }
    if (exactScoreMatch != null) return exactScoreMatch

    // 2. Otherwise accept an unseen goal event for the scoring side only if it isn't stamped with an older score
    val unseenForSide = goalEvents.filter { ev ->
        if (stableGoalEventKey(ev) in seenGoalKeys) return@filter false
        val hasOlderStampedScore = ev.hostScore != null && ev.guestScore != null &&
            (ev.hostScore < hostGoals || ev.guestScore < guestGoals)
        if (hasOlderStampedScore) return@filter false
        ev.side == scoringSide
    }
    if (unseenForSide.isNotEmpty()) {
        return unseenForSide.maxWithOrNull(
            compareBy<com.example.data.model.MatchEvent> { (it.hostScore ?: 0) + (it.guestScore ?: 0) }
                .thenBy { it.rawTime }
        )
    }

    // 3. Fallback for own-goal where side differs and matchResult wasn't stamped
    val expectedTotalGoals = hostGoals + guestGoals
    if (goalEvents.size >= expectedTotalGoals) {
        val unseenAnySide = goalEvents.filter { ev ->
            if (stableGoalEventKey(ev) in seenGoalKeys) return@filter false
            val hasOlderStampedScore = ev.hostScore != null && ev.guestScore != null &&
                (ev.hostScore < hostGoals || ev.guestScore < guestGoals)
            !hasOlderStampedScore
        }
        if (unseenAnySide.isNotEmpty()) {
            return unseenAnySide.maxWithOrNull(
                compareBy<com.example.data.model.MatchEvent> { (it.hostScore ?: 0) + (it.guestScore ?: 0) }
                    .thenBy { it.rawTime }
            )
        }
    }

    // Never fall back to a previously scored goal's player!
    return null
}

@Composable
private fun BroadcastLineupsTabBody(
    telemetry: BroadcastMatchTelemetry,
    match: MatchSummary,
    onSelectPlayer: (BroadcastPlayerCardData) -> Unit
) {
    val hostLineup = telemetry.detailInfo?.hostLineup
    val guestLineup = telemetry.detailInfo?.guestLineup
    var selectedSide by remember(match.id) { mutableIntStateOf(0) }

    if (telemetry.isLoadingDetails && hostLineup == null && guestLineup == null) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = PlBroadcastBrightPurple,
                strokeWidth = 2.5.dp
            )
        }
        return
    }

    if (hostLineup == null && guestLineup == null) {
        Text(
            text = "ترکیب تیم‌ها برای این مسابقه هنوز منتشر نشده است.",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.68f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
        )
        return
    }

    val activeLineup: LineupSide? = if (selectedSide == 0) hostLineup else guestLineup
    val activeTeam = if (selectedSide == 0) match.host else match.guest

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Home / Away Switcher Pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(0 to match.host.name, 1 to match.guest.name).forEach { (idx, name) ->
                val active = selectedSide == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) PlBroadcastBrightPurple else Color.Transparent)
                        .clickable { selectedSide = idx }
                        .padding(vertical = 6.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (activeLineup == null) {
            Text(
                text = "ترکیب ${activeTeam.name} در دسترس نیست.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.padding(vertical = 8.dp)
            )
            return
        }

        if (activeLineup.formation.isNotBlank() || activeLineup.coach.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (activeLineup.formation.isNotBlank()) {
                    Text(
                        text = "آرایش: ${SportsRepository.toPersianDigits(activeLineup.formation)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = PlCyanAccent
                    )
                }
                if (activeLineup.coach.isNotBlank()) {
                    Text(
                        text = "سرمربی: ${activeLineup.coach}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        activeLineup.starters.forEach { player ->
            BroadcastLineupPlayerRow(
                player = player,
                roleLabel = if (player.isCaptain) "کاپیتان · بازیکن اصلی" else "بازیکن اصلی",
                onClick = {
                    onSelectPlayer(
                        BroadcastPlayerCardData(
                            playerName = player.name,
                            shirtNumber = player.shirtNumber,
                            positionLabel = if (player.isCaptain) "کاپیتان · ترکیب اصلی" else "ترکیب اصلی",
                            teamName = activeTeam.name,
                            teamLogoUrl = activeTeam.logoUrl,
                            portraitUrl = player.portraitUrl
                        )
                    )
                }
            )
        }

        if (activeLineup.bench.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "ذخیره‌ها",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.65f)
            )
            activeLineup.bench.forEach { player ->
                BroadcastLineupPlayerRow(
                    player = player,
                    roleLabel = "ذخیره",
                    onClick = {
                        onSelectPlayer(
                            BroadcastPlayerCardData(
                                playerName = player.name,
                                shirtNumber = player.shirtNumber,
                                positionLabel = "بازیکن ذخیره",
                                teamName = activeTeam.name,
                                teamLogoUrl = activeTeam.logoUrl,
                                portraitUrl = player.portraitUrl
                            )
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun BroadcastLineupPlayerRow(
    player: LineupPlayer,
    roleLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(PlBroadcastDarkPurple),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = SportsRepository.toPersianDigits(player.shirtNumber.ifBlank { "•" }),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Black,
                    color = PlCyanAccent
                )
            }
            Text(
                text = player.name,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (player.isManOfTheMatch) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "بهترین بازیکن",
                    tint = GoldMotm,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        if (player.score.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(5.dp),
                color = PlBroadcastBrightPurple.copy(alpha = 0.25f)
            ) {
                Text(
                    text = SportsRepository.toPersianDigits(player.score),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE9D5FF),
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        } else if (roleLabel.contains("کاپیتان")) {
            Text(
                text = "C",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = PlVoltYellow
            )
        }
    }
}

/**
 * Premier League Broadcast Floating Video Player Controls Bar (mirrors the reference screenshot bottom bar):
 * [Play/Pause] | [Volume] [==== Bright Purple #963CFF Progress Bar ====] [● LIVE] | [Settings] [Info Panel] [Fullscreen]
 */
@Composable
fun PremierLeaguePlayerControlsBar(
    controller: BroadcastPlayerController,
    isFullscreen: Boolean,
    showInfoPanelToggle: Boolean,
    isInfoPanelOpen: Boolean,
    onToggleInfoPanel: () -> Unit,
    onToggleSettings: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    onEnterPip: (() -> Unit)? = null,
    onOpenMultiViewPicker: (() -> Unit)? = null
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .testTag("broadcast_controls_bar"),
            shape = RoundedCornerShape(12.dp),
            color = PlBroadcastControlBarBg,
            border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Play / Pause
                IconButton(
                    onClick = { controller.togglePlayPause() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .testTag("player_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (controller.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (controller.isPlaying) "توقف پخش" else "ادامه پخش",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(Color.White.copy(alpha = 0.22f))
                )

                // Volume / Mute
                IconButton(
                    onClick = { controller.toggleMute() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .testTag("player_mute_button")
                ) {
                    Icon(
                        imageVector = if (controller.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = if (controller.isMuted) "وصل صدا" else "قطع صدا",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Bright Purple Progress Bar (interactive when seekable; sleek live broadcast rail when live)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (controller.isSeekable && controller.durationMs > 0L) {
                        Slider(
                            value = (controller.positionMs.toFloat() / controller.durationMs.toFloat()).coerceIn(0f, 1f),
                            onValueChange = { fraction ->
                                controller.hudInteractionTick += 1
                                controller.exoPlayer.seekTo((fraction * controller.durationMs).toLong())
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = PlBroadcastBrightPurple,
                                activeTrackColor = PlBroadcastBrightPurple,
                                inactiveTrackColor = Color.White.copy(alpha = 0.26f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                        )
                    } else {
                        // Live Broadcast Rail with glowing purple live-edge progress
                        val liveFraction = if (controller.isAtLiveEdge) 0.94f else 0.72f
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color.White.copy(alpha = 0.24f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(liveFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(PlBroadcastDarkPurple, PlBroadcastBrightPurple)
                                        )
                                    )
                            )
                        }
                    }
                }

                // Red Dot + LIVE Badge (jumps to live edge if behind)
                if (controller.isLiveStream) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(enabled = !controller.isAtLiveEdge) {
                                controller.jumpToLiveEdge()
                            }
                            .padding(horizontal = 6.dp, vertical = 5.dp)
                            .testTag("player_live_edge_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        LivePulseIndicator(
                            color = if (controller.isAtLiveEdge) LiveCrimson else Color.White.copy(alpha = 0.5f),
                            size = 6.dp
                        )
                        Text(
                            text = if (controller.isAtLiveEdge) "LIVE" else "زنده",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                letterSpacing = 0.6.sp
                            ),
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(Color.White.copy(alpha = 0.22f))
                )

                // Settings / Quality & Aspect Ratio Popover Trigger
                IconButton(
                    onClick = onToggleSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .testTag("player_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "تنظیمات و کیفیت پخش",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // Multi-View (Watch multiple games simultaneously in landscape)
                if (isFullscreen && onOpenMultiViewPicker != null) {
                    IconButton(
                        onClick = onOpenMultiViewPicker,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .testTag("player_multiview_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = "پخش همزمان چند بازی",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Collapsible Right-Side Match Info Panel Toggle (Landscape / Fullscreen)
                if (showInfoPanelToggle) {
                    IconButton(
                        onClick = onToggleInfoPanel,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .testTag("player_info_panel_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ViewSidebar,
                            contentDescription = "اطلاعات مسابقه",
                            tint = if (isInfoPanelOpen) PlBroadcastBrightPurple else Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Picture-in-Picture mode button (when supported by device)
                if (onEnterPip != null) {
                    IconButton(
                        onClick = onEnterPip,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .testTag("player_pip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "تصویر در تصویر",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Fullscreen / Exit Fullscreen
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(36.dp)
                        .testTag(if (isFullscreen) "exit_fullscreen_button" else "player_fullscreen_button")
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = stringResource(
                            if (isFullscreen) R.string.cd_exit_fullscreen else R.string.cd_fullscreen
                        ),
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}
