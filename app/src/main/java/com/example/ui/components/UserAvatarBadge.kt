package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Stadium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.BeinViolet
import com.example.ui.theme.BeinVioletBright
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.LocalIsDarkTheme
import java.io.File

@Immutable
data class UserAvatarPreset(
    val id: String,
    val labelFa: String,
    val icon: ImageVector,
    val startColor: Color,
    val endColor: Color
) {
    companion object {
        const val PHOTO_TOKEN_PREFIX = "avatar:"
        const val DEFAULT_ID = "striker"

        val entries: List<UserAvatarPreset> = listOf(
            UserAvatarPreset(
                id = "striker",
                labelFa = "مهاجم",
                icon = Icons.Rounded.SportsSoccer,
                startColor = Color(0xFF5B21B6),
                endColor = Color(0xFF06B6D4)
            ),
            UserAvatarPreset(
                id = "captain",
                labelFa = "کاپیتان",
                icon = Icons.Rounded.EmojiEvents,
                startColor = Color(0xFFD97706),
                endColor = Color(0xFFFACC15)
            ),
            UserAvatarPreset(
                id = "fire",
                labelFa = "آتشی",
                icon = Icons.Rounded.LocalFireDepartment,
                startColor = Color(0xFFDC2626),
                endColor = Color(0xFFF97316)
            ),
            UserAvatarPreset(
                id = "bolt",
                labelFa = "سرعتی",
                icon = Icons.Rounded.Bolt,
                startColor = Color(0xFF0284C7),
                endColor = Color(0xFF22D3EE)
            ),
            UserAvatarPreset(
                id = "shield",
                labelFa = "مدافع",
                icon = Icons.Rounded.Shield,
                startColor = Color(0xFF059669),
                endColor = Color(0xFF34D399)
            ),
            UserAvatarPreset(
                id = "star",
                labelFa = "ستاره",
                icon = Icons.Rounded.AutoAwesome,
                startColor = Color(0xFF7C3AED),
                endColor = Color(0xFFEC4899)
            ),
            UserAvatarPreset(
                id = "rocket",
                labelFa = "موشک",
                icon = Icons.Rounded.RocketLaunch,
                startColor = Color(0xFF4338CA),
                endColor = Color(0xFF38BDF8)
            ),
            UserAvatarPreset(
                id = "heart",
                labelFa = "هوادار",
                icon = Icons.Rounded.Favorite,
                startColor = Color(0xFFE11D48),
                endColor = Color(0xFFF472B6)
            ),
            UserAvatarPreset(
                id = "stadium",
                labelFa = "استادیوم",
                icon = Icons.Rounded.Stadium,
                startColor = Color(0xFF3B0764),
                endColor = Color(0xFFA855F7)
            )
        )

        fun byId(id: String?): UserAvatarPreset? {
            if (id.isNullOrBlank()) return null
            val normalized = id.removePrefix(PHOTO_TOKEN_PREFIX).trim().lowercase()
            return entries.firstOrNull { it.id == normalized }
        }

        fun resolveOrDefault(id: String?): UserAvatarPreset {
            return byId(id) ?: entries.first()
        }

        fun toPhotoToken(avatarId: String?): String? {
            val preset = byId(avatarId) ?: return null
            return "$PHOTO_TOKEN_PREFIX${preset.id}"
        }
    }
}

@Composable
fun UserAvatarBadge(
    avatarId: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    customPhotoPath: String? = null,
    fallbackInitial: String? = null,
    showBorder: Boolean = true
) {
    val context = LocalContext.current
    val resolvedPhotoModel = remember(customPhotoPath, avatarId) {
        val localPath = customPhotoPath?.trim().orEmpty()
        when {
            localPath.isNotEmpty() && File(localPath).exists() -> File(localPath)
            !avatarId.isNullOrBlank() &&
                (avatarId.startsWith("https://") || avatarId.startsWith("http://")) -> avatarId
            else -> null
        }
    }
    val preset = UserAvatarPreset.byId(avatarId)
    val gradient = if (preset != null) {
        Brush.linearGradient(listOf(preset.startColor, preset.endColor))
    } else {
        Brush.linearGradient(listOf(BeinViolet, BeinVioletBright))
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(gradient)
            .then(
                if (showBorder) {
                    Modifier.border(
                        width = if (size >= 36.dp) 1.4.dp else 0.9.dp,
                        color = Color.White.copy(alpha = 0.34f),
                        shape = CircleShape
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (resolvedPhotoModel != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(resolvedPhotoModel)
                    .crossfade(false)
                    .build(),
                contentDescription = "عکس پروفایل",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else if (preset != null) {
            Icon(
                imageVector = preset.icon,
                contentDescription = preset.labelFa,
                tint = Color.White,
                modifier = Modifier.size(size * 0.54f)
            )
        } else {
            Text(
                text = fallbackInitial?.take(1)?.uppercase().orEmpty().ifBlank { "B" },
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = (size.value * 0.42f).sp
                ),
                fontWeight = FontWeight.Black,
                color = Color.White
            )
        }
    }
}

@Composable
fun UserAvatarPickerRow(
    selectedAvatarId: String?,
    onSelectAvatar: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "انتخاب آواتار"
) {
    val isDark = LocalIsDarkTheme.current
    val resolvedId = selectedAvatarId?.let { UserAvatarPreset.byId(it)?.id }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatarPreset.entries.forEach { preset ->
                val isSelected = preset.id == resolvedId
                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1.06f else 0.94f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "avatarScale"
                )
                val ringColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        if (isDark) BroadcastCyan else BeinViolet
                    } else {
                        Color.Transparent
                    },
                    animationSpec = tween(160),
                    label = "avatarRingColor"
                )

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(CircleShape)
                        .clickable { onSelectAvatar(preset.id) }
                        .testTag("avatar_option_${preset.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .border(
                                width = if (isSelected) 2.2.dp else 0.dp,
                                color = ringColor,
                                shape = CircleShape
                            )
                            .padding(3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        UserAvatarBadge(
                            avatarId = preset.id,
                            size = 40.dp,
                            showBorder = !isSelected
                        )
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) BroadcastCyan else BeinViolet)
                                    .border(1.2.dp, Color(0xFF0E0B1A), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = if (isDark) Color(0xFF061520) else Color.White,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
