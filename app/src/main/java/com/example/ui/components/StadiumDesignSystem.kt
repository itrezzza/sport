package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BeinViolet
import com.example.ui.theme.BeinVioletBright
import com.example.ui.theme.BeinVioletDeep
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonGlow
import com.example.ui.theme.LocalIsDarkTheme

/**
 * Ambient Stadium Noir / Daylight Editorial background canvas that flows behind
 * the transparent root Scaffold so every screen inherits subtle stadium floodlight depth.
 */
@Composable
fun StadiumAtmosphericBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val baseBg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
            .drawWithCache {
                if (isDark) {
                    val leftCenter = Offset(size.width * 0.14f, size.height * 0.04f)
                    val leftRadius = size.width * 0.88f
                    val leftBrush = Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.22f),
                            primary.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = leftCenter,
                        radius = leftRadius
                    )
                    val rightCenter = Offset(size.width * 0.92f, size.height * 0.16f)
                    val rightRadius = size.width * 0.72f
                    val rightBrush = Brush.radialGradient(
                        colors = listOf(
                            secondary.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = rightCenter,
                        radius = rightRadius
                    )
                    val ringCenter = Offset(size.width * 0.5f, -size.width * 0.16f)
                    val ringStroke = Stroke(width = 1.dp.toPx())
                    val innerRingRadius = size.width * 0.56f
                    val outerRingRadius = size.width * 0.78f
                    val innerRingColor = Color.White.copy(alpha = 0.025f)
                    val outerRingColor = primary.copy(alpha = 0.045f)

                    onDrawBehind {
                        drawCircle(brush = leftBrush, radius = leftRadius, center = leftCenter)
                        drawCircle(brush = rightBrush, radius = rightRadius, center = rightCenter)
                        drawCircle(color = innerRingColor, radius = innerRingRadius, center = ringCenter, style = ringStroke)
                        drawCircle(color = outerRingColor, radius = outerRingRadius, center = ringCenter, style = ringStroke)
                    }
                } else {
                    val leftCenter = Offset(size.width * 0.16f, size.height * 0.02f)
                    val leftRadius = size.width * 0.84f
                    val leftBrush = Brush.radialGradient(
                        colors = listOf(
                            primary.copy(alpha = 0.09f),
                            Color.Transparent
                        ),
                        center = leftCenter,
                        radius = leftRadius
                    )
                    val rightCenter = Offset(size.width * 0.9f, size.height * 0.12f)
                    val rightRadius = size.width * 0.65f
                    val rightBrush = Brush.radialGradient(
                        colors = listOf(
                            secondary.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = rightCenter,
                        radius = rightRadius
                    )
                    onDrawBehind {
                        drawCircle(brush = leftBrush, radius = leftRadius, center = leftCenter)
                        drawCircle(brush = rightBrush, radius = rightRadius, center = rightCenter)
                    }
                }
            },
        content = content
    )
}

/**
 * Elevated glassmorphic broadcast card with luminous top-rim border and optional accent glow.
 */
@Composable
fun StadiumGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    accentColor: Color? = null,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val surfaceColor = when {
        isDark && elevated -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f)
        isDark -> MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        else -> MaterialTheme.colorScheme.surface
    }
    val outlineColor = MaterialTheme.colorScheme.outline

    val bgModifier = if (accentColor != null && isDark) {
        val accentBg = androidx.compose.runtime.remember(accentColor, surfaceColor) {
            Brush.linearGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.14f),
                    surfaceColor,
                    surfaceColor
                )
            )
        }
        Modifier.background(brush = accentBg)
    } else {
        Modifier.background(color = surfaceColor)
    }

    val borderModifier = if (accentColor != null) {
        val accentBorder = androidx.compose.runtime.remember(accentColor, outlineColor, isDark) {
            Brush.linearGradient(
                colors = listOf(
                    accentColor.copy(alpha = if (isDark) 0.55f else 0.35f),
                    outlineColor.copy(alpha = if (isDark) 0.45f else 0.55f),
                    accentColor.copy(alpha = if (isDark) 0.18f else 0.12f)
                )
            )
        }
        Modifier.border(width = 1.15.dp, brush = accentBorder, shape = shape)
    } else {
        val strokeColor = if (isDark) {
            Color.White.copy(alpha = 0.11f)
        } else {
            outlineColor.copy(alpha = 0.65f)
        }
        Modifier.border(width = 1.dp, color = strokeColor, shape = shape)
    }

    val containerModifier = modifier
        .clip(shape)
        .then(bgModifier)
        .then(borderModifier)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)

    Box(
        modifier = containerModifier.padding(contentPadding),
        content = content
    )
}

/**
 * Animated pulsing crimson radar beacon used for live matches and ON-AIR counters.
 * Draws directly in Canvas reading the single shared app-wide clock (ZERO recomposition/relayout).
 */
@Composable
fun LivePulseBeacon(
    modifier: Modifier = Modifier,
    color: Color = LiveCrimson,
    size: Dp = 8.dp
) {
    val (_, radarState) = rememberDeferredLivePulseStates(label = "liveBeacon")

    Canvas(
        modifier = modifier.size(size * 2.1f)
    ) {
        val progress = radarState.value
        val dotRadius = size.toPx() / 2f
        val maxRadius = this.size.minDimension / 2f
        val ringRadius = dotRadius + (maxRadius - dotRadius) * progress
        val ringAlpha = (1f - progress) * 0.65f
        drawCircle(
            color = color.copy(alpha = ringAlpha),
            radius = ringRadius
        )
        drawCircle(
            color = color,
            radius = dotRadius
        )
    }
}

/**
 * Compact live status pill showing an animated pulse dot + Persian text.
 */
@Composable
fun LiveBroadcastStatusPill(
    text: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = LiveCrimson.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.50f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 3.dp else 5.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            LivePulseBeacon(color = LiveCrimsonGlow, size = if (compact) 5.5.dp else 6.5.dp)
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = if (compact) 10.sp else 11.sp
                ),
                color = if (LocalIsDarkTheme.current) Color(0xFFFFD1DA) else LiveCrimson,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * Flagship section header with glowing vertical accent bar, title, optional count badge, and trailing slot.
 */
@Composable
fun BroadcastSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accentColors: List<Color> = listOf(BeinVioletBright, BroadcastCyan),
    badgeText: String? = null,
    isLive: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(if (subtitle != null) 30.dp else 22.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.verticalGradient(accentColors))
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = 17.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isLive) {
                        LivePulseBeacon(size = 6.dp)
                    }
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                            )
                        ) {
                            Text(
                                text = badgeText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Tactile pill filter chip with smooth royal-violet gradient when selected.
 */
@Composable
fun StadiumFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    count: Int? = null,
    accentLive: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(999.dp)

    val textColor by animateColorAsState(
        targetValue = when {
            selected -> Color.White
            accentLive -> if (isDark) Color(0xFFFFB8C6) else LiveCrimson
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(180),
        label = "pillText"
    )

    val bgBrush = when {
        selected && accentLive -> Brush.horizontalGradient(
            listOf(LiveCrimson, Color(0xFFD91E48))
        )
        selected -> Brush.horizontalGradient(
            listOf(BeinVioletDeep, BeinViolet)
        )
        else -> Brush.horizontalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.72f else 0.90f),
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.72f else 0.90f)
            )
        )
    }

    val borderColor = when {
        selected && accentLive -> LiveCrimsonGlow.copy(alpha = 0.70f)
        selected -> BeinVioletBright.copy(alpha = 0.65f)
        accentLive -> LiveCrimson.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = if (isDark) 0.55f else 0.75f)
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 38.dp)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (accentLive && !selected) {
            LivePulseBeacon(size = 5.dp)
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                fontSize = 12.5.sp
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false
        )
        if (count != null && count > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (selected) Color.White.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.85f else 0.95f)
                    )
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 10.5.sp
                    ),
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/**
 * Unified glass pill search bar used across Broadcast, Scores, Highlights, and Favorites.
 */
@Composable
fun StadiumSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    inputTestTag: String? = null
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(18.dp)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = if (isDark) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (query.isNotBlank()) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = if (query.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "پاک کردن جستجو",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
