package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.LocalIsDarkTheme

enum class ApplePlayStyle {
    /** Frosted translucent Apple TV+ / VisionOS Liquid Glass over dark video posters & artwork. */
    FROSTED_DARK,
    /** High-contrast adaptive Apple glass circle for light and dark schedule/list cards. */
    APPLE_SURFACE
}

/**
 * Authentic Apple SF-Symbol (`play.fill`) softly-rounded triangle glyph.
 * Always points right (universal media convention) and is optically centered inside circular containers.
 */
@Composable
fun ApplePlayGlyph(
    tint: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                }
            )
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height

                // Optical horizontal nudge (+6%) so the play triangle feels centered inside a circle
                val leftX = w * 0.22f
                val rightX = w * 0.87f
                val topY = h * 0.13f
                val bottomY = h * 0.87f
                val midY = h * 0.50f

                // Smooth Apple SF-Symbol corner rounding along all 3 vertices
                val r = (w.coerceAtMost(h)) * 0.14f
                val dx = rightX - leftX
                val dy = midY - topY
                val edgeLen = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                val ux = dx / edgeLen
                val uy = dy / edgeLen

                val path = Path().apply {
                    moveTo(leftX, topY + r)
                    quadraticTo(leftX, topY, leftX + ux * r, topY + uy * r)
                    lineTo(rightX - ux * r, midY - uy * r)
                    quadraticTo(rightX, midY, rightX - ux * r, midY + uy * r)
                    lineTo(leftX + ux * r, bottomY - uy * r)
                    quadraticTo(leftX, bottomY, leftX, bottomY - r)
                    close()
                }

                onDrawBehind {
                    drawPath(path = path, color = tint)
                }
            }
    )
}

/**
 * Iconic Apple TV+ / iOS Liquid Glass circular Play button:
 * - Translucent layered glass disc with top specular crescent reflection
 * - Luminous directional glass rim highlight
 * - Authentic Apple `play.fill` softly-rounded triangle (or crisp active equalizer)
 */
@Composable
fun ApplePlayCircleButton(
    size: Dp,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    style: ApplePlayStyle = ApplePlayStyle.FROSTED_DARK,
    contentDescription: String? = "پخش"
) {
    val isDark = LocalIsDarkTheme.current
    val glyphSize = size * 0.44f

    val bgBrush = when {
        isActive -> Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.98f),
                Color(0xFFE6ECFF).copy(alpha = 0.92f)
            )
        )
        style == ApplePlayStyle.FROSTED_DARK -> Brush.verticalGradient(
            colors = listOf(
                Color(0x66FFFFFF),
                Color(0x36FFFFFF),
                Color(0x52121218)
            )
        )
        isDark -> Brush.verticalGradient(
            colors = listOf(
                Color(0x38FFFFFF),
                Color(0x1EFFFFFF),
                Color(0x2E0A0A10)
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.72f),
                BroadcastCyan.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.45f)
            )
        )
    }

    val rimBrush = when {
        isActive -> Brush.verticalGradient(
            colors = listOf(
                Color.White,
                BroadcastCyan.copy(alpha = 0.85f)
            )
        )
        style == ApplePlayStyle.FROSTED_DARK -> Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.82f),
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.44f)
            )
        )
        isDark -> Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.56f),
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.28f)
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                BroadcastCyan.copy(alpha = 0.55f),
                Color.White.copy(alpha = 0.70f)
            )
        )
    }

    val iconTint = when {
        isActive -> Color(0xFF111114)
        style == ApplePlayStyle.APPLE_SURFACE && !isDark -> Color(0xFF0B3B4D)
        else -> Color.White
    }

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (size >= 52.dp) {
                    Modifier.shadow(
                        elevation = 8.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.32f),
                        spotColor = Color.Black.copy(alpha = 0.40f)
                    )
                } else Modifier
            )
            .clip(CircleShape)
            .background(bgBrush)
            .drawWithCache {
                val inset = 1.6.dp.toPx()
                val arcBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isActive) 0.55f else 0.38f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = this.size.height * 0.48f
                )
                val arcTopLeft = Offset(inset, inset)
                val arcSize = androidx.compose.ui.geometry.Size(
                    (this.size.width - inset * 2f).coerceAtLeast(1f),
                    (this.size.height - inset * 2f).coerceAtLeast(1f)
                )
                val arcStroke = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                onDrawBehind {
                    drawArc(
                        brush = arcBrush,
                        startAngle = 205f,
                        sweepAngle = 130f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = arcStroke
                    )
                }
            }
            .border(
                width = if (size >= 52.dp) 1.3.dp else 1.dp,
                brush = rimBrush,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isActive) {
            Icon(
                imageVector = Icons.Rounded.Equalizer,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(glyphSize * 1.12f)
            )
        } else {
            ApplePlayGlyph(
                tint = iconTint,
                size = glyphSize,
                contentDescription = contentDescription
            )
        }
    }
}

/**
 * Iconic Apple TV+ / MLS Season Pass frosted-white capsule Play button (`▶ پخش`).
 * Crisp gleaming white pill with deep obsidian Apple `play.fill` glyph and subtle specular rim.
 */
@Composable
fun ApplePlayPillButton(
    label: String,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    darkSurface: Boolean = true
) {
    val pillShape = RoundedCornerShape(999.dp)
    val isDark = LocalIsDarkTheme.current
    val useLightPill = darkSurface || isDark

    val bgBrush = when {
        isActive && useLightPill -> Brush.verticalGradient(
            colors = listOf(
                Color(0x52FFFFFF),
                Color(0x2EFFFFFF)
            )
        )
        isActive -> Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1C1C1E),
                Color(0xFF2C2C2E)
            )
        )
        useLightPill -> Brush.verticalGradient(
            colors = listOf(
                Color(0xFAFFFFFF),
                Color(0xEBEEF0F5)
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.75f),
                BroadcastCyan.copy(alpha = 0.30f),
                Color.White.copy(alpha = 0.50f)
            )
        )
    }

    val borderBrush = when {
        isActive -> Brush.verticalGradient(
            colors = listOf(
                BroadcastCyan.copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.45f)
            )
        )
        useLightPill -> Brush.verticalGradient(
            colors = listOf(
                Color.White,
                Color.White.copy(alpha = 0.45f)
            )
        )
        else -> Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                BroadcastCyan.copy(alpha = 0.55f)
            )
        )
    }

    val contentColor = when {
        isActive && useLightPill -> Color.White
        useLightPill -> Color(0xFF111114)
        else -> Color(0xFF0B3B4D)
    }

    Row(
        modifier = modifier
            .shadow(
                elevation = 4.dp,
                shape = pillShape,
                ambientColor = Color.Black.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.32f)
            )
            .clip(pillShape)
            .background(bgBrush)
            .border(1.dp, borderBrush, pillShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (isActive) {
            Icon(
                imageVector = Icons.Rounded.Equalizer,
                contentDescription = label,
                tint = if (useLightPill) BroadcastCyan else Color.White,
                modifier = Modifier.size(14.dp)
            )
        } else {
            ApplePlayGlyph(
                tint = contentColor,
                size = 13.dp,
                contentDescription = label
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                letterSpacing = (-0.1).sp
            ),
            fontWeight = FontWeight.Black,
            color = contentColor,
            maxLines = 1
        )
    }
}
