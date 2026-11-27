package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Scoreboard
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Scoreboard
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.model.AppTab
import com.example.data.model.BroadcastSource
import com.example.data.model.MergedBroadcastGame
import com.example.data.model.NotificationSettings
import com.example.data.model.WatchedMatch
import com.example.data.network.SportsRepository
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.VazirmatnFontFamily

@Composable
fun LivePulseDot(
    color: Color = LiveCrimson,
    size: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    LivePulseIndicator(
        color = color,
        size = size,
        modifier = modifier
    )
}

@Composable
fun KhateBaziTopBar(
    liveCount: Int,
    watchedCount: Int,
    isDarkTheme: Boolean,
    isRefreshing: Boolean,
    onRefreshClick: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotionEnabled()
    val spinAngle: Float = if (isRefreshing && !reducedMotion) {
        val refreshTransition = rememberInfiniteTransition(label = "refreshSpin")
        val angle by refreshTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
            label = "spinAngle"
        )
        angle
    } else {
        0f
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(48.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_bein_logo),
                contentDescription = stringResource(R.string.cd_brand_logo),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(24.dp)
                    .testTag("topbar_brand_logo")
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                IconButton(
                    onClick = onOpenNotificationSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("topbar_notifications_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (watchedCount > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.offset(x = 6.dp, y = (-4).dp)
                                ) {
                                    Text(
                                        text = SportsRepository.toPersianDigits(watchedCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (watchedCount > 0) Icons.Rounded.NotificationsActive
                            else Icons.Rounded.Notifications,
                            contentDescription = stringResource(R.string.cd_notification_settings),
                            tint = if (watchedCount > 0) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRefreshClick()
                    },
                    enabled = !isRefreshing,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("topbar_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh),
                        tint = if (isRefreshing) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .graphicsLayer {
                                rotationZ = spinAngle
                            }
                    )
                }

                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("topbar_theme_button")
                ) {
                    AnimatedContent(
                        targetState = isDarkTheme,
                        transitionSpec = {
                            (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(tween(200)))
                                .togetherWith(scaleOut(tween(150)) + fadeOut(tween(150)))
                        },
                        label = "themeIcon"
                    ) { dark ->
                        Icon(
                            imageVector = if (dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = stringResource(R.string.cd_toggle_theme),
                            tint = if (dark) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        HorizontalDivider(
            thickness = 0.6.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
        )
    }
}

@Composable
fun KhateBaziBottomBar(
    currentTab: AppTab,
    liveCount: Int = 0,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    SportsBottomNavigation(
        currentTab = currentTab,
        liveCount = liveCount,
        onSelectTab = onSelectTab,
        modifier = modifier
    )
}

@Composable
fun SportsBottomNavigation(
    currentTab: AppTab,
    liveCount: Int = 0,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val activeAccent = if (isDark) PlCyanAccent else PlPlum
    val pillContainerColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)
    }
    val pillBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("persistent_bottom_nav_bar"),
            shape = RoundedCornerShape(28.dp),
            color = pillContainerColor,
            shadowElevation = if (isDark) 10.dp else 8.dp,
            border = BorderStroke(1.dp, pillBorderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) {
                            activeAccent
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
                        },
                        animationSpec = tween(if (reducedMotion) 0 else 180),
                        label = "navIconTint"
                    )
                    val itemBg by animateColorAsState(
                        targetValue = if (selected) {
                            activeAccent.copy(alpha = if (isDark) 0.14f else 0.11f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(if (reducedMotion) 0 else 200),
                        label = "navItemPillBg"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.07f else 1f,
                        animationSpec = if (reducedMotion) tween(0) else spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "navIconScale"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(22.dp))
                            .background(itemBg)
                            .bouncyClickable(pressedScale = 0.94f) {
                                onSelectTab(tab)
                            }
                            .testTag("nav_tab_${tab.route}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            TabIconWithLiveBadge(
                                tab = tab,
                                selected = selected,
                                liveCount = liveCount,
                                tint = iconTint,
                                iconModifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Text(
                                text = tab.labelFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = iconTint,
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

@Composable
fun TabIconWithLiveBadge(
    tab: AppTab,
    selected: Boolean,
    liveCount: Int,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconModifier: Modifier = Modifier.size(21.dp)
) {
    if (tab == AppTab.SCORES && liveCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = LiveCrimson,
                    contentColor = Color.White,
                    modifier = Modifier
                        .offset(x = 7.dp, y = (-4).dp)
                        .testTag("nav_scores_live_badge")
                ) {
                    Text(
                        text = SportsRepository.toPersianDigits(liveCount.coerceAtMost(99)),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        ) {
            Icon(
                imageVector = tabNavIcon(tab, selected),
                contentDescription = tab.labelFa,
                tint = tint,
                modifier = iconModifier
            )
        }
    } else {
        Icon(
            imageVector = tabNavIcon(tab, selected),
            contentDescription = tab.labelFa,
            tint = tint,
            modifier = iconModifier
        )
    }
}

fun tabNavIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.BROADCAST -> if (selected) Icons.Rounded.LiveTv else Icons.Outlined.LiveTv
    AppTab.HIGHLIGHTS -> if (selected) Icons.Rounded.PlayCircle else Icons.Outlined.PlayCircle
    AppTab.SCORES -> if (selected) Icons.Rounded.Scoreboard else Icons.Outlined.Scoreboard
    AppTab.NEWS -> if (selected) Icons.Rounded.Newspaper else Icons.Outlined.Newspaper
    AppTab.FAVORITES -> if (selected) Icons.Rounded.Star else Icons.Outlined.StarOutline
}

@Composable
fun TeamBadge(
    logoUrl: String,
    teamName: String,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    TeamLogo(
        logoUrl = logoUrl,
        teamName = teamName,
        size = size,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchSourceChooserSheet(
    game: MergedBroadcastGame,
    onSelectSource: (BroadcastSource) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "انتخاب سرور پخش",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = game.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "از کدام سرور تماشا می‌کنی؟",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(4.dp))

            listOf(BroadcastSource.ANTEN, BroadcastSource.APARAT).forEach { source ->
                val available = game.sources.containsKey(source)
                val accentColor = if (source == BroadcastSource.ANTEN) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.secondary
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .bouncyClickable(enabled = available) { onSelectSource(source) }
                        .testTag("watch_source_${source.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (available) {
                        accentColor.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (available) accentColor.copy(alpha = 0.50f)
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (available) accentColor
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = source.badgeText,
                                    fontFamily = VazirmatnFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (available) Color(0xFF091203) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column {
                                Text(
                                    text = source.titleFa,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (available) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = if (available) "آمادهٔ پخش با کیفیت مستقیم" else "در این سرور در دسترس نیست",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (available) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = accentColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsSheet(
    notificationSettings: NotificationSettings,
    watchedMatches: List<WatchedMatch>,
    onUpdateSettings: (NotificationSettings) -> Unit,
    onUnwatchMatch: (String) -> Unit,
    onSendTestNotification: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = PlBroadcastDeepPlum,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Premier League Broadcast Sheet Header Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = PlBroadcastDarkPurple,
                border = BorderStroke(1.dp, PlBroadcastBrightPurple.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BROADCAST ALERTS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.sp
                                ),
                                fontWeight = FontWeight.Black,
                                color = PlCyanAccent
                            )
                            Text(
                                text = "اعلان‌ها و یادآور بازی‌ها",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                        }
                        Switch(
                            checked = notificationSettings.enabled,
                            onCheckedChange = { checked ->
                                onUpdateSettings(notificationSettings.copy(enabled = checked))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PlBroadcastBrightPurple,
                                uncheckedThumbColor = Color.White.copy(alpha = 0.72f),
                                uncheckedTrackColor = Color.White.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.testTag("notifications_master_switch")
                        )
                    }
                }
            }

            Text(
                text = "زنگولهٔ هر بازی را در نتایج یا جزئیات بزن تا یادآور شروع و گل‌های زنده برایت ارسال شود.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.74f)
            )

            if (notificationSettings.enabled) {
                HorizontalDivider(thickness = 0.8.dp, color = Color.White.copy(alpha = 0.14f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "یادآور شروع بازی",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "اعلان پیش از سوت آغاز مسابقه",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                    }
                    Switch(
                        checked = notificationSettings.notifyOnKickoff,
                        onCheckedChange = {
                            onUpdateSettings(notificationSettings.copy(notifyOnKickoff = it))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PlBroadcastBrightPurple,
                            uncheckedThumbColor = Color.White.copy(alpha = 0.72f),
                            uncheckedTrackColor = Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier.testTag("notifications_kickoff_switch")
                    )
                }

                if (notificationSettings.notifyOnKickoff) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "زمان ارسال یادآور:",
                            style = MaterialTheme.typography.labelMedium,
                            color = PlCyanAccent
                        )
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
                                            onUpdateSettings(
                                                notificationSettings.copy(kickoffLeadMinutes = minutes)
                                            )
                                        }
                                        .testTag("lead_minutes_$minutes")
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Black else FontWeight.Medium,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                        maxLines = 1,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تغییر نتیجه و گل‌های زنده",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "اعلان فوری هنگام ثبت گل یا پایان بازی",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.68f)
                        )
                    }
                    Switch(
                        checked = notificationSettings.notifyOnScoreChange,
                        onCheckedChange = {
                            onUpdateSettings(notificationSettings.copy(notifyOnScoreChange = it))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PlBroadcastBrightPurple,
                            uncheckedThumbColor = Color.White.copy(alpha = 0.72f),
                            uncheckedTrackColor = Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier.testTag("notifications_score_switch")
                    )
                }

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
                        .testTag("test_notification_button")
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

            if (watchedMatches.isNotEmpty()) {
                HorizontalDivider(thickness = 0.8.dp, color = Color.White.copy(alpha = 0.14f))
                Text(
                    text = "مسابقات دنبال‌شده (${SportsRepository.toPersianDigits(watchedMatches.size)})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = PlCyanAccent
                )
                watchedMatches.forEach { watched ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = PlBroadcastDarkPurple.copy(alpha = 0.75f),
                        border = BorderStroke(0.8.dp, PlBroadcastBrightPurple.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${watched.hostName} ـ ${watched.guestName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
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
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("unwatch_match_${watched.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsOff,
                                    contentDescription = stringResource(R.string.cd_unwatch_match),
                                    tint = Color.White.copy(alpha = 0.80f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
