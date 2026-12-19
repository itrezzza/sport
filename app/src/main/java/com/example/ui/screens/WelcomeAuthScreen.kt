package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.PlCyanAccent
import com.example.ui.components.PlPlum
import com.example.ui.components.UserAvatarBadge
import com.example.ui.components.UserAvatarPickerRow
import com.example.ui.components.rememberReducedMotionEnabled
import com.example.ui.theme.BeinViolet
import com.example.ui.theme.BeinVioletBright
import com.example.ui.theme.BeinVioletDeep
import com.example.ui.theme.BroadcastCyan
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LocalIsDarkTheme
import com.google.firebase.auth.FirebaseUser

private enum class WelcomeAuthMode {
    SIGN_IN,
    SIGN_UP
}

private val StadiumNightObsidian = Color(0xFF070611)
private val StadiumTicketGlass = Color(0xC40D0B1B)
private val StadiumTurfEmerald = Color(0xFF10B981)

/**
 * Football-themed First-Launch Sign-In / Sign-Up / Guest Screen
 * featuring a full-bleed night stadium hero, animated floodlight beams,
 * and a sculpted Matchday Stadium Ticket auth card.
 */
@Composable
fun WelcomeAuthScreen(
    initialNickname: String,
    isSigningIn: Boolean,
    authError: String?,
    onGoogleSignIn: (preferredNickname: String?) -> Unit,
    onEmailAuth: (email: String, password: String, signUp: Boolean, preferredNickname: String?) -> Unit = { _, _, _, _ -> },
    onContinueAsGuest: () -> Unit,
    modifier: Modifier = Modifier
) {
    var authMode by rememberSaveable { mutableStateOf(WelcomeAuthMode.SIGN_IN) }
    var nicknameDraft by rememberSaveable(initialNickname) { mutableStateOf(initialNickname) }
    var emailDraft by rememberSaveable { mutableStateOf("") }
    var passwordDraft by rememberSaveable { mutableStateOf("") }
    val reducedMotion = rememberReducedMotionEnabled()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StadiumNightObsidian)
            .testTag("welcome_auth_screen")
    ) {
        // 1. Full-bleed Night Football Stadium Backdrop
        coil.compose.AsyncImage(
            model = "https://crm.livedub.ir/uploads/auth-hero.jpg",
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize()
        )

        // 2. Subtle Animated Stadium Floodlight Beams
        StadiumFloodlightSweep(
            animate = !reducedMotion,
            modifier = Modifier.fillMaxSize()
        )

        // 3. Cinematic Top & Bottom Stadium Vignette Scrims (leaves stands + kickoff pitch vivid)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xA605040C),
                            0.18f to Color(0x2805040C),
                            0.44f to Color(0x18070611),
                            0.64f to Color(0xC8080714),
                            0.84f to Color(0xF2070611),
                            1.00f to Color(0xFA06050E)
                        )
                    )
                )
        )

        // 4. Foreground Stadium Layout: Floating Brand Crest + Sculpted Matchday Ticket Pass
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            val topStadiumSpacer = (maxHeight * 0.30f).coerceIn(110.dp, 260.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Floating Luminous Pure-White beIN Brand Crest in the Stadium Night Sky
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.22f),
                                        BroadcastCyan.copy(alpha = 0.14f),
                                        BeinVioletBright.copy(alpha = 0.10f),
                                        Color.Transparent
                                    )
                                ),
                                shape = CircleShape
                            )
                            .padding(horizontal = 32.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Subtle white soft glow layer behind the crisp wordmark
                        Image(
                            painter = painterResource(id = R.drawable.ic_bein_logo),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            colorFilter = ColorFilter.tint(BroadcastCyan.copy(alpha = 0.32f), BlendMode.SrcIn),
                            modifier = Modifier
                                .height(46.dp)
                        )
                        Image(
                            painter = painterResource(id = R.drawable.ic_bein_logo),
                            contentDescription = stringResource(R.string.cd_brand_logo),
                            contentScale = ContentScale.Fit,
                            colorFilter = ColorFilter.tint(Color.White, BlendMode.SrcIn),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("welcome_auth_logo")
                        )
                    }
                    // Sleek stadium floodlight specular hairline beneath the white logo
                    Box(
                        modifier = Modifier
                            .width(84.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.85f),
                                        BroadcastCyan.copy(alpha = 0.75f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }

                // Breathing window showcasing the stadium floodlights, stands, and center-spot football
                Spacer(modifier = Modifier.height(topStadiumSpacer))

                // Sculpted Matchday Stadium Ticket Auth Card
                val ticketShape = RoundedCornerShape(26.dp)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp),
                    shape = ticketShape,
                    color = StadiumTicketGlass,
                    border = BorderStroke(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f),
                                BroadcastCyan.copy(alpha = 0.22f),
                                BeinVioletBright.copy(alpha = 0.16f)
                            )
                        )
                    ),
                    shadowElevation = 20.dp
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        // Subtle Tactical Football Pitch Geometry Watermark inside card
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val lineColor = Color.White.copy(alpha = 0.045f)
                            val strokeW = 1.2.dp.toPx()
                            val centerX = size.width * 0.5f
                            val topArcY = size.height * 0.06f

                            // Top tactical center-circle arc
                            drawCircle(
                                color = lineColor,
                                radius = size.width * 0.30f,
                                center = Offset(centerX, topArcY),
                                style = Stroke(width = strokeW)
                            )
                            // Center spot dot
                            drawCircle(
                                color = StadiumTurfEmerald.copy(alpha = 0.16f),
                                radius = 3.5.dp.toPx(),
                                center = Offset(centerX, topArcY)
                            )
                            // Faint subtle halfway vertical touchline
                            drawLine(
                                color = lineColor,
                                start = Offset(centerX, 0f),
                                end = Offset(centerX, size.height * 0.45f),
                                strokeWidth = strokeW
                            )
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Glowing Top Pitch & Broadcast Accent Strip
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.5.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                BeinViolet,
                                                BroadcastCyan,
                                                StadiumTurfEmerald
                                            )
                                        )
                                    )
                            )

                            // Upper Ticket Section: Mode Tabs + Nickname + Google Action
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Frosted Glass Kickoff Sign-In / Sign-Up Switcher
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = 0.07f))
                                        .border(
                                            width = 0.9.dp,
                                            brush = Brush.verticalGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.28f),
                                                    Color.White.copy(alpha = 0.08f)
                                                )
                                            ),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    AuthModeTab(
                                        label = "ورود",
                                        icon = Icons.Rounded.SportsSoccer,
                                        selected = authMode == WelcomeAuthMode.SIGN_IN,
                                        onClick = { authMode = WelcomeAuthMode.SIGN_IN },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("auth_mode_signin")
                                    )
                                    AuthModeTab(
                                        label = "ثبت‌نام",
                                        icon = Icons.Rounded.PersonAddAlt1,
                                        selected = authMode == WelcomeAuthMode.SIGN_UP,
                                        onClick = { authMode = WelcomeAuthMode.SIGN_UP },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("auth_mode_signup")
                                    )
                                }

                                // Sign-Up Display Nickname Field
                                AnimatedVisibility(
                                    visible = authMode == WelcomeAuthMode.SIGN_UP,
                                    enter = expandVertically(tween(180)) + fadeIn(tween(160)),
                                    exit = shrinkVertically(tween(150)) + fadeOut(tween(130))
                                ) {
                                    OutlinedTextField(
                                        value = nicknameDraft,
                                        onValueChange = { if (it.length <= 40) nicknameDraft = it },
                                        singleLine = true,
                                        label = {
                                            Text(
                                                text = "نام نمایشی (اختیاری)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White.copy(alpha = 0.78f)
                                            )
                                        },
                                        placeholder = {
                                            Text(
                                                text = "مثلاً: رضا",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.45f)
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Badge,
                                                contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.88f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = Color.White.copy(alpha = 0.65f),
                                            unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                                            focusedContainerColor = Color.White.copy(alpha = 0.09f),
                                            unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                                            cursorColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("auth_nickname_input")
                                    )
                                }

                                // Error Banner
                                if (!authError.isNullOrBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = LiveCrimson.copy(alpha = 0.16f),
                                        border = BorderStroke(0.8.dp, LiveCrimson.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = authError,
                                            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 18.sp),
                                            color = Color(0xFFFFB4C2),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }


                                OutlinedTextField(
                                    value = emailDraft,
                                    onValueChange = { emailDraft = it.trim() },
                                    singleLine = true,
                                    label = { Text("ایمیل", color = Color.White.copy(alpha = 0.78f)) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color.White.copy(alpha = 0.65f),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                                        focusedContainerColor = Color.White.copy(alpha = 0.09f),
                                        unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                                        cursorColor = Color.White
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = passwordDraft,
                                    onValueChange = { passwordDraft = it },
                                    singleLine = true,
                                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                    label = { Text("رمز عبور", color = Color.White.copy(alpha = 0.78f)) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                                        focusedBorderColor = Color.White.copy(alpha = 0.65f),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                                        focusedContainerColor = Color.White.copy(alpha = 0.09f),
                                        unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                                        cursorColor = Color.White
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(50.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(StadiumTurfEmerald)
                                        .clickable(enabled = !isSigningIn) {
                                            onEmailAuth(emailDraft, passwordDraft,
                                                authMode == WelcomeAuthMode.SIGN_UP,
                                                nicknameDraft.trim().takeIf { it.isNotBlank() })
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        if (authMode == WelcomeAuthMode.SIGN_UP) "ثبت‌نام با ایمیل" else "ورود با ایمیل",
                                        color = Color.White, style = MaterialTheme.typography.titleSmall
                                    )
                                }

                                // Primary Liquid Glass Google Sign-In / Sign-Up Button
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.White.copy(alpha = 0.28f),
                                                    Color.White.copy(alpha = 0.13f),
                                                    BroadcastCyan.copy(alpha = 0.16f)
                                                )
                                            )
                                        )
                                        .border(
                                            width = 1.15.dp,
                                            brush = Brush.verticalGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.72f),
                                                    Color.White.copy(alpha = 0.20f),
                                                    BroadcastCyan.copy(alpha = 0.36f)
                                                )
                                            ),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable(enabled = !isSigningIn) {
                                            val chosenNick = if (authMode == WelcomeAuthMode.SIGN_UP) {
                                                nicknameDraft.trim().takeIf { it.isNotBlank() }
                                            } else {
                                                null
                                            }
                                            onGoogleSignIn(chosenNick)
                                        }
                                        .testTag("auth_google_primary_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Top specular liquid glass highlight
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .fillMaxWidth()
                                            .height(24.dp)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        Color.White.copy(alpha = 0.24f),
                                                        Color.Transparent
                                                    )
                                                )
                                            )
                                    )
                                    if (isSigningIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.2.dp
                                        )
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AccountCircle,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (authMode == WelcomeAuthMode.SIGN_UP) {
                                                    "ثبت‌نام با گوگل"
                                                } else {
                                                    "ورود با گوگل"
                                                },
                                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                                                fontWeight = FontWeight.Black,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }

                            // Sculpted Stadium Ticket Perforation Seam with Side Notches + Center Football
                            MatchdayTicketNotchDivider(modifier = Modifier.fillMaxWidth())

                            // Lower Ticket Stub: Frosted Glass Guest Entry Pass
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.02f))
                                    .padding(horizontal = 18.dp, vertical = 14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.White.copy(alpha = 0.16f),
                                                    Color.White.copy(alpha = 0.06f)
                                                )
                                            )
                                        )
                                        .border(
                                            width = 1.dp,
                                            brush = Brush.verticalGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.48f),
                                                    Color.White.copy(alpha = 0.14f),
                                                    StadiumTurfEmerald.copy(alpha = 0.28f)
                                                )
                                            ),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable(enabled = !isSigningIn, onClick = onContinueAsGuest)
                                        .testTag("auth_guest_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Subtle top glass sheen
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .fillMaxWidth()
                                            .height(20.dp)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        Color.White.copy(alpha = 0.16f),
                                                        Color.Transparent
                                                    )
                                                )
                                            )
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ConfirmationNumber,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.92f),
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "ورود به‌عنوان مهمان",
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun StadiumFloodlightSweep(
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val beamProgress: Float = if (animate) {
        val transition = rememberInfiniteTransition(label = "stadiumFloodlights")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "floodlightPhase"
        )
        value
    } else {
        0.5f
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val leftBeamEndX = w * (0.36f + 0.14f * beamProgress)
        val rightBeamEndX = w * (0.64f - 0.14f * beamProgress)

        val leftBeam = Path().apply {
            moveTo(0f, h * 0.16f)
            lineTo(leftBeamEndX, h * 0.68f)
            lineTo(leftBeamEndX - w * 0.24f, h * 0.68f)
            close()
        }
        drawPath(
            path = leftBeam,
            brush = Brush.verticalGradient(
                colors = listOf(
                    BeinVioletBright.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                startY = h * 0.16f,
                endY = h * 0.68f
            )
        )

        val rightBeam = Path().apply {
            moveTo(w, h * 0.16f)
            lineTo(rightBeamEndX + w * 0.24f, h * 0.68f)
            lineTo(rightBeamEndX, h * 0.68f)
            close()
        }
        drawPath(
            path = rightBeam,
            brush = Brush.verticalGradient(
                colors = listOf(
                    BroadcastCyan.copy(alpha = 0.15f),
                    Color.Transparent
                ),
                startY = h * 0.16f,
                endY = h * 0.68f
            )
        )
    }
}

@Composable
private fun MatchdayTicketNotchDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.height(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midY = size.height / 2f
            val notchRadius = 9.dp.toPx()

            // Dashed ticket tear line
            drawLine(
                color = Color.White.copy(alpha = 0.20f),
                start = Offset(notchRadius + 6.dp.toPx(), midY),
                end = Offset(size.width - notchRadius - 6.dp.toPx(), midY),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 9f), 0f)
            )

            // Left & right concave stadium ticket notches
            drawCircle(
                color = StadiumNightObsidian,
                radius = notchRadius,
                center = Offset(0f, midY)
            )
            drawCircle(
                color = BroadcastCyan.copy(alpha = 0.26f),
                radius = notchRadius,
                center = Offset(0f, midY),
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = StadiumNightObsidian,
                radius = notchRadius,
                center = Offset(size.width, midY)
            )
            drawCircle(
                color = BroadcastCyan.copy(alpha = 0.26f),
                radius = notchRadius,
                center = Offset(size.width, midY),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Mini football emblem centered on the perforation seam
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(StadiumTicketGlass)
                .border(0.8.dp, BroadcastCyan.copy(alpha = 0.36f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SportsSoccer,
                contentDescription = null,
                tint = BroadcastCyan,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun AuthModeTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else Color.White.copy(alpha = 0.62f),
        animationSpec = tween(160),
        label = "authModeTabText"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (selected) {
                    Modifier
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.28f),
                                    Color.White.copy(alpha = 0.12f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.62f),
                                    BroadcastCyan.copy(alpha = 0.24f)
                                )
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else Color.White.copy(alpha = 0.56f),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                color = textColor
            )
        }
    }
}

/**
 * In-app Account & Profile Bottom Sheet accessible anytime from the Top Bar.
 * Supports picking a custom profile photo via zero-permission Android Photo Picker,
 * choosing an avatar preset, editing display name, Google Sign-In, and Sign Out.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserAccountSheet(
    currentUser: FirebaseUser?,
    chatNickname: String,
    selectedAvatarId: String,
    profilePhotoPath: String,
    onSelectAvatar: (String) -> Unit,
    onPickProfilePhoto: (Uri) -> Unit,
    onRemoveProfilePhoto: () -> Unit,
    isSigningIn: Boolean,
    authError: String?,
    onGoogleSignIn: () -> Unit,
    onSaveNickname: (String) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    var nickInput by remember(chatNickname) { mutableStateOf(chatNickname) }
    val hasCustomPhoto = profilePhotoPath.isNotBlank()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                onPickProfilePhoto(uri)
            }
        }
    )

    val launchGalleryPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (isDark) Color(0xFF131122) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("user_account_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (currentUser != null) {
                val resolvedName = chatNickname.ifBlank {
                    currentUser.displayName?.takeIf { it.isNotBlank() } ?: "کاربر beIN"
                }
                val initial = resolvedName.firstOrNull()?.uppercaseChar()?.toString() ?: "B"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EditableProfileAvatarBox(
                        avatarId = selectedAvatarId,
                        profilePhotoPath = profilePhotoPath,
                        fallbackInitial = initial,
                        onClick = launchGalleryPicker
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = resolvedName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = PlCyanAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        val email = currentUser.email.orEmpty()
                        if (email.isNotBlank()) {
                            Text(
                                text = email,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                ProfilePhotoActionRow(
                    hasCustomPhoto = hasCustomPhoto,
                    onPickPhoto = launchGalleryPicker,
                    onRemovePhoto = onRemoveProfilePhoto
                )

                UserAvatarPickerRow(
                    selectedAvatarId = if (hasCustomPhoto) null else selectedAvatarId,
                    onSelectAvatar = onSelectAvatar,
                    label = "یا انتخاب آواتار آماده"
                )

                // Editable Live Chat Display Name
                OutlinedTextField(
                    value = nickInput,
                    onValueChange = { if (it.length <= 40) nickInput = it },
                    singleLine = true,
                    label = { Text("نام نمایشی در چت زنده") },
                    placeholder = {
                        Text(currentUser.displayName?.takeIf { it.isNotBlank() } ?: "نام دلخواه…")
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_nickname_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveNickname(nickInput)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) BeinViolet else PlPlum,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("account_save_nickname_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ذخیره",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("account_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            tint = LiveCrimson,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "خروج",
                            fontWeight = FontWeight.Bold,
                            color = LiveCrimson
                        )
                    }
                }
            } else {
                // Guest Profile State
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EditableProfileAvatarBox(
                        avatarId = selectedAvatarId,
                        profilePhotoPath = profilePhotoPath,
                        fallbackInitial = "م",
                        onClick = launchGalleryPicker
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "کاربر مهمان",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "برای ارسال پیام در چت با گوگل وارد شو",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ProfilePhotoActionRow(
                    hasCustomPhoto = hasCustomPhoto,
                    onPickPhoto = launchGalleryPicker,
                    onRemovePhoto = onRemoveProfilePhoto
                )

                UserAvatarPickerRow(
                    selectedAvatarId = if (hasCustomPhoto) null else selectedAvatarId,
                    onSelectAvatar = onSelectAvatar,
                    label = "یا انتخاب آواتار آماده"
                )

                if (!authError.isNullOrBlank()) {
                    Text(
                        text = authError,
                        style = MaterialTheme.typography.labelSmall,
                        color = LiveCrimson,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = onGoogleSignIn,
                    enabled = !isSigningIn,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDark) BeinViolet else PlPlum,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("account_google_sign_in_button")
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Login,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ورود یا ثبت‌نام با گوگل",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun EditableProfileAvatarBox(
    avatarId: String,
    profilePhotoPath: String,
    fallbackInitial: String,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("account_avatar_photo_trigger"),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.size(56.dp)) {
            UserAvatarBadge(
                avatarId = avatarId,
                size = 56.dp,
                customPhotoPath = profilePhotoPath,
                fallbackInitial = fallbackInitial
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(21.dp)
                    .clip(CircleShape)
                    .background(if (isDark) BroadcastCyan else BeinViolet)
                    .border(1.5.dp, if (isDark) Color(0xFF131122) else Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoCamera,
                    contentDescription = "انتخاب عکس پروفایل",
                    tint = if (isDark) Color(0xFF061520) else Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun ProfilePhotoActionRow(
    hasCustomPhoto: Boolean,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = onPickPhoto,
            shape = RoundedCornerShape(13.dp),
            border = BorderStroke(
                1.dp,
                if (isDark) BroadcastCyan.copy(alpha = 0.45f)
                else BeinViolet.copy(alpha = 0.45f)
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("account_pick_photo_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.AddPhotoAlternate,
                contentDescription = null,
                tint = if (isDark) BroadcastCyan else BeinViolet,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (hasCustomPhoto) "تغییر عکس پروفایل" else "انتخاب عکس پروفایل",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (hasCustomPhoto) {
            OutlinedButton(
                onClick = onRemovePhoto,
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.45f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("account_remove_photo_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "حذف عکس پروفایل",
                    tint = LiveCrimson,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
