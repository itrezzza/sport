package com.example.data.model

import androidx.compose.runtime.Immutable

enum class BroadcastSource(
    val id: String,
    val titleFa: String,
    val subtitleFa: String,
    val badgeText: String,
    val defaultUrl: String
) {
    ANTEN(
        id = "anten",
        titleFa = "سرور ۱",
        subtitleFa = "پخش زنده با کیفیت بالا",
        badgeText = "سرور ۱",
        defaultUrl = "https://www.anten.ir/mapi/v1/v4.3/programs"
    ),
    APARAT(
        id = "aparat",
        titleFa = "سرور ۲",
        subtitleFa = "پخش زنده پشتیبان",
        badgeText = "سرور ۲",
        defaultUrl = "https://www.aparatsport.com/api/fa/v1/sport/sport/get_today_match_data?uuid="
    )
}

enum class BroadcastFilter(val labelFa: String) {
    ALL("همهٔ بازی‌ها"),
    ANTEN("سرور ۱"),
    APARAT("سرور ۲")
}

@Immutable
data class BroadcastProgram(
    val id: String,
    val title: String,
    val time: String,
    val isLive: Boolean,
    val source: BroadcastSource,
    val primaryStreamUrl: String = "",
    val secondaryStreamUrl: String = "",
    val posterUrl: String = "",
    val hostLogoUrl: String = "",
    val guestLogoUrl: String = "",
    val leagueTitle: String = "",
    val isTomorrow: Boolean = false,
    val isDemo: Boolean = false
)

@Immutable
data class MergedBroadcastGame(
    val key: String,
    val title: String,
    val time: String,
    val isLive: Boolean,
    val posterUrl: String = "",
    val hostLogoUrl: String = "",
    val guestLogoUrl: String = "",
    val leagueTitle: String = "",
    val leagueLogoUrl: String = "",
    val sportId: Int = 1,
    val hostName: String = "",
    val guestName: String = "",
    val newsPhotoUrl: String = "",
    val isTomorrow: Boolean = false,
    val sources: Map<BroadcastSource, BroadcastProgram>
)

@Immutable
data class StreamQuality(
    val label: String,
    val directUrl: String? = null,
    val accessUrl: String? = null
)

@Immutable
data class HlsTrackOption(
    val id: String,
    val label: String,
    val groupIndex: Int = -1,
    val trackIndex: Int = -1
)

@Immutable
data class TeamInfo(
    val id: String = "",
    val name: String,
    val logoUrl: String = ""
)

@Immutable
data class MatchGoals(
    val host: Int? = null,
    val guest: Int? = null
)

@Immutable
data class MatchSummary(
    val id: String,
    val host: TeamInfo,
    val guest: TeamInfo,
    val goals: MatchGoals? = null,
    val isLive: Boolean = false,
    val liveTime: String = "",
    val statusTitle: String = "",
    val time: String = "",
    val date: String = "",
    val startOnUtc: String = "",
    val link: String = "",
    val liveStreamLink: String = ""
) {
    fun stateLabel(): String = when {
        isLive -> "زنده ${liveTime}".trim()
        goals != null -> statusTitle.ifBlank { "پایان بازی" }
        else -> time.ifBlank { "در انتظار شروع" }
    }
}

@Immutable
data class MatchEntry(
    val match: MatchSummary,
    val leagueTitle: String,
    val sport: Int,
    val leagueLogoUrl: String = ""
)

@Immutable
data class LeagueGroup(
    val title: String,
    val sport: Int,
    val matches: List<MatchSummary>,
    val logoUrl: String = ""
)

@Immutable
data class MatchEvent(
    val id: String,
    val time: String,
    val rawTime: Int,
    val eventType: Int,
    val side: Int, // 0 = host, 1 = away
    val description: String,
    val decisionTitle: String = "",
    val strikerName: String = "",
    val assisterName: String = "",
    val hostScore: Int? = null,
    val guestScore: Int? = null,
    val videoId: String = "",
    val videoLink: String = ""
) {
    val periodLabel: String
        get() = when {
            rawTime > 90 -> "وقت‌های اضافه"
            rawTime > 45 -> "نیمهٔ دوم"
            else -> "نیمهٔ اول"
        }

    val titleLabel: String
        get() = when {
            eventType == 1 -> if (strikerName.isNotBlank()) "گل · $strikerName" else "گل"
            eventType == 4 -> "تعویض"
            eventType == 5 -> "بررسی VAR"
            description.contains("کارت قرمز") -> "کارت قرمز"
            description.contains("کارت زرد") -> "کارت زرد"
            else -> "رخداد بازی"
        }
}

@Immutable
data class StatEntry(
    val title: String,
    val hostValue: String,
    val guestValue: String,
    val hostPercent: Float
)

@Immutable
data class LineupPlayer(
    val name: String,
    val shirtNumber: String = "",
    val isCaptain: Boolean = false,
    val isManOfTheMatch: Boolean = false,
    val score: String = "",
    val portraitUrl: String = ""
)

@Immutable
data class LineupSide(
    val formation: String = "",
    val coach: String = "",
    val starters: List<LineupPlayer> = emptyList(),
    val bench: List<LineupPlayer> = emptyList()
)

@Immutable
data class MatchDetailInfo(
    val stadium: String = "",
    val referee: String = "",
    val week: String = "",
    val pageUrl: String = "",
    val statsTitle: String = "مجموع بازی",
    val stats: List<StatEntry> = emptyList(),
    val hostLineup: LineupSide? = null,
    val guestLineup: LineupSide? = null
)

@Immutable
data class BroadcastMatchTelemetry(
    val match: MatchSummary? = null,
    val leagueTitle: String = "",
    val leagueLogoUrl: String = "",
    val sport: Int = 1,
    val events: List<MatchEvent> = emptyList(),
    val detailInfo: MatchDetailInfo? = null,
    val isLoadingDetails: Boolean = false
)

@Immutable
data class BroadcastPlayerCardData(
    val playerName: String,
    val shirtNumber: String = "",
    val positionLabel: String = "",
    val teamName: String = "",
    val teamLogoUrl: String = "",
    val portraitUrl: String = ""
)

@Immutable
data class HighlightVideo(
    val id: String,
    val title: String,
    val mp4Url: String,
    val posterUrl: String = ""
)

@Immutable
data class MatchHighlightItem(
    val id: String,
    val title: String,
    val posterUrl: String = "",
    val duration: String = "",
    val publishedAtFa: String = "",
    val videoPageUrl: String = ""
)

data class ConnectionSettings(
    val selectedSource: BroadcastSource = BroadcastSource.ANTEN,
    val customAntenUrl: String = BroadcastSource.ANTEN.defaultUrl,
    val antenBearerToken: String = "",
    val isDarkTheme: Boolean = true
)

enum class AppTab(val route: String, val labelFa: String) {
    BROADCAST("broadcast", "پخش زنده"),
    HIGHLIGHTS("highlights", "خلاصه بازی"),
    SCORES("scores", "نتایج زنده"),
    NEWS("news", "اخبار"),
    FAVORITES("favorites", "علاقه‌مندی")
}

@Immutable
data class FavoriteTeam(
    val name: String,
    val logoUrl: String = "",
    val leagueTitle: String = "",
    val sport: Int = 1
)

@Immutable
data class TeamSearchResult(
    val team: TeamInfo,
    val leagueTitle: String = "",
    val sport: Int = 1
)

@Immutable
data class TeamProfileData(
    val teamName: String,
    val logoUrl: String = "",
    val leagueTitle: String = "",
    val sport: Int = 1,
    val matches: List<MatchEntry> = emptyList(),
    val broadcastGames: List<MergedBroadcastGame> = emptyList(),
    val squadPlayers: List<LineupPlayer> = emptyList(),
    val formation: String = "",
    val coach: String = "",
    val relatedNews: List<NewsArticle> = emptyList()
)

@Immutable
data class PlayerMatchContribution(
    val minute: String,
    val title: String,
    val detail: String,
    val eventType: Int
)

@Immutable
data class PlayerProfileData(
    val player: LineupPlayer,
    val teamName: String,
    val teamLogoUrl: String = "",
    val leagueTitle: String = "",
    val matchLabel: String = "",
    val contributions: List<PlayerMatchContribution> = emptyList(),
    val goalsCount: Int = 0,
    val assistsCount: Int = 0,
    val cardsCount: Int = 0
)

enum class NewsCategory(val labelFa: String, val badgeLabelFa: String = labelFa) {
    ALL("همه", "اخبار ورزشی"),
    IRAN_FOOTBALL("فوتبال ایران"),
    WORLD_FOOTBALL("فوتبال جهان"),
    OTHER("سایر رشته‌ها")
}

@Immutable
data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val link: String,
    val imageUrl: String = "",
    val publishedAtFa: String = "",
    val sourceName: String = "",
    val category: NewsCategory = NewsCategory.ALL
)

@Immutable
data class NewsFeedData(
    val sliderArticles: List<NewsArticle> = emptyList(),
    val articles: List<NewsArticle> = emptyList()
)

enum class ScoreFilter(val labelFa: String) {
    LIVE("در جریان"),
    ALL("همهٔ بازی‌ها")
}

enum class SportCategory(val sportId: Int?, val labelFa: String) {
    ALL(null, "همه"),
    FOOTBALL(1, "فوتبال"),
    VOLLEYBALL(2, "والیبال"),
    BASKETBALL(3, "بسکتبال"),
    FUTSAL(4, "فوتسال")
}

@Immutable
data class WatchedMatch(
    val id: String,
    val hostName: String,
    val guestName: String,
    val leagueTitle: String,
    val startOnUtc: String = "",
    val lastHostGoals: Int? = null,
    val lastGuestGoals: Int? = null,
    val wasLive: Boolean = false,
    val wasFinished: Boolean = false
)

@Immutable
data class NotificationSettings(
    val enabled: Boolean = true,
    val notifyOnKickoff: Boolean = true,
    val notifyOnScoreChange: Boolean = true,
    val kickoffLeadMinutes: Int = 5
)

const val MULTI_VIEW_PRIMARY_KEY = "__primary__"
const val MAX_MULTI_VIEW_EXTRA_SLOTS = 3

enum class MultiViewLayoutMode(val labelFa: String) {
    GRID("شبکه مساوی"),
    FOCUS("اصلی + کناری")
}

@Immutable
data class MultiViewSlot(
    val slotKey: String,
    val programId: String,
    val title: String,
    val sourceLabel: String,
    val source: BroadcastSource,
    val streamUrl: String? = null,
    val qualities: List<StreamQuality> = emptyList(),
    val activeQualityIndex: Int = 0,
    val statusText: String = "در حال دریافت پخش…",
    val errorMessage: String? = null,
    val isLoading: Boolean = true,
    val leagueTitle: String = "",
    val hostLogoUrl: String = "",
    val guestLogoUrl: String = "",
    val telemetry: BroadcastMatchTelemetry = BroadcastMatchTelemetry()
)

enum class ProxyProtocol(val id: String, val labelFa: String, val shortLabel: String) {
    HTTP("http", "پروکسی HTTP", "HTTP"),
    SOCKS("socks", "پروکسی SOCKS5", "SOCKS5");

    companion object {
        fun fromId(raw: String?): ProxyProtocol =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: HTTP
    }
}

enum class SubscriptionPlan(
    val id: String,
    val titleFa: String,
    val durationDays: Int,
    val badgeFa: String
) {
    MONTHLY("monthly", "ماهانه", 30, "۱ ماهه"),
    QUARTERLY("quarterly", "سه‌ماهه", 90, "پیشنهادی"),
    YEARLY("yearly", "سالانه", 365, "به‌صرفه");

    companion object {
        fun fromId(raw: String?): SubscriptionPlan =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: MONTHLY
    }
}

@Immutable
data class SubscriptionProxyConfig(
    val isSubscriptionActive: Boolean = false,
    val plan: SubscriptionPlan = SubscriptionPlan.MONTHLY,
    val activatedAtMs: Long = 0L,
    val protocol: ProxyProtocol = ProxyProtocol.HTTP,
    val host: String = "",
    val port: Int = 8080,
    val username: String = "",
    val password: String = "",
    val proxyApiRequests: Boolean = true
) {
    val hasValidProxyEndpoint: Boolean
        get() = host.trim().isNotEmpty() && port in 1..65535

    val isBroadcastProxyActive: Boolean
        get() = isSubscriptionActive && hasValidProxyEndpoint

    val routingKey: String
        get() = if (!isBroadcastProxyActive) {
            "direct"
        } else {
            "${protocol.id}://${username.trim()}:${password.hashCode()}@${host.trim()}:$port"
        }

    val endpointDisplay: String
        get() = if (hasValidProxyEndpoint) "${host.trim()}:$port" else ""
}

@Immutable
data class ProxyConnectionTestState(
    val isTesting: Boolean = false,
    val isSuccess: Boolean? = null,
    val message: String? = null,
    val latencyMs: Long? = null
)

