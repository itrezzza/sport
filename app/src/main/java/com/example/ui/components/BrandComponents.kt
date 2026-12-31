package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Scoreboard
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppTab
import com.example.data.model.BroadcastSource
import com.example.data.model.MergedBroadcastGame
import com.example.data.model.NotificationSettings
import com.example.data.model.WatchedMatch
import com.example.data.network.SportsRepository
import com.example.ui.theme.BeinViolet
import com.example.ui.theme.BeinVioletBright
import com.example.ui.theme.BeinVioletDeep
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SolarGold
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
    modifier: Modifier = Modifier,
    isSignedIn: Boolean = false,
    userInitial: String? = null,
    avatarId: String? = null,
    profilePhotoPath: String? = null,
    onOpenAccount: (() -> Unit)? = null,
    isSubscriptionActive: Boolean = false,
    isBroadcastProxyActive: Boolean = false,
    onOpenSubscription: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotionEnabled()
    val isDark = LocalIsDarkTheme.current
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

    val topBarBg = if (isDark) {
        MaterialTheme.colorScheme.background.copy(alpha = 0.86f)
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(topBarBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(58.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_bein_logo),
                contentDescription = stringResource(R.string.cd_brand_logo),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(26.dp)
                    .testTag("topbar_brand_logo")
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (onOpenSubscription != null) {
                    TopBarActionCircle(
                        onClick = onOpenSubscription,
                        isActive = isSubscriptionActive || isBroadcastProxyActive,
                        testTag = "topbar_subscription_button"
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = stringResource(R.string.cd_subscription_proxy),
                                tint = when {
                                    isBroadcastProxyActive -> SolarGold
                                    isSubscriptionActive -> BroadcastCyan
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(19.dp)
                            )
                            if (isBroadcastProxyActive) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 4.dp, y = (-3).dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF10B981))
                                )
                            }
                        }
                    }
                }

                TopBarActionCircle(
                    onClick = onOpenNotificationSettings,
                    isActive = watchedCount > 0,
                    testTag = "topbar_notifications_button"
                ) {
                    BadgedBox(
                        badge = {
                            if (watchedCount > 0) {
                                Badge(
                                    containerColor = LiveCrimson,
                                    contentColor = Color.White,
                                    modifier = Modifier.offset(x = 5.dp, y = (-5).dp)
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
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                TopBarActionCircle(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onRefreshClick()
                    },
                    enabled = !isRefreshing,
                    isActive = isRefreshing,
                    testTag = "topbar_refresh_button"
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh),
                        tint = if (isRefreshing) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(19.dp)
                            .graphicsLayer {
                                rotationZ = spinAngle
                            }
                    )
                }

                TopBarActionCircle(
                    onClick = onToggleTheme,
                    isActive = false,
                    testTag = "topbar_theme_button"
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
                            tint = if (dark) SolarGold else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                if (onOpenAccount != null) {
                    TopBarActionCircle(
                        onClick = onOpenAccount,
                        isActive = isSignedIn,
                        testTag = "topbar_account_button"
                    ) {
                        val hasAvatarOrPhoto = !profilePhotoPath.isNullOrBlank() ||
                            (!avatarId.isNullOrBlank() && UserAvatarPreset.byId(avatarId) != null)
                        if (hasAvatarOrPhoto) {
                            UserAvatarBadge(
                                avatarId = avatarId,
                                size = 32.dp,
                                customPhotoPath = profilePhotoPath,
                                fallbackInitial = userInitial,
                                showBorder = false
                            )
                        } else if (isSignedIn && !userInitial.isNullOrBlank()) {
                            Text(
                                text = userInitial.take(1).uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Black,
                                color = if (isDark) BroadcastCyan else MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PersonOutline,
                                contentDescription = "حساب کاربری",
                                tint = if (isSignedIn) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.42f else 0.24f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = if (isDark) 0.30f else 0.16f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
private fun TopBarActionCircle(
    onClick: () -> Unit,
    isActive: Boolean,
    testTag: String,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (isActive) {
                        MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.20f else 0.12f)
                    } else if (isDark) {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.55f else 0.65f)
                    },
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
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
    val isDark = LocalIsDarkTheme.current

    val dockBg = if (isDark) {
        Color(0xFF141022).copy(alpha = 0.96f)
    } else {
        Color.White.copy(alpha = 0.97f)
    }

    val dockBorderBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                BeinVioletBright.copy(alpha = 0.36f),
                MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                Color.White.copy(alpha = 0.05f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
            )
        )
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
                .widthIn(max = 540.dp)
                .testTag("persistent_bottom_nav_bar"),
            shape = RoundedCornerShape(30.dp),
            color = dockBg,
            shadowElevation = if (isDark) 16.dp else 10.dp,
            border = BorderStroke(1.dp, dockBorderBrush)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    val contentTint by animateColorAsState(
                        targetValue = when {
                            selected -> Color.White
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        },
                        animationSpec = tween(if (reducedMotion) 0 else 180),
                        label = "navIconTint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1f,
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
                            .clip(RoundedCornerShape(24.dp))
                            .then(
                                if (selected) {
                                    Modifier
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(BeinVioletDeep, BeinViolet)
                                            )
                                        )
                                        .border(
                                            width = 0.9.dp,
                                            brush = Brush.verticalGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.34f),
                                                    Color.Transparent
                                                )
                                            ),
                                            shape = RoundedCornerShape(24.dp)
                                        )
                                } else {
                                    Modifier
                                }
                            )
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
                                tint = contentTint,
                                iconModifier = Modifier
                                    .size(21.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Text(
                                text = tab.labelFa,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp
                                ),
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = contentTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .width(14.dp)
                                        .height(2.5.dp)
                                        .clip(CircleShape)
                                        .background(BroadcastCyan)
                                )
                            }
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
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BroadcastSectionHeader(
                title = "انتخاب سرور پخش",
                subtitle = "از میان سرورهای فعال کیفیت دلخواه را اجرا کن",
                accentColors = listOf(BeinVioletBright, BroadcastCyan)
            )

            StadiumGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentColor = MaterialTheme.colorScheme.primary,
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            listOf(BroadcastSource.ANTEN, BroadcastSource.APARAT).forEach { source ->
                val available = game.sources.containsKey(source)
                val accentColor = if (source == BroadcastSource.ANTEN) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.secondary
                }
                StadiumGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("watch_source_${source.id}"),
                    shape = RoundedCornerShape(18.dp),
                    accentColor = if (available) accentColor else null,
                    onClick = if (available) ({ onSelectSource(source) }) else null,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (available) {
                                            Brush.horizontalGradient(
                                                listOf(accentColor, accentColor.copy(alpha = 0.78f))
                                            )
                                        } else {
                                            Brush.horizontalGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.surfaceVariant,
                                                    MaterialTheme.colorScheme.surfaceVariant
                                                )
                                            )
                                        }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = source.badgeText,
                                    fontFamily = VazirmatnFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (available) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column {
                                Text(
                                    text = source.titleFa,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (available) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = if (available) "آمادهٔ پخش مستقیم HD" else "در این سرور در دسترس نیست",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (available) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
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
    val isDark = LocalIsDarkTheme.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (isDark) Color(0xFF120E1E) else MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StadiumGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                accentColor = MaterialTheme.colorScheme.primary
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(BeinVioletDeep, BeinVioletBright, BroadcastCyan)
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MATCH ALERTS",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "اعلان‌ها و یادآور مسابقات",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Switch(
                            checked = notificationSettings.enabled,
                            onCheckedChange = { checked ->
                                onUpdateSettings(notificationSettings.copy(enabled = checked))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("notifications_master_switch")
                        )
                    }
                }
            }

            Text(
                text = "زنگولهٔ هر بازی را در بخش نتایج یا جزئیات بزن تا یادآور شروع و گل‌های زنده برایت ارسال شود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (notificationSettings.enabled) {
                StadiumGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "اعلان پیش از سوت آغاز مسابقه",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = notificationSettings.notifyOnKickoff,
                                onCheckedChange = {
                                    onUpdateSettings(notificationSettings.copy(notifyOnKickoff = it))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("notifications_kickoff_switch")
                            )
                        }

                        if (notificationSettings.notifyOnKickoff) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "زمان ارسال یادآور:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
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
                                                    onUpdateSettings(
                                                        notificationSettings.copy(kickoffLeadMinutes = minutes)
                                                    )
                                                }
                                                .testTag("lead_minutes_$minutes")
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
                        }

                        HorizontalDivider(
                            thickness = 0.8.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )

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
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "اعلان فوری هنگام ثبت گل یا پایان بازی",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = notificationSettings.notifyOnScoreChange,
                                onCheckedChange = {
                                    onUpdateSettings(notificationSettings.copy(notifyOnScoreChange = it))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("notifications_score_switch")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(BeinVioletDeep, BeinViolet, Color(0xFF7C3AED))
                            )
                        )
                        .border(
                            1.dp,
                            Color.White.copy(alpha = 0.24f),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable(onClick = onSendTestNotification)
                        .testTag("test_notification_button"),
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

            if (watchedMatches.isNotEmpty()) {
                BroadcastSectionHeader(
                    title = "مسابقات دنبال‌شده",
                    badgeText = SportsRepository.toPersianDigits(watchedMatches.size)
                )
                watchedMatches.forEach { watched ->
                    StadiumGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${watched.hostName} ـ ${watched.guestName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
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
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("unwatch_match_${watched.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsOff,
                                    contentDescription = stringResource(R.string.cd_unwatch_match),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
