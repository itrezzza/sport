package com.example.ui.components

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.MatchSummary
import com.example.data.network.SportsRepository
import com.example.ui.theme.LiveCrimson
import kotlin.math.abs

/**
 * Classic Premier League (2016–2023) TV Broadcast Scoreboard palette tokens.
 * Exact reference styling: Deep PL Purple (#38003C) team wings, Neon Mint (#1FF08B) center score block,
 * Pure White (#FFFFFF) flush lower clock block, and vibrant outer vertical club kit bars.
 */
internal val PlPlum = Color(0xFF38003C)
internal val PlPlumDeep = Color(0xFF28002C)
internal val PlVoltYellow = Color(0xFFEBF928)
internal val PlCyanAccent = Color(0xFF00FF85)

private val PlClassicWingPurple = Color(0xFF38003C)
private val PlClassicScoreMint = Color(0xFF1FF08B)
private val PlClassicClockWhite = Color(0xFFFFFFFF)
private val PlClassicMagenta = Color(0xFFE90052)

@Immutable
internal data class TeamKitPalette(
    val id: String,
    val primary: Color,
    val chevron: Color,
    val contentOnPrimary: Color,
    val isLightWing: Boolean = false
)

private val KitRoyalBlue = TeamKitPalette(
    id = "royal_blue",
    primary = Color(0xFF1428A0),
    chevron = Color(0xFF8C1440),
    contentOnPrimary = Color.White
)
private val KitCrimson = TeamKitPalette(
    id = "crimson",
    primary = Color(0xFFC8102E),
    chevron = Color(0xFF6B0718),
    contentOnPrimary = Color.White
)
private val KitVoltYellow = TeamKitPalette(
    id = "volt_yellow",
    primary = PlVoltYellow,
    chevron = Color(0xFF1D1A12),
    contentOnPrimary = Color(0xFF16041E),
    isLightWing = true
)
private val KitSkyBlue = TeamKitPalette(
    id = "sky_blue",
    primary = Color(0xFF2B8AD4),
    chevron = Color(0xFF103F73),
    contentOnPrimary = Color.White
)
private val KitIceWhite = TeamKitPalette(
    id = "ice_white",
    primary = Color(0xFFEFF4FA),
    chevron = Color(0xFF37003C),
    contentOnPrimary = Color(0xFF16041E),
    isLightWing = true
)
private val KitBlaugrana = TeamKitPalette(
    id = "blaugrana",
    primary = Color(0xFF15348C),
    chevron = Color(0xFFA50044),
    contentOnPrimary = Color.White
)
private val KitParisNavy = TeamKitPalette(
    id = "paris_navy",
    primary = Color(0xFF0E214F),
    chevron = Color(0xFFD91A32),
    contentOnPrimary = Color.White
)
private val KitEmerald = TeamKitPalette(
    id = "emerald",
    primary = Color(0xFF0B7A4B),
    chevron = Color(0xFF054228),
    contentOnPrimary = Color.White
)
private val KitClaret = TeamKitPalette(
    id = "claret",
    primary = Color(0xFF6E1636),
    chevron = Color(0xFF47B5E6),
    contentOnPrimary = Color.White
)
private val KitCarbon = TeamKitPalette(
    id = "carbon",
    primary = Color(0xFF1E2430),
    chevron = Color(0xFF4B5568),
    contentOnPrimary = Color.White
)
private val KitTeal = TeamKitPalette(
    id = "teal",
    primary = Color(0xFF0B6E78),
    chevron = Color(0xFF063E45),
    contentOnPrimary = Color.White
)
private val KitViolet = TeamKitPalette(
    id = "violet",
    primary = Color(0xFF5A22B5),
    chevron = Color(0xFF310B6E),
    contentOnPrimary = Color.White
)

private val FallbackBroadcastKits = listOf(
    KitRoyalBlue,
    KitCrimson,
    KitEmerald,
    KitParisNavy,
    KitTeal,
    KitSkyBlue,
    KitClaret,
    KitViolet
)

internal fun resolveTeamKitPalette(teamName: String): TeamKitPalette {
    val n = teamName.trim().lowercase()
    return when {
        n.contains("پرسپولیس") || n.contains("تراکتور") || n.contains("فولاد") ||
            n.contains("آرسنال") || n.contains("arsenal") ||
            n.contains("لیورپول") || n.contains("liverpool") ||
            n.contains("منچستر یونایتد") || n.contains("manchester united") || n.contains("man utd") ||
            n.contains("بایرن") || n.contains("bayern") ||
            n.contains("میلان") && !n.contains("اینتر") || n.contains("ac milan") ||
            n.contains("اتلتیکو") || n.contains("atletico") ||
            n.contains("بنفیکا") || n.contains("benfica") ||
            n.contains("رم") && !n.contains("پالرمو") || n.contains("roma") -> KitCrimson

        n.contains("بارسلونا") || n.contains("barcelona") -> KitBlaugrana

        n.contains("پاری") || n.contains("psg") || n.contains("paris") -> KitParisNavy

        n.contains("استقلال") || n.contains("چلسی") || n.contains("chelsea") ||
            n.contains("اینتر") || n.contains("inter") ||
            n.contains("اورتون") || n.contains("everton") ||
            n.contains("ناپولی") || n.contains("napoli") ||
            n.contains("پورتو") || n.contains("porto") ||
            n.contains("آتالانتا") || n.contains("atalanta") ||
            n.contains("الهلال") || n.contains("al hilal") ||
            n.contains("کریستال") || n.contains("crystal palace") -> KitRoyalBlue

        n.contains("منچستر سیتی") || n.contains("manchester city") || n.contains("man city") ||
            n.contains("لاتزیو") || n.contains("lazio") ||
            n.contains("مارسی") || n.contains("marseille") ||
            n.contains("ملوان") || n.contains("نساجی") -> KitSkyBlue

        n.contains("سپاهان") || n.contains("دورتموند") || n.contains("dortmund") ||
            n.contains("ویارئال") || n.contains("villarreal") ||
            n.contains("النصر") || n.contains("al nassr") ||
            n.contains("فجر") || n.contains("ولورهمپتون") || n.contains("wolves") -> KitVoltYellow

        n.contains("رئال") || n.contains("real madrid") ||
            n.contains("تاتنهام") || n.contains("tottenham") ||
            n.contains("والنسیا") || n.contains("valencia") ||
            n.contains("آژاکس") || n.contains("ajax") ||
            n.contains("لیدز") || n.contains("leeds") ||
            n.contains("سویا") || n.contains("sevilla") -> KitIceWhite

        n.contains("ذوب") || n.contains("گل‌گهر") || n.contains("گل گهر") ||
            n.contains("شمس") || n.contains("آلومینیوم") ||
            n.contains("اسپورتینگ") || n.contains("sporting") ||
            n.contains("سلتیک") || n.contains("celtic") ||
            n.contains("بتیس") || n.contains("betis") ||
            n.contains("الاهلی") || n.contains("al ahli") -> KitEmerald

        n.contains("استون ویلا") || n.contains("aston villa") ||
            n.contains("وستهام") || n.contains("west ham") ||
            n.contains("برنلی") || n.contains("burnley") -> KitClaret

        n.contains("یوونتوس") || n.contains("juventus") ||
            n.contains("نیوکاسل") || n.contains("newcastle") ||
            n.contains("پیکان") -> KitCarbon

        n.contains("فیورنتینا") || n.contains("fiorentina") -> KitViolet

        else -> {
            val idx = abs(n.hashCode()) % FallbackBroadcastKits.size
            FallbackBroadcastKits[idx]
        }
    }
}

/**
 * Ensures opposing teams never render with the same wing color (simulating TV away kits).
 */
internal fun resolveMatchKitPair(hostName: String, guestName: String): Pair<TeamKitPalette, TeamKitPalette> {
    val hostKit = resolveTeamKitPalette(hostName)
    val rawGuestKit = resolveTeamKitPalette(guestName)
    if (hostKit.id != rawGuestKit.id) return hostKit to rawGuestKit
    val awayKit = when (hostKit.id) {
        KitCrimson.id -> KitVoltYellow
        KitRoyalBlue.id -> KitVoltYellow
        KitVoltYellow.id -> KitRoyalBlue
        KitIceWhite.id -> KitParisNavy
        KitEmerald.id -> KitIceWhite
        else -> KitVoltYellow
    }
    return hostKit to awayKit
}

@Immutable
private data class CompetitionBadgeSpec(
    val code: String,
    val bgColor: Color,
    val ringColor: Color,
    val textColor: Color = Color.White
)

private val FallbackCompetitionColors = listOf(
    Color(0xFF37003C), // PL Plum
    Color(0xFF0E1E5B), // UEFA Midnight
    Color(0xFF0A6B46), // Emerald Pitch
    Color(0xFFB31B34), // Crimson Cup
    Color(0xFF134E8E), // Royal League Blue
    Color(0xFF5B21B6), // Violet Cup
    Color(0xFF0E6470), // Teal Trophy
    Color(0xFF7C2D12)  // Deep Terracotta
)

private fun resolveCompetitionBadgeSpec(leagueTitle: String, sportId: Int): CompetitionBadgeSpec? {
    val clean = leagueTitle.trim()
    if (clean.isBlank()) return null
    val n = clean.lowercase()

    return when {
        n.contains("لیگ برتر انگلیس") || n.contains("پریمیر لیگ") || n.contains("premier league") ->
            CompetitionBadgeSpec("PL", PlPlum, PlCyanAccent)

        n.contains("قهرمانان اروپا") || n.contains("champions league") || n.contains("ucl") ->
            CompetitionBadgeSpec("UCL", Color(0xFF0E1E5B), Color(0xFFE2E8F0))

        n.contains("لیگ اروپا") || n.contains("europa league") || n.contains("uel") ->
            CompetitionBadgeSpec("UEL", Color(0xFF18181F), Color(0xFFF37021))

        n.contains("کنفرانس") || n.contains("conference") ->
            CompetitionBadgeSpec("UEC", Color(0xFF0F2418), Color(0xFF00BE14))

        n.contains("لالیگا") || n.contains("لا لیگا") || n.contains("la liga") || n.contains("اسپانیا") ->
            CompetitionBadgeSpec("LL", Color(0xFFE63946), Color.White)

        n.contains("سری آ") || n.contains("سری ا") || n.contains("serie a") || n.contains("ایتالیا") ->
            CompetitionBadgeSpec("SA", Color(0xFF0077C8), Color(0xFF90E0EF))

        n.contains("بوندسلیگا") || n.contains("بوندس‌لیگا") || n.contains("bundesliga") || n.contains("آلمان") ->
            CompetitionBadgeSpec("BL", Color(0xFFD20515), Color.White)

        n.contains("لیگ یک فرانسه") || n.contains("لیگ ۱ فرانسه") || n.contains("ligue 1") || n.contains("فرانسه") ->
            CompetitionBadgeSpec("L1", Color(0xFF091C3E), Color(0xFF00D2FF))

        n.contains("خلیج فارس") || n.contains("لیگ برتر ایران") || (n.contains("لیگ برتر") && !n.contains("انگلیس")) ->
            CompetitionBadgeSpec("ایران", Color(0xFF0A7A4B), Color(0xFFF5C451))

        n.contains("آزادگان") || n.contains("دسته یک") || n.contains("دسته ۱") ->
            CompetitionBadgeSpec("د۱", Color(0xFF0B6E78), Color.White)

        n.contains("نخبگان آسیا") || n.contains("قهرمانان آسیا") || n.contains("آسیا") || n.contains("afc") ->
            CompetitionBadgeSpec("AFC", Color(0xFF0038A8), Color(0xFFF5C451))

        n.contains("عربستان") || n.contains("روشن") || n.contains("saudi") ->
            CompetitionBadgeSpec("SPL", Color(0xFF006C35), Color(0xFFF5C451))

        n.contains("جام حذفی") || n.contains("حذفی") || n.contains("fa cup") || n.contains("کوپا دل") ||
            n.contains("کوپا ایتالیا") || n.contains("پوکال") || n.contains("کارابائو") || n.contains("اتحادیه") ->
            CompetitionBadgeSpec("جام", Color(0xFF4C1D95), Color(0xFFF5C451))

        n.contains("جام جهانی") || n.contains("world cup") ->
            CompetitionBadgeSpec("WC", Color(0xFF0C4A6E), Color(0xFFF5C451))

        n.contains("یورو") || n.contains("euro") ->
            CompetitionBadgeSpec("EUR", Color(0xFF1D4ED8), PlVoltYellow)

        n.contains("ملت") || n.contains("nations league") ->
            CompetitionBadgeSpec(if (sportId == 2) "VNL" else "UNL", Color(0xFF1E3A8A), PlCyanAccent)

        n.contains("هلند") || n.contains("اردیویژه") || n.contains("eredivisie") ->
            CompetitionBadgeSpec("ERE", Color(0xFFEA580C), Color.White)

        n.contains("پرتغال") || n.contains("portugal") ->
            CompetitionBadgeSpec("LP", Color(0xFF14532D), Color(0xFFFACC15))

        n.contains("ترکیه") || n.contains("سوپرلیگ ترکیه") || n.contains("super lig") ->
            CompetitionBadgeSpec("SL", Color(0xFFB91C1C), Color.White)

        n.contains("آمریکا") || n.contains("mls") ->
            CompetitionBadgeSpec("MLS", Color(0xFF1E293B), Color(0xFFEF4444))

        n.contains("برزیل") || n.contains("brazil") ->
            CompetitionBadgeSpec("BRA", Color(0xFF15803D), PlVoltYellow)

        n.contains("آرژانتین") || n.contains("argentina") ->
            CompetitionBadgeSpec("ARG", Color(0xFF0284C7), Color.White)

        n.contains("nba") ->
            CompetitionBadgeSpec("NBA", Color(0xFF1D428A), Color(0xFFC8102E))

        n.contains("یورولیگ") || n.contains("euroleague") ->
            CompetitionBadgeSpec("EL", Color(0xFFEA580C), Color.White)

        n.contains("دوستانه") || n.contains("friendly") ->
            CompetitionBadgeSpec("INT", Color(0xFF334155), PlCyanAccent)

        else -> {
            val stopWords = setOf(
                "لیگ", "مسابقات", "رقابت‌های", "رقابتهای", "جام", "فوتبال",
                "والیبال", "بسکتبال", "فوتسال", "برتر", "دسته", "اول", "دوم",
                "the", "league", "cup", "of", "pro"
            )
            val tokens = clean
                .replace("·", " ")
                .replace("-", " ")
                .replace("ـ", " ")
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
            val meaningful = tokens.firstOrNull { it.lowercase() !in stopWords } ?: tokens.firstOrNull().orEmpty()
            val latinLetters = meaningful.filter { it in 'A'..'Z' || it in 'a'..'z' }
            val code = when {
                latinLetters.length >= 2 -> latinLetters.take(3).uppercase()
                meaningful.length >= 2 -> meaningful.take(2)
                meaningful.isNotEmpty() -> meaningful
                else -> when (sportId) {
                    2 -> "VL"
                    3 -> "BK"
                    4 -> "FT"
                    else -> "LG"
                }
            }
            val bg = FallbackCompetitionColors[abs(n.hashCode()) % FallbackCompetitionColors.size]
            CompetitionBadgeSpec(code = code, bgColor = bg, ringColor = Color.White)
        }
    }
}

/**
 * Renders the real league/competition logo from the API inside a crisp broadcast emblem badge,
 * falling back to a distinct per-competition emblem (never a repeated generic football icon).
 */
@Composable
fun LeagueCompetitionBadge(
    leagueTitle: String,
    leagueLogoUrl: String,
    sportId: Int,
    size: Dp,
    borderWidth: Dp = 1.6.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { (size.roundToPx() * 2).coerceIn(48, 160) }
    var imageLoaded by remember(leagueLogoUrl) { mutableStateOf(false) }

    val imageRequest = remember(leagueLogoUrl, sizePx, context) {
        if (leagueLogoUrl.isBlank()) null
        else ImageRequest.Builder(context)
            .data(leagueLogoUrl)
            .size(sizePx, sizePx)
            .crossfade(false)
            .memoryCacheKey("league_${leagueLogoUrl}_$sizePx")
            .diskCacheKey(leagueLogoUrl)
            .build()
    }

    val spec = remember(leagueTitle, sportId) {
        resolveCompetitionBadgeSpec(leagueTitle, sportId)
    }

    val badgeBg = when {
        imageLoaded && imageRequest != null -> Color(0xFFF8FAFC)
        spec != null -> spec.bgColor
        else -> PlPlum
    }
    val badgeRing = when {
        imageLoaded && imageRequest != null -> PlPlum
        spec != null -> spec.ringColor
        else -> Color.White
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(badgeBg)
            .border(borderWidth, badgeRing, CircleShape)
            .semantics {
                if (leagueTitle.isNotBlank()) {
                    contentDescription = leagueTitle
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (!imageLoaded || imageRequest == null) {
            if (spec != null) {
                val fontSizeSp = when {
                    size >= 34.dp && spec.code.length <= 2 -> 11.5.sp
                    size >= 34.dp -> 9.5.sp
                    size >= 26.dp && spec.code.length <= 2 -> 9.sp
                    size >= 26.dp && spec.code.length == 3 -> 7.8.sp
                    size >= 26.dp -> 7.sp
                    spec.code.length <= 2 -> 7.5.sp
                    else -> 6.5.sp
                }
                Text(
                    text = spec.code,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = fontSizeSp,
                        lineHeight = fontSizeSp,
                        letterSpacing = (-0.3).sp
                    ),
                    fontWeight = FontWeight.Black,
                    color = spec.textColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false
                )
            } else {
                SportCategoryGlyph(
                    sportId = sportId,
                    tint = Color.White,
                    size = size * 0.5f
                )
            }
        }

        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = leagueTitle.ifBlank { null },
                contentScale = ContentScale.Fit,
                onSuccess = { imageLoaded = true },
                onError = { imageLoaded = false },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (size >= 32.dp) 4.dp else 3.dp)
            )
        }
    }
}

/**
 * Returns a vivid, high-contrast vertical club kit stripe color that pops crisply
 * on the Deep PL Purple (#38003C) team wings (matching the classic LIV red / WOL gold bars).
 */
private fun resolveClassicKitStripeOnPurple(kit: TeamKitPalette): Color = when (kit.id) {
    KitCrimson.id -> Color(0xFFE30613)
    KitVoltYellow.id -> Color(0xFFFDB913)
    KitIceWhite.id -> Color(0xFFFFFFFF)
    KitRoyalBlue.id -> Color(0xFF1D63FF)
    KitBlaugrana.id -> Color(0xFFC8102E)
    KitSkyBlue.id -> Color(0xFF48B5FF)
    KitParisNavy.id -> Color(0xFFE11D48)
    KitCarbon.id -> Color(0xFFE2E8F0)
    KitClaret.id -> Color(0xFF5BC0EB)
    KitViolet.id -> Color(0xFFA855F7)
    else -> kit.primary
}

/**
 * Classic Premier League TV Broadcast Scoreboard Row matching the iconic reference graphic:
 *                          ┌────┐
 *                          │ LG │                           <- League emblem crowning top center
 *  ┌──┬────────────────────┼────┼────────────────────┬──┐
 *  │▌ │  Host Name [Logo]  │ ۲ - ۱ │  [Logo] Guest   │ ▐│   <- 42dp bar: Kit stripe + #38003C purple wings (white text) + #1FF08B mint score box (#38003C digits)
 *  └──┴────────────────────┼───────┼─────────────────┴──┘
 *                          │ ۶۸′ 🔔│                        <- 26dp pure white #FFFFFF flush lower clock block (#38003C bold text + bell)
 *                          └───────┘
 */
@Composable
fun PremierLeagueBroadcastMatchRow(
    match: MatchSummary,
    sportId: Int,
    isWatched: Boolean,
    onClick: () -> Unit,
    onToggleWatch: () -> Unit,
    modifier: Modifier = Modifier,
    leagueTitle: String = "",
    leagueLogoUrl: String = ""
) {
    val hostGoals = match.goals?.host
    val guestGoals = match.goals?.guest
    val isFinished = !match.isLive && hostGoals != null && guestGoals != null
    val hasScores = match.isLive || isFinished
    val hostWins = isFinished && hostGoals!! > guestGoals!!
    val guestWins = isFinished && guestGoals!! > hostGoals!!

    val (hostKit, guestKit) = remember(match.host.name, match.guest.name) {
        resolveMatchKitPair(match.host.name, match.guest.name)
    }
    val hostScoreDisplay = remember(hostGoals) {
        hostGoals?.let { SportsRepository.toPersianDigits(it) } ?: "۰"
    }
    val guestScoreDisplay = remember(guestGoals) {
        guestGoals?.let { SportsRepository.toPersianDigits(it) } ?: "۰"
    }

    val centerBlockWidth = 104.dp
    val barShape = RoundedCornerShape(2.dp)
    val clockShape = RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp)
            .testTag("score_card_${match.id}"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Main 42dp Scoreboard Bar: [Kit Stripe] [Deep Purple Wing] [Neon Mint Score Box] [Deep Purple Wing] [Kit Stripe]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .shadow(
                        elevation = 3.dp,
                        shape = barShape,
                        ambientColor = Color.Black.copy(alpha = 0.35f),
                        spotColor = Color.Black.copy(alpha = 0.40f)
                    )
                    .clip(barShape)
                    .drawBehind {
                        drawClassicPremierLeagueScoreboardBar(
                            hostKit = hostKit,
                            guestKit = guestKit,
                            isRtl = layoutDirection == LayoutDirection.Rtl,
                            centerCoreWidth = centerBlockWidth,
                            kitBarWidth = 5.5.dp
                        )
                    }
                    .clickable(onClick = onClick)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Host Deep Purple Wing (Start / Right in RTL)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(start = 10.dp, end = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = match.host.name,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                letterSpacing = (-0.1).sp
                            ),
                            fontWeight = if (guestWins) FontWeight.SemiBold else FontWeight.Black,
                            color = if (guestWins) Color.White.copy(alpha = 0.65f) else Color.White,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        TeamLogo(
                            logoUrl = match.host.logoUrl,
                            teamName = match.host.name,
                            size = 20.dp,
                            highlightBorder = false
                        )
                    }

                    // Center Neon Mint Green Score Block (#1FF08B) with Bold Deep Purple (#38003C) Score
                    Box(
                        modifier = Modifier
                            .width(centerBlockWidth)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hasScores) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                ClassicPlScoreDigit(
                                    scoreText = hostScoreDisplay,
                                    isLive = match.isLive,
                                    isDimmed = guestWins,
                                    fontSize = 21.sp
                                )
                                Text(
                                    text = "-",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 19.sp,
                                        lineHeight = 19.sp
                                    ),
                                    fontWeight = FontWeight.Black,
                                    color = PlClassicWingPurple
                                )
                                ClassicPlScoreDigit(
                                    scoreText = guestScoreDisplay,
                                    isLive = match.isLive,
                                    isDimmed = hostWins,
                                    fontSize = 21.sp
                                )
                            }
                        } else {
                            Text(
                                text = "VS",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 15.sp,
                                    letterSpacing = 1.2.sp
                                ),
                                fontWeight = FontWeight.Black,
                                color = PlClassicWingPurple
                            )
                        }
                    }

                    // Guest Deep Purple Wing (End / Left in RTL)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(start = 6.dp, end = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.Start),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TeamLogo(
                            logoUrl = match.guest.logoUrl,
                            teamName = match.guest.name,
                            size = 20.dp,
                            highlightBorder = false
                        )
                        Text(
                            text = match.guest.name,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                letterSpacing = (-0.1).sp
                            ),
                            fontWeight = if (hostWins) FontWeight.SemiBold else FontWeight.Black,
                            color = if (hostWins) Color.White.copy(alpha = 0.65f) else Color.White,
                            textAlign = TextAlign.Start,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }

            // 2. Flush Pure White (#FFFFFF) Lower Clock Block — exact same width as the green score block!
            Row(
                modifier = Modifier
                    .width(centerBlockWidth)
                    .height(26.dp)
                    .shadow(
                        elevation = 2.dp,
                        shape = clockShape,
                        ambientColor = Color.Black.copy(alpha = 0.20f),
                        spotColor = Color.Black.copy(alpha = 0.25f)
                    )
                    .clip(clockShape)
                    .background(PlClassicClockWhite)
                    .border(0.6.dp, PlClassicWingPurple.copy(alpha = 0.16f), clockShape),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(onClick = onClick)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        match.isLive -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                LivePulseIndicator(color = PlClassicMagenta, size = 5.dp)
                                Text(
                                    text = match.liveTime.ifBlank { "زنده" },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.5.sp,
                                        lineHeight = 14.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    fontWeight = FontWeight.Black,
                                    color = PlClassicWingPurple,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        isFinished -> {
                            Text(
                                text = "پایان",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.5.sp,
                                    lineHeight = 14.sp
                                ),
                                fontWeight = FontWeight.Black,
                                color = PlClassicWingPurple.copy(alpha = 0.85f),
                                maxLines = 1
                            )
                        }
                        else -> {
                            Text(
                                text = match.time.ifBlank { "– : –" },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.5.sp,
                                    lineHeight = 14.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                fontWeight = FontWeight.Black,
                                color = PlClassicWingPurple,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Crisp integrated notification bell inside the flush white clock box
                if (match.id.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(14.dp)
                            .background(PlClassicWingPurple.copy(alpha = 0.16f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(30.dp)
                            .background(
                                if (isWatched) PlClassicMagenta.copy(alpha = 0.10f) else Color.Transparent
                            )
                            .clickable(
                                role = Role.Switch,
                                onClick = onToggleWatch
                            )
                            .testTag("watch_match_${match.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isWatched) Icons.Rounded.NotificationsActive
                            else Icons.Outlined.NotificationsNone,
                            contentDescription = stringResource(R.string.cd_match_notifications),
                            tint = if (isWatched) PlClassicMagenta else PlClassicWingPurple.copy(alpha = 0.82f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // 3. Competition / League Emblem crowning the top center of the green score box
        LeagueCompetitionBadge(
            leagueTitle = leagueTitle,
            leagueLogoUrl = leagueLogoUrl,
            sportId = sportId,
            size = 22.dp,
            borderWidth = 1.3.dp,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

/**
 * Bold Deep PL Purple (#38003C) tabular score numeral rendered on the Neon Mint Green (#1FF08B) center score block.
 */
@Composable
private fun ClassicPlScoreDigit(
    scoreText: String,
    isLive: Boolean,
    isDimmed: Boolean = false,
    fontSize: androidx.compose.ui.unit.TextUnit = 21.sp
) {
    val digitColor = if (isDimmed) PlClassicWingPurple.copy(alpha = 0.62f) else PlClassicWingPurple
    if (isLive) {
        RollingScoreText(
            text = scoreText,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = fontSize,
                lineHeight = fontSize,
                fontFeatureSettings = "tnum"
            ),
            fontWeight = FontWeight.Black,
            color = digitColor
        )
    } else {
        Text(
            text = scoreText,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = fontSize,
                lineHeight = fontSize,
                fontFeatureSettings = "tnum"
            ),
            fontWeight = FontWeight.Black,
            color = digitColor,
            maxLines = 1
        )
    }
}

/**
 * Draws the exact Classic Premier League reference scoreboard bar:
 * - Solid Deep PL Purple (#38003C) left and right team wings
 * - Sharp vertical club kit color stripes on the outer left and right edges
 * - Solid Neon Mint Green (#1FF08B) center score block
 */
internal fun DrawScope.drawClassicPremierLeagueScoreboardBar(
    hostKit: TeamKitPalette,
    guestKit: TeamKitPalette,
    isRtl: Boolean,
    centerCoreWidth: Dp,
    kitBarWidth: Dp = 5.5.dp,
    cornerRadius: Dp = 2.dp
) {
    val w = size.width
    val h = size.height
    val midX = w / 2f

    val leftKit = if (isRtl) guestKit else hostKit
    val rightKit = if (isRtl) hostKit else guestKit
    val leftBarColor = resolveClassicKitStripeOnPurple(leftKit)
    val rightBarColor = resolveClassicKitStripeOnPurple(rightKit)

    val r = cornerRadius.toPx()
    val barPath = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(0f, 0f, w, h),
                cornerRadius = CornerRadius(r, r)
            )
        )
    }

    clipPath(barPath) {
        // 1. Solid Deep PL Purple (#38003C) background across both team wings
        drawRect(
            color = PlClassicWingPurple,
            topLeft = Offset.Zero,
            size = Size(w, h)
        )

        // 2. Sharp outer vertical club kit color bars
        val barW = kitBarWidth.toPx()
        drawRect(
            color = leftBarColor,
            topLeft = Offset.Zero,
            size = Size(barW, h)
        )
        drawRect(
            color = rightBarColor,
            topLeft = Offset(w - barW, 0f),
            size = Size(barW, h)
        )

        // 3. Solid Neon Mint Green (#1FF08B) center score block
        val coreW = centerCoreWidth.toPx().coerceAtMost(w * 0.6f)
        val coreLeft = midX - coreW / 2f
        drawRect(
            color = PlClassicScoreMint,
            topLeft = Offset(coreLeft, 0f),
            size = Size(coreW, h)
        )
    }
}

/**
 * Legacy helper retained for binary/source compatibility; delegates to the classic PL scoreboard bar.
 */
internal fun DrawScope.drawPremierLeagueBroadcastBar(
    hostKit: TeamKitPalette,
    guestKit: TeamKitPalette,
    isRtl: Boolean
) {
    drawClassicPremierLeagueScoreboardBar(
        hostKit = hostKit,
        guestKit = guestKit,
        isRtl = isRtl,
        centerCoreWidth = 104.dp
    )
}

/**
 * Draws a single-wing Premier League 2026 TV Studio Broadcast Bar (for non-match shows & individual sports)
 * using deep PL Plum with signature twin diagonal chevron speed wedges and glossy specular top sheen.
 */
internal fun DrawScope.drawPremierLeagueStudioBar(
    isLive: Boolean = false,
    isActive: Boolean = false
) {
    val w = size.width
    val h = size.height
    val barPath = Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(0f, 0f, w, h),
                topLeft = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
                topRight = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
                bottomLeft = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                bottomRight = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        )
    }

    clipPath(barPath) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    PlPlumDeep,
                    PlPlum,
                    Color(0xFF4D0B5C),
                    PlPlumDeep
                )
            ),
            topLeft = Offset.Zero,
            size = Size(w, h)
        )

        val accentWedgeColor = when {
            isActive -> PlCyanAccent.copy(alpha = 0.28f)
            isLive -> LiveCrimson.copy(alpha = 0.34f)
            else -> Color(0xFF963CFF).copy(alpha = 0.35f)
        }
        val secondaryWedgeColor = Color(0xFF7B22C8).copy(alpha = 0.32f)

        val wedge1 = Path().apply {
            moveTo(w * 0.64f, 0f)
            lineTo(w * 0.78f, 0f)
            lineTo(w * 0.70f, h)
            lineTo(w * 0.56f, h)
            close()
        }
        drawPath(wedge1, color = accentWedgeColor)

        val wedge2 = Path().apply {
            moveTo(w * 0.80f, 0f)
            lineTo(w * 0.89f, 0f)
            lineTo(w * 0.81f, h)
            lineTo(w * 0.72f, h)
            close()
        }
        drawPath(wedge2, color = secondaryWedgeColor)

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                startY = 0f,
                endY = h * 0.36f
            ),
            topLeft = Offset.Zero,
            size = Size(w, h * 0.36f)
        )
    }
}

/**
 * Splits a Persian/Latin broadcast title like "آرسنال - چلسی" or "رئال مادرید – بارسلونا"
 * into (hostName, guestName) if it represents a head-to-head matchup.
 */
internal fun parseBroadcastMatchTeams(title: String): Pair<String, String>? {
    val cleaned = title.trim()
    if (cleaned.isBlank()) return null

    // Strong head-to-head separators used in Persian & English broadcast listings
    val regexSeparators = listOf(
        Regex("\\s+[-–—ـ/×]\\s+"),
        Regex("[-–—×]"),
        Regex("\\s+[vV][sS]\\.?\\s+"),
        Regex("\\s+در\\s+برابر\\s+"),
        Regex("\\s+به\\s+مصاف\\s+"),
        Regex("\\s+رو\\s*در\\s*روی\\s+"),
        Regex("\\s+مقابل\\s+"),
        Regex("\\s+برابر\\s+"),
        Regex("\\s+(?:و|با)\\s+")
    )
    for (sep in regexSeparators) {
        val parts = cleaned.split(sep).map { it.trim() }.filter { it.isNotBlank() }
        if (parts.size == 2 && parts[0].length in 2..36 && parts[1].length in 2..36) {
            return parts[0] to parts[1]
        }
    }
    return null
}

/**
 * Reusable Premier League 2026 Broadcast vertical section tick (zero background box behind text).
 */
@Composable
fun PremierLeagueSectionTick(
    isLive: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .width(3.dp)
            .height(14.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(if (isLive) LiveCrimson else PlCyanAccent)
    )
}

/**
 * Compact 244dp Classic Premier League scoreboard bug for horizontal live score tickers
 * matching the reference layout: top crest + Deep Purple wings + Neon Mint score + flush White clock.
 */
@Composable
fun PremierLeagueMiniTickerBug(
    match: MatchSummary,
    leagueTitle: String,
    sportId: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leagueLogoUrl: String = ""
) {
    val hostGoals = match.goals?.host
    val guestGoals = match.goals?.guest
    val (hostKit, guestKit) = remember(match.host.name, match.guest.name) {
        resolveMatchKitPair(match.host.name, match.guest.name)
    }
    val hostScoreDisplay = remember(hostGoals) {
        hostGoals?.let { SportsRepository.toPersianDigits(it) } ?: "۰"
    }
    val guestScoreDisplay = remember(guestGoals) {
        guestGoals?.let { SportsRepository.toPersianDigits(it) } ?: "۰"
    }
    val timeLabel = match.liveTime.ifBlank { match.statusTitle.ifBlank { "زنده" } }
    val centerBlockWidth = 76.dp
    val barShape = RoundedCornerShape(2.dp)
    val clockShape = RoundedCornerShape(bottomStart = 2.dp, bottomEnd = 2.dp)

    Column(
        modifier = modifier
            .width(244.dp)
            .bouncyClickable(pressedScale = 0.96f, onClick = onClick)
            .testTag("ticker_match_${match.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (leagueTitle.isNotBlank()) {
            Text(
                text = leagueTitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .shadow(
                            elevation = 2.5.dp,
                            shape = barShape,
                            ambientColor = Color.Black.copy(alpha = 0.30f),
                            spotColor = Color.Black.copy(alpha = 0.35f)
                        )
                        .clip(barShape)
                        .drawBehind {
                            drawClassicPremierLeagueScoreboardBar(
                                hostKit = hostKit,
                                guestKit = guestKit,
                                isRtl = layoutDirection == LayoutDirection.Rtl,
                                centerCoreWidth = centerBlockWidth,
                                kitBarWidth = 4.5.dp
                            )
                        }
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp, end = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.5.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = match.host.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            TeamLogo(
                                logoUrl = match.host.logoUrl,
                                teamName = match.host.name,
                                size = 16.dp,
                                highlightBorder = false
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(centerBlockWidth)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ClassicPlScoreDigit(
                                    scoreText = hostScoreDisplay,
                                    isLive = true,
                                    fontSize = 17.sp
                                )
                                Text(
                                    text = "-",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                                    fontWeight = FontWeight.Black,
                                    color = PlClassicWingPurple
                                )
                                ClassicPlScoreDigit(
                                    scoreText = guestScoreDisplay,
                                    isLive = true,
                                    fontSize = 17.sp
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp, end = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.5.dp, Alignment.Start),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TeamLogo(
                                logoUrl = match.guest.logoUrl,
                                teamName = match.guest.name,
                                size = 16.dp,
                                highlightBorder = false
                            )
                            Text(
                                text = match.guest.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                textAlign = TextAlign.Start,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                }

                // Flush Pure White (#FFFFFF) Live Clock Box matching the green score width
                Box(
                    modifier = Modifier
                        .width(centerBlockWidth)
                        .height(20.dp)
                        .clip(clockShape)
                        .background(PlClassicClockWhite)
                        .border(0.6.dp, PlClassicWingPurple.copy(alpha = 0.16f), clockShape)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LivePulseIndicator(color = PlClassicMagenta, size = 4.5.dp)
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 12.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Black,
                            color = PlClassicWingPurple,
                            maxLines = 1
                        )
                    }
                }
            }

            LeagueCompetitionBadge(
                leagueTitle = leagueTitle,
                leagueLogoUrl = leagueLogoUrl,
                sportId = sportId,
                size = 18.dp,
                borderWidth = 1.2.dp,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}

/**
 * Full-scale Classic Premier League TV Broadcast Match Center Scoreboard for MatchDetailModal
 * matching the reference layout: top crest + Deep Purple wings + Neon Mint score + flush White clock.
 */
@Composable
fun PremierLeagueHeroScoreboard(
    match: MatchSummary,
    leagueTitle: String,
    sportId: Int,
    favoriteTeamNames: Set<String>,
    onTeamClick: (com.example.data.model.TeamInfo, String, Int) -> Unit,
    onToggleFavoriteTeam: ((com.example.data.model.TeamInfo, String, Int) -> Unit)?,
    modifier: Modifier = Modifier,
    leagueLogoUrl: String = ""
) {
    val hostGoals = match.goals?.host
    val guestGoals = match.goals?.guest
    val isFinished = !match.isLive && hostGoals != null && guestGoals != null
    val hasScores = match.isLive || isFinished
    val (hostKit, guestKit) = remember(match.host.name, match.guest.name) {
        resolveMatchKitPair(match.host.name, match.guest.name)
    }
    val hostScoreDisplay = remember(hostGoals) {
        hostGoals?.let { SportsRepository.toPersianDigits(it) } ?: "۰"
    }
    val guestScoreDisplay = remember(guestGoals) {
        guestGoals?.let { SportsRepository.toPersianDigits(it) } ?: "۰"
    }

    val centerBlockWidth = 124.dp
    val barShape = RoundedCornerShape(3.dp)
    val clockShape = RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .shadow(
                            elevation = 4.dp,
                            shape = barShape,
                            ambientColor = Color.Black.copy(alpha = 0.35f),
                            spotColor = Color.Black.copy(alpha = 0.42f)
                        )
                        .clip(barShape)
                        .drawBehind {
                            drawClassicPremierLeagueScoreboardBar(
                                hostKit = hostKit,
                                guestKit = guestKit,
                                isRtl = layoutDirection == LayoutDirection.Rtl,
                                centerCoreWidth = centerBlockWidth,
                                kitBarWidth = 7.dp,
                                cornerRadius = 3.dp
                            )
                        }
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Host Deep Purple Wing (clickable -> Team Profile)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .clickable { onTeamClick(match.host, leagueTitle, sportId) }
                                .padding(start = 12.dp, end = 7.dp, top = 4.dp, bottom = 4.dp)
                                .testTag("detail_host_team"),
                            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = match.host.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp),
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            TeamLogo(
                                logoUrl = match.host.logoUrl,
                                teamName = match.host.name,
                                size = 30.dp,
                                highlightBorder = false
                            )
                        }

                        // Center Neon Mint Green Score Block (#1FF08B)
                        Box(
                            modifier = Modifier
                                .width(centerBlockWidth)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasScores) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    ClassicPlScoreDigit(
                                        scoreText = hostScoreDisplay,
                                        isLive = match.isLive,
                                        fontSize = 26.sp
                                    )
                                    Text(
                                        text = "-",
                                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 23.sp),
                                        fontWeight = FontWeight.Black,
                                        color = PlClassicWingPurple
                                    )
                                    ClassicPlScoreDigit(
                                        scoreText = guestScoreDisplay,
                                        isLive = match.isLive,
                                        fontSize = 26.sp
                                    )
                                }
                            } else {
                                Text(
                                    text = "VS",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 18.sp,
                                        letterSpacing = 1.5.sp
                                    ),
                                    fontWeight = FontWeight.Black,
                                    color = PlClassicWingPurple
                                )
                            }
                        }

                        // Guest Deep Purple Wing (clickable -> Team Profile)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .clickable { onTeamClick(match.guest, leagueTitle, sportId) }
                                .padding(start = 7.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                                .testTag("detail_guest_team"),
                            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.Start),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TeamLogo(
                                logoUrl = match.guest.logoUrl,
                                teamName = match.guest.name,
                                size = 30.dp,
                                highlightBorder = false
                            )
                            Text(
                                text = match.guest.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp),
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                textAlign = TextAlign.Start,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                }

                // Flush Pure White (#FFFFFF) Lower Clock Block matching the green score block width
                Box(
                    modifier = Modifier
                        .width(centerBlockWidth)
                        .height(29.dp)
                        .shadow(
                            elevation = 2.dp,
                            shape = clockShape,
                            ambientColor = Color.Black.copy(alpha = 0.22f),
                            spotColor = Color.Black.copy(alpha = 0.28f)
                        )
                        .clip(clockShape)
                        .background(PlClassicClockWhite)
                        .border(0.7.dp, PlClassicWingPurple.copy(alpha = 0.16f), clockShape)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (match.isLive) {
                            LivePulseIndicator(color = PlClassicMagenta, size = 5.5.dp)
                        }
                        Text(
                            text = match.stateLabel(),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.5.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            fontWeight = FontWeight.Black,
                            color = PlClassicWingPurple,
                            maxLines = 1
                        )
                    }
                }
            }

            // Competition Emblem crowning the top center of the green score box
            LeagueCompetitionBadge(
                leagueTitle = leagueTitle,
                leagueLogoUrl = leagueLogoUrl,
                sportId = sportId,
                size = 32.dp,
                borderWidth = 1.6.dp,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

        // Quick Club Profile & Favorite Action Strip directly under the Hero Scoreboard
        if (onToggleFavoriteTeam != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FavoriteTeamButton(
                    isFavorite = match.host.name.lowercase() in favoriteTeamNames,
                    teamName = match.host.name,
                    onToggle = { onToggleFavoriteTeam(match.host, leagueTitle, sportId) },
                    modifier = Modifier.testTag("detail_host_favorite_button")
                )
                Text(
                    text = "پروفایل تیم‌ها با لمس نام",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
                FavoriteTeamButton(
                    isFavorite = match.guest.name.lowercase() in favoriteTeamNames,
                    teamName = match.guest.name,
                    onToggle = { onToggleFavoriteTeam(match.guest, leagueTitle, sportId) },
                    modifier = Modifier.testTag("detail_guest_favorite_button")
                )
            }
        }
    }
}

/**
 * Draws a compact Premier League 2026 team-kit diagonal chevron banner stripe (e.g. for club cards & broadcast rows).
 */
@Composable
fun PremierLeagueClubHeaderBand(
    teamName: String,
    modifier: Modifier = Modifier
) {
    val kit = remember(teamName) { resolveTeamKitPalette(teamName) }
    Box(
        modifier = modifier.drawBehind {
            val w = size.width
            val h = size.height
            drawRect(color = kit.primary, topLeft = Offset.Zero, size = Size(w, h))
            val wedge1 = Path().apply {
                moveTo(w * 0.62f, 0f)
                lineTo(w * 0.80f, 0f)
                lineTo(w * 0.68f, h)
                lineTo(w * 0.50f, h)
                close()
            }
            drawPath(wedge1, color = kit.chevron.copy(alpha = 0.65f))
            val wedge2 = Path().apply {
                moveTo(w * 0.84f, 0f)
                lineTo(w * 0.94f, 0f)
                lineTo(w * 0.82f, h)
                lineTo(w * 0.72f, h)
                close()
            }
            drawPath(wedge2, color = kit.chevron.copy(alpha = 0.42f))
        }
    )
}

