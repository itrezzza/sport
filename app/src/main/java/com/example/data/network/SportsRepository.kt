package com.example.data.network

import android.util.Xml
import androidx.core.text.HtmlCompat
import com.example.data.model.BroadcastProgram
import com.example.data.model.BroadcastSource
import com.example.data.model.HighlightVideo
import com.example.data.model.LeagueGroup
import com.example.data.model.LineupPlayer
import com.example.data.model.LineupSide
import com.example.data.model.MatchDetailInfo
import com.example.data.model.MatchEvent
import com.example.data.model.MatchGoals
import com.example.data.model.MatchHighlightItem
import com.example.data.model.MatchSummary
import com.example.data.model.MergedBroadcastGame
import com.example.data.model.NewsArticle
import com.example.data.model.NewsCategory
import com.example.data.model.NewsFeedData
import com.example.data.model.StatEntry
import com.example.data.model.StreamQuality
import com.example.data.model.SubscriptionProxyConfig
import com.example.data.model.TeamInfo
import com.example.data.model.TeamSearchResult
import com.example.data.model.WorldTeamDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class SportsRepository {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(com.example.Crm.routing)
        .dispatcher(
            Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 12
            }
        )
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val fastFailoverClient: OkHttpClient = client.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(7, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var broadcastProxyConfig: SubscriptionProxyConfig = SubscriptionProxyConfig()

    @Volatile
    private var cachedProxyRoutingKey: String = "direct"

    @Volatile
    private var proxiedBroadcastClient: OkHttpClient? = null

    @Volatile
    private var proxiedBroadcastFastClient: OkHttpClient? = null

    fun updateBroadcastProxyConfig(config: SubscriptionProxyConfig) {
        broadcastProxyConfig = config
        BroadcastProxyNetwork.syncSocksAuthenticator(config)
        val key = if (config.isBroadcastProxyActive && config.proxyApiRequests) config.routingKey else "direct"
        if (key == "direct") {
            cachedProxyRoutingKey = "direct"
            proxiedBroadcastClient = null
            proxiedBroadcastFastClient = null
            return
        }
        synchronized(this) {
            if (cachedProxyRoutingKey == key && proxiedBroadcastClient != null) return
            val built = runCatching {
                BroadcastProxyNetwork.buildProxiedOkHttpClient(
                    protocol = config.protocol,
                    host = config.host,
                    port = config.port,
                    username = config.username,
                    password = config.password,
                    connectTimeoutSec = 12L,
                    readTimeoutSec = 18L
                )
            }.getOrNull()
            proxiedBroadcastClient = built
            proxiedBroadcastFastClient = built?.newBuilder()
                ?.connectTimeout(6, TimeUnit.SECONDS)
                ?.readTimeout(10, TimeUnit.SECONDS)
                ?.build()
            cachedProxyRoutingKey = if (built != null) key else "direct"
        }
    }

    private fun resolveHttpClient(useBroadcastProxy: Boolean, fastFailover: Boolean = false): OkHttpClient {
        if (useBroadcastProxy && broadcastProxyConfig.isBroadcastProxyActive && broadcastProxyConfig.proxyApiRequests) {
            val activeProxied = if (fastFailover) proxiedBroadcastFastClient else proxiedBroadcastClient
            return activeProxied ?: throw java.io.IOException("پروکسی پخش آماده نیست")
        }
        return if (fastFailover) fastFailoverClient else client
    }

    @Volatile
    private var preferredAparatHost: String? = null

    @Volatile
    private var lastServerNowMs: Long = 0L

    @Volatile
    private var lastServerCapturedAtMs: Long = 0L

    @Volatile
    private var cachedAdjacentDayTeams: List<TeamSearchResult> = emptyList()

    @Volatile
    private var cachedAdjacentDayFetchedAtMs: Long = 0L

    fun effectiveNowMs(): Long {
        val serverMs = lastServerNowMs
        val capturedAt = lastServerCapturedAtMs
        return if (serverMs > 0L && capturedAt > 0L) {
            serverMs + (System.currentTimeMillis() - capturedAt).coerceAtLeast(0L)
        } else {
            System.currentTimeMillis()
        }
    }

    suspend fun fetchProgramsForSource(
        source: BroadcastSource,
        customAntenUrl: String,
        antenToken: String
    ): List<BroadcastProgram> = withContext(Dispatchers.IO) {
        when (source) {
            BroadcastSource.ANTEN -> {
                fetchAntenPaginatedPrograms(
                    customAntenUrl = customAntenUrl,
                    antenToken = antenToken
                )
            }
            BroadcastSource.APARAT -> {
                coroutineScope {
                    val todayDeferred = async {
                        runCatching {
                            val jsonText = executeAparatGet(
                                pathAndQuery = "/api/fa/v1/sport/sport/get_today_match_data?uuid=",
                                preferIrHost = true,
                                useBroadcastProxy = true
                            )
                            val nowMs = effectiveNowMs()
                            parseAparatProgramsFeed(
                                raw = jsonText,
                                todayIsoDate = currentTehranIsoDate(nowMs),
                                todayJalaliDate = currentTehranJalaliDate(nowMs),
                                trustTodayEndpoint = true,
                                clockCheckNowMs = nowMs
                            )
                        }.getOrDefault(emptyList())
                    }
                    val tomorrowDeferred = async {
                        withTimeoutOrNull(6_000L) {
                            runCatching {
                                val jsonText = executeAparatGet(
                                    pathAndQuery = "/api/fa/v1/sport/sport/get_tomorrow_match_data?uuid=",
                                    preferIrHost = true,
                                    useBroadcastProxy = true
                                )
                                val nowMs = effectiveNowMs()
                                parseAparatProgramsFeed(
                                    raw = jsonText,
                                    todayIsoDate = currentTehranIsoDate(nowMs),
                                    todayJalaliDate = currentTehranJalaliDate(nowMs),
                                    trustTodayEndpoint = true,
                                    clockCheckNowMs = nowMs
                                ).map { prog ->
                                    prog.copy(isLive = false, isTomorrow = true)
                                }
                            }.getOrDefault(emptyList())
                        }.orEmpty()
                    }
                    val homeV2Deferred = async {
                        runCatching {
                            val jsonText = executeAparatGet(
                                pathAndQuery = "/api/fa/v2/home/home/home_data",
                                preferIrHost = true,
                                useBroadcastProxy = true
                            )
                            val nowMs = effectiveNowMs()
                            parseAparatHomeData(
                                raw = jsonText,
                                todayIsoDate = currentTehranIsoDate(nowMs),
                                todayJalaliDate = currentTehranJalaliDate(nowMs),
                                clockCheckNowMs = nowMs
                            )
                        }.getOrNull()
                    }
                    val homeV1Deferred = async {
                        withTimeoutOrNull(6_000L) {
                            runCatching {
                                val jsonText = executeAparatGet(
                                    pathAndQuery = "/api/fa/v1/sport/sport/get_home_data",
                                    preferIrHost = true,
                                    useBroadcastProxy = true
                                )
                                val nowMs = effectiveNowMs()
                                parseAparatHomeData(
                                    raw = jsonText,
                                    todayIsoDate = currentTehranIsoDate(nowMs),
                                    todayJalaliDate = currentTehranJalaliDate(nowMs),
                                    clockCheckNowMs = nowMs
                                )
                            }.getOrNull()
                        }
                    }

                    val yesterdayLiveDeferred = async {
                        val preNowMs = effectiveNowMs()
                        if (!isTehranPostMidnightCarryoverHour(preNowMs)) return@async emptyList()
                        withTimeoutOrNull(5_000L) {
                            runCatching {
                                val jsonText = executeAparatGet(
                                    pathAndQuery = "/api/fa/v1/sport/sport/get_yesterday_match_data?uuid=",
                                    preferIrHost = true,
                                    useBroadcastProxy = true
                                )
                                val nowMs = effectiveNowMs()
                                parseAparatProgramsFeed(
                                    raw = jsonText,
                                    todayIsoDate = currentTehranIsoDate(nowMs),
                                    todayJalaliDate = currentTehranJalaliDate(nowMs),
                                    trustTodayEndpoint = false,
                                    clockCheckNowMs = nowMs
                                ).filter { it.isLive && !it.isTomorrow }
                            }.getOrDefault(emptyList())
                        }.orEmpty()
                    }

                    val todayPrograms = todayDeferred.await()
                    val tomorrowPrograms = tomorrowDeferred.await()
                    val homeV2 = homeV2Deferred.await()
                    val homeV1 = homeV1Deferred.await()
                    val yesterdayLivePrograms = yesterdayLiveDeferred.await()

                    val combinedIndex = mergeAparatPosterIndexes(
                        listOfNotNull(homeV2?.posterIndex, homeV1?.posterIndex)
                    )
                    val combinedPrograms = mergeAparatProgramSources(
                        todayPrograms = yesterdayLivePrograms + todayPrograms,
                        tomorrowPrograms = tomorrowPrograms,
                        homePrograms = (homeV2?.programs.orEmpty()) + (homeV1?.programs.orEmpty()),
                        posterIndex = combinedIndex
                    )
                    if (combinedPrograms.isEmpty() && homeV2 == null && homeV1 == null) {
                        throw IllegalStateException("دریافت برنامهٔ مسابقات ناموفق بود.")
                    }
                    combinedPrograms
                }
            }
        }
    }

    private suspend fun fetchAntenPaginatedPrograms(
        customAntenUrl: String,
        antenToken: String
    ): List<BroadcastProgram> = coroutineScope {
        val trimmedCustom = customAntenUrl.trim()
        val isDefaultAnten = trimmedCustom.isBlank() ||
            trimmedCustom.equals(BroadcastSource.ANTEN.defaultUrl, ignoreCase = true) ||
            trimmedCustom.contains("anten.ir/mapi/v1/v4.3/programs", ignoreCase = true)

        val pageSize = 50
        val maxPages = 4
        val pages = mutableListOf<String>()

        if (isDefaultAnten) {
            // www.anten.ir/mapi/v1/v4.3/programs caps at 10 items; mapi.antenapi.com/v4.3/programs supports offset & count
            val firstTwo = listOf(0, pageSize).map { offset ->
                async {
                    runCatching {
                        executeGet(
                            url = "$ANTEN_MAPI_PROGRAMS_URL?offset=$offset&count=$pageSize",
                            bearerToken = antenToken,
                            useBroadcastProxy = true
                        )
                    }.getOrNull()
                }
            }.awaitAll()

            val p0 = firstTwo[0]
            val p1 = firstTwo[1]
            if (!p0.isNullOrBlank()) {
                pages.add(p0)
                if (!p1.isNullOrBlank()) {
                    pages.add(p1)
                    var lastRaw: String = p1
                    var nextOffset = pageSize * 2
                    val nowMsCheck = effectiveNowMs()
                    val todayIsoCheck = currentTehranIsoDate(nowMsCheck)
                    val tomorrowIsoCheck = nextIsoDate(todayIsoCheck, 1)
                    while (pages.size < maxPages &&
                        shouldFetchNextAntenPage(lastRaw, todayIsoCheck, tomorrowIsoCheck)
                    ) {
                        val nextUrl = normalizeAntenNextPageUrl(
                            rawNext = extractAntenNextPageUrl(lastRaw),
                            fallbackOffset = nextOffset,
                            pageSize = pageSize
                        )
                        val nextRaw = runCatching {
                            executeGet(url = nextUrl, bearerToken = antenToken, useBroadcastProxy = true)
                        }.getOrNull()
                        if (nextRaw.isNullOrBlank() || nextRaw == lastRaw) break
                        pages.add(nextRaw)
                        lastRaw = nextRaw
                        nextOffset += pageSize
                    }
                }
            }
        }

        if (pages.isEmpty()) {
            val fallbackUrl = trimmedCustom.ifBlank { BroadcastSource.ANTEN.defaultUrl }
            val firstRaw = executeGet(fallbackUrl, bearerToken = antenToken, useBroadcastProxy = true)
            pages.add(firstRaw)
            val nowMsCheck = effectiveNowMs()
            val todayIsoCheck = currentTehranIsoDate(nowMsCheck)
            val tomorrowIsoCheck = nextIsoDate(todayIsoCheck, 1)
            var lastRaw = firstRaw
            while (pages.size < maxPages &&
                shouldFetchNextAntenPage(lastRaw, todayIsoCheck, tomorrowIsoCheck)
            ) {
                val nextUrl = normalizeAntenNextPageUrl(
                    rawNext = extractAntenNextPageUrl(lastRaw),
                    fallbackOffset = pages.size * 10,
                    pageSize = pageSize
                )
                if (nextUrl.isBlank()) break
                val nextRaw = runCatching {
                    executeGet(url = nextUrl, bearerToken = antenToken, useBroadcastProxy = true)
                }.getOrNull()
                if (nextRaw.isNullOrBlank() || nextRaw == lastRaw) break
                pages.add(nextRaw)
                lastRaw = nextRaw
            }
        }

        val nowMs = effectiveNowMs()
        val todayIso = currentTehranIsoDate(nowMs)
        val todayJalali = currentTehranJalaliDate(nowMs)
        mergeAntenFeedPages(
            rawPages = pages,
            todayIsoDate = todayIso,
            todayJalaliDate = todayJalali,
            clockCheckNowMs = nowMs
        )
    }

    fun mergeBroadcastPrograms(
        antenItems: List<BroadcastProgram>,
        aparatItems: List<BroadcastProgram>,
        nowMs: Long? = null
    ): List<MergedBroadcastGame> {
        val effectiveCheckNowMs = nowMs ?: lastServerNowMs.takeIf { it > 0L }?.let { effectiveNowMs() }
        val allowPostMidnightLiveRescue = effectiveCheckNowMs != null &&
            isTehranPostMidnightCarryoverHour(effectiveCheckNowMs)
        if (antenItems.isEmpty() && aparatItems.isEmpty()) return emptyList()
        if ((antenItems.isEmpty() || aparatItems.isEmpty()) && !allowPostMidnightLiveRescue) return emptyList()

        val matchedPairs = mutableListOf<Pair<BroadcastProgram, BroadcastProgram>>()
        val usedAntenIndices = mutableSetOf<Int>()
        val usedAparatIndices = mutableSetOf<Int>()
        val unmatchedAnten = mutableListOf<Pair<Int, BroadcastProgram>>()

        val aparatByCanonical = linkedMapOf<String, MutableList<Int>>()
        aparatItems.forEachIndexed { idx, prog ->
            val canon = canonicalMatchKey(prog.title)
            if (canon.isNotBlank()) {
                aparatByCanonical.getOrPut(canon) { mutableListOf() }.add(idx)
            }
        }

        // Pass 1: exact canonical matchup match (order-independent, Persian/ZWNJ normalized, prefer same day)
        antenItems.forEachIndexed { antenIdx, anten ->
            val canon = canonicalMatchKey(anten.title)
            val candidatesForKey = aparatByCanonical[canon]?.filter { it !in usedAparatIndices }.orEmpty()
            val candidateIdx = candidatesForKey.firstOrNull { aparatItems[it].isTomorrow == anten.isTomorrow }
                ?: candidatesForKey.firstOrNull()
            if (candidateIdx != null) {
                usedAntenIndices.add(antenIdx)
                usedAparatIndices.add(candidateIdx)
                matchedPairs.add(anten to aparatItems[candidateIdx])
            } else {
                unmatchedAnten.add(antenIdx to anten)
            }
        }

        // Pass 2: fuzzy Persian team-pair match (aliases, substring, Levenshtein edit distance, prefer same day)
        val stillUnmatchedAnten = mutableListOf<Pair<Int, BroadcastProgram>>()
        for ((antenIdx, anten) in unmatchedAnten) {
            val fuzzyCandidates = aparatItems.indices.filter { idx ->
                idx !in usedAparatIndices && areProgramsSameMatch(anten.title, aparatItems[idx].title)
            }
            val matchIdx = fuzzyCandidates.firstOrNull { aparatItems[it].isTomorrow == anten.isTomorrow }
                ?: fuzzyCandidates.firstOrNull()
            if (matchIdx != null) {
                usedAntenIndices.add(antenIdx)
                usedAparatIndices.add(matchIdx)
                matchedPairs.add(anten to aparatItems[matchIdx])
            } else {
                stillUnmatchedAnten.add(antenIdx to anten)
            }
        }

        // Pass 3: close kickoff clock time (±20 min) + same day + at least one strong matching team name
        for ((antenIdx, anten) in stillUnmatchedAnten) {
            val antenMins = clockMinutesOfDay(anten.time)
            if (antenMins == null) continue
            val matchIdx = aparatItems.indices.firstOrNull { idx ->
                if (idx in usedAparatIndices) return@firstOrNull false
                val aparat = aparatItems[idx]
                if (anten.isTomorrow != aparat.isTomorrow) return@firstOrNull false
                val aparatMins = clockMinutesOfDay(aparat.time) ?: return@firstOrNull false
                clockMinutesDiff(antenMins, aparatMins) <= 20 &&
                    hasStrongSingleTeamOverlap(anten.title, aparat.title)
            }
            if (matchIdx != null) {
                usedAntenIndices.add(antenIdx)
                usedAparatIndices.add(matchIdx)
                matchedPairs.add(anten to aparatItems[matchIdx])
            }
        }

        // Deduplicate by key while preserving Anten order
        val seenKeys = mutableSetOf<String>()
        val result = mutableListOf<MergedBroadcastGame>()
        for ((anten, aparat) in matchedPairs) {
            val cleanTitle = cleanGameName(anten.title).ifBlank { cleanGameName(aparat.title) }
            val key = gameKey(cleanTitle).ifBlank { "shared:${anten.id}:${aparat.id}" }
            if (!seenKeys.add(key)) continue

            val clockTime = resolveBestDisplayClockTime(anten.time, aparat.time)
            val isTomorrow = when {
                anten.isTomorrow -> true
                anten.isLive -> false
                aparat.isTomorrow && !isLateNightEarlyMorningClock(clockTime) -> true
                else -> false
            }
            val rawLive = !isTomorrow && (anten.isLive || aparat.isLive)
            val isLive = rawLive && (
                effectiveCheckNowMs == null ||
                    !isTehranKickoffTooFarInFutureToBeLive(
                        clockTime = clockTime,
                        isTomorrow = isTomorrow,
                        nowMs = effectiveCheckNowMs
                    )
            )
            val sources = linkedMapOf(
                BroadcastSource.ANTEN to anten,
                BroadcastSource.APARAT to aparat
            )
            result.add(
                MergedBroadcastGame(
                    key = key,
                    title = cleanTitle.ifBlank { "مسابقه" },
                    time = clockTime,
                    isLive = isLive,
                    posterUrl = anten.posterUrl,
                    hostLogoUrl = anten.hostLogoUrl.ifBlank { aparat.hostLogoUrl },
                    guestLogoUrl = anten.guestLogoUrl.ifBlank { aparat.guestLogoUrl },
                    leagueTitle = anten.leagueTitle.ifBlank { aparat.leagueTitle },
                    isTomorrow = isTomorrow,
                    sources = sources
                )
            )
        }

        // After midnight (00:00..04:59 Tehran), if one upstream feed rolled its calendar over to the new day
        // and dropped an ongoing match that kicked off late yesterday evening, keep the live match from whichever
        // source still carries it so users never lose an in-progress broadcast at 12:00 AM.
        if (allowPostMidnightLiveRescue && effectiveCheckNowMs != null) {
            fun maybeRescueCarryoverLive(prog: BroadcastProgram) {
                if (!prog.isLive || prog.isTomorrow) return
                val clockTime = resolveBestDisplayClockTime(prog.time)
                val isCarryoverKickoff = if (clockTime.isNotBlank()) {
                    isLateEveningCarryoverKickoff(clockTime, effectiveCheckNowMs)
                } else {
                    prog.title.contains("-") || prog.title.contains("مقابل") ||
                        (prog.hostLogoUrl.isNotBlank() && prog.guestLogoUrl.isNotBlank())
                }
                if (!isCarryoverKickoff) return
                val cleanTitle = cleanGameName(prog.title)
                val key = gameKey(cleanTitle).ifBlank { "carryover:${prog.source.name}:${prog.id}" }
                if (!seenKeys.add(key)) return
                result.add(
                    MergedBroadcastGame(
                        key = key,
                        title = cleanTitle.ifBlank { "مسابقه" },
                        time = clockTime,
                        isLive = true,
                        posterUrl = prog.posterUrl,
                        hostLogoUrl = prog.hostLogoUrl,
                        guestLogoUrl = prog.guestLogoUrl,
                        leagueTitle = prog.leagueTitle,
                        isTomorrow = false,
                        sources = linkedMapOf(prog.source to prog)
                    )
                )
            }
            antenItems.forEachIndexed { idx, prog ->
                if (idx !in usedAntenIndices) maybeRescueCarryoverLive(prog)
            }
            aparatItems.forEachIndexed { idx, prog ->
                if (idx !in usedAparatIndices) maybeRescueCarryoverLive(prog)
            }
        }
        return result
    }

    suspend fun fetchProgramVisualDetails(
        program: BroadcastProgram,
        customAntenUrl: String,
        antenToken: String
    ): BroadcastProgram = withContext(Dispatchers.IO) {
        when (program.source) {
            BroadcastSource.APARAT -> {
                val encoded = URLEncoder.encode(program.id, "UTF-8")
                var poster = program.posterUrl
                var hLogo = program.hostLogoUrl
                var gLogo = program.guestLogoUrl
                var league = program.leagueTitle
                var time = program.time
                var isLive = program.isLive

                fun absorbMatchDetailJson(raw: String) {
                    val parsed = JSONTokener(raw).nextValue()
                    val root = parsed as? JSONObject ?: return
                    val data = root.optJSONObject("data") ?: root
                    val attrs = data.optJSONObject("attributes")
                    val matchObj = data.optJSONObject("match")
                        ?: attrs?.optJSONObject("match")
                    val apiPoster = listOfNotNull(matchObj, attrs, data, root)
                        .firstNotNullOfOrNull { node ->
                            extractPosterUrl(node, APARAT_DEFAULT_HOST).takeIf { it.isNotBlank() }
                        }.orEmpty()
                    if (poster.isBlank() && apiPoster.isNotBlank()) {
                        poster = apiPoster
                    }
                    val logoSource = matchObj ?: attrs ?: data
                    val (extractedH, extractedG) = extractTeamLogos(logoSource, APARAT_DEFAULT_HOST)
                    if (hLogo.isBlank()) hLogo = extractedH
                    if (gLogo.isBlank()) gLogo = extractedG
                    if (league.isBlank()) league = extractLeagueTitle(logoSource)
                    if (extractClockTimeFromText(time).isBlank()) {
                        val extractedTime = extractProgramClockTime(logoSource, data)
                        if (extractedTime.isNotBlank()) time = extractedTime
                    }
                    val detailCheckNowMs = effectiveNowMs()
                    if (!program.isTomorrow && !isLive &&
                        extractProgramIsLive(logoSource, data, clockCheckNowMs = detailCheckNowMs)
                    ) {
                        isLive = true
                    }
                    if (isLive && isTehranKickoffTooFarInFutureToBeLive(time, program.isTomorrow, detailCheckNowMs)) {
                        isLive = false
                    }
                }

                // 1. Official Aparat Sport v2 match page API (carries thumb_website / thumb_mobile / other_info)
                runCatching {
                    val raw = executeAparatGet(
                        pathAndQuery = "/api/fa/v2/match/match/get_live_match_page_data?device_type=website&uuid=$encoded",
                        preferIrHost = true
                    )
                    absorbMatchDetailJson(raw)
                }

                // 2. Official Aparat Sport v1 match UUID API
                if (poster.isBlank() || hLogo.isBlank() || gLogo.isBlank() || extractClockTimeFromText(time).isBlank()) {
                    runCatching {
                        val raw = executeAparatGet(
                            pathAndQuery = "/api/fa/v1/sport/sport/get_match_with_uuid?uuid=$encoded",
                            preferIrHost = true
                        )
                        absorbMatchDetailJson(raw)
                    }
                }

                program.copy(
                    time = time,
                    isLive = isLive,
                    posterUrl = poster,
                    hostLogoUrl = hLogo,
                    guestLogoUrl = gLogo,
                    leagueTitle = league,
                    isTomorrow = !isLive && program.isTomorrow
                )
            }
            BroadcastSource.ANTEN -> {
                val base = (customAntenUrl.ifBlank { BroadcastSource.ANTEN.defaultUrl })
                    .substringBefore("/programs")
                    .trimEnd('/')
                val raw = try {
                    executeGet("$base/programs/details/${program.id}", bearerToken = antenToken)
                } catch (e: HttpStatusException) {
                    if (e.code == 404) {
                        executeGet("$base/programs/${program.id}", bearerToken = antenToken)
                    } else {
                        throw e
                    }
                }
                val root = JSONObject(raw)
                val data = root.optJSONObject("data") ?: root
                val progObj = data.optJSONObject("program") ?: data
                val poster = listOf(progObj, data, root)
                    .firstNotNullOfOrNull { node ->
                        extractPosterUrl(node, ANTEN_DEFAULT_HOST).takeIf { it.isNotBlank() }
                    }.orEmpty()
                val (hLogo, gLogo) = extractTeamLogos(progObj, ANTEN_DEFAULT_HOST)
                val detailTime = extractProgramClockTime(progObj, data)
                val resolvedTime = resolveBestDisplayClockTime(program.time, detailTime)
                val detailCheckNowMs = effectiveNowMs()
                val detailLive = !program.isTomorrow &&
                    (program.isLive || extractProgramIsLive(progObj, data, clockCheckNowMs = detailCheckNowMs)) &&
                    !isTehranKickoffTooFarInFutureToBeLive(resolvedTime, program.isTomorrow, detailCheckNowMs)
                program.copy(
                    time = resolvedTime,
                    isLive = detailLive,
                    posterUrl = program.posterUrl.ifBlank { poster },
                    hostLogoUrl = program.hostLogoUrl.ifBlank { hLogo },
                    guestLogoUrl = program.guestLogoUrl.ifBlank { gLogo },
                    leagueTitle = program.leagueTitle.ifBlank { extractLeagueTitle(progObj) },
                    isTomorrow = !detailLive && program.isTomorrow
                )
            }
        }
    }

    suspend fun fetchQualitiesForProgram(
        program: BroadcastProgram,
        customAntenUrl: String,
        antenToken: String
    ): List<StreamQuality> = withContext(Dispatchers.IO) {
        when (program.source) {
            BroadcastSource.APARAT -> {
                val encoded = URLEncoder.encode(program.id, "UTF-8")
                val raw = executeAparatGet(
                    pathAndQuery = "/api/fa/v1/sport/sport/get_match_with_uuid?uuid=$encoded",
                    useBroadcastProxy = true
                )
                val root = JSONObject(raw)
                val data = root.optJSONObject("data") ?: root
                val list = mutableListOf<StreamQuality>()
                val m3u8 = data.optString("m3u8").trim()
                if (m3u8.isNotBlank() && m3u8 != "null") {
                    list.add(StreamQuality(label = "پخش اصلی", directUrl = m3u8))
                }
                val otherLangs = data.optJSONArray("other_language")
                if (otherLangs != null) {
                    for (i in 0 until otherLangs.length()) {
                        val item = otherLangs.optJSONObject(i) ?: continue
                        val altUrl = item.optString("m3u8").trim()
                        if (altUrl.isNotBlank() && altUrl != "null") {
                            val label = item.optString("reporter_name").ifBlank {
                                item.optString("title").ifBlank { "گزارش ${toPersianDigits(i + 1)}" }
                            }
                            list.add(StreamQuality(label = label, directUrl = altUrl))
                        }
                    }
                }
                list
            }
            BroadcastSource.ANTEN -> {
                val base = (customAntenUrl.ifBlank { BroadcastSource.ANTEN.defaultUrl })
                    .substringBefore("/programs")
                    .trimEnd('/')
                val raw = try {
                    executeGet("$base/programs/details/${program.id}", bearerToken = antenToken, useBroadcastProxy = true)
                } catch (e: HttpStatusException) {
                    if (e.code == 404) {
                        executeGet("$base/programs/${program.id}", bearerToken = antenToken, useBroadcastProxy = true)
                    } else {
                        throw e
                    }
                }
                val root = JSONObject(raw)
                val data = root.optJSONObject("data") ?: root
                val streams = data.optJSONArray("streams")
                    ?: data.optJSONObject("program")?.optJSONArray("streams")
                    ?: JSONArray()
                val qualities = mutableListOf<StreamQuality>()
                for (i in 0 until streams.length()) {
                    val stream = streams.optJSONObject(i) ?: continue
                    val hq = stream.optString("hqUrlAccess").trim()
                    val low = stream.optString("lowUrlAccess").trim()
                    if (hq.isNotBlank() && hq != "null") {
                        qualities.add(StreamQuality(label = "کیفیت بالا", accessUrl = hq))
                    }
                    if (low.isNotBlank() && low != "null") {
                        qualities.add(StreamQuality(label = "مصرف کمتر", accessUrl = low))
                    }
                }
                qualities
            }
        }
    }

    suspend fun resolveStreamUrl(
        quality: StreamQuality,
        antenToken: String
    ): String = withContext(Dispatchers.IO) {
        if (!quality.directUrl.isNullOrBlank()) return@withContext quality.directUrl
        val accessUrl = quality.accessUrl ?: throw IllegalStateException("آدرس دسترسی پخش موجود نیست.")
        val raw = executeGet(accessUrl, bearerToken = antenToken, useBroadcastProxy = true)
        val root = JSONObject(raw)
        val data = root.optJSONObject("data") ?: root
        val url = data.optString("url").trim()
        if (url.isBlank() || url == "null") {
            throw IllegalStateException("لینک پخش دریافت نشد.")
        }
        url
    }

    suspend fun fetchVarzesh3LiveScores(): List<LeagueGroup> = withContext(Dispatchers.IO) {
        coroutineScope {
            val todayDeferred = async {
                val raw = executeGet("https://web-api.varzesh3.ir/v2.0/livescore/today")
                parseVarzesh3LiveScoresJson(raw, effectiveNowMs())
            }
            val yesterdayDeferred = async {
                val preNowMs = effectiveNowMs()
                if (!isTehranPostMidnightCarryoverHour(preNowMs)) return@async emptyList()
                runCatching {
                    val raw = executeGet("https://web-api.varzesh3.ir/v2.0/livescore/yesterday")
                    parseVarzesh3LiveScoresJson(raw, effectiveNowMs())
                }.getOrDefault(emptyList())
            }
            val todayLeagues = todayDeferred.await()
            val yesterdayLeagues = yesterdayDeferred.await()
            if (yesterdayLeagues.isEmpty()) {
                todayLeagues
            } else {
                mergePostMidnightLiveScoreLeagues(todayLeagues, yesterdayLeagues)
            }
        }
    }

    private fun parseVarzesh3LiveScoresJson(raw: String, nowMs: Long): List<LeagueGroup> {
        val array = JSONArray(raw)
        val leagues = mutableListOf<LeagueGroup>()
        for (i in 0 until array.length()) {
            val leagueObj = array.optJSONObject(i) ?: continue
            val leagueTitle = leagueObj.optString("title").ifBlank { "مسابقات" }
            val sport = leagueObj.optInt("sport", 1)
            val leagueLogoUrl = extractLeagueLogoUrl(leagueObj)
            val dates = leagueObj.optJSONArray("dates") ?: JSONArray()
            val matches = mutableListOf<MatchSummary>()
            for (d in 0 until dates.length()) {
                val dateObj = dates.optJSONObject(d) ?: continue
                val dateMatches = dateObj.optJSONArray("matches") ?: continue
                for (m in 0 until dateMatches.length()) {
                    val matchObj = dateMatches.optJSONObject(m) ?: continue
                    matches.add(parseMatchSummary(matchObj, nowMs))
                }
            }
            if (matches.isNotEmpty()) {
                leagues.add(
                    LeagueGroup(
                        title = leagueTitle,
                        sport = sport,
                        matches = matches,
                        logoUrl = leagueLogoUrl
                    )
                )
            }
        }
        return leagues
    }

    private fun extractLeagueLogoUrl(leagueObj: JSONObject): String {
        val rawCandidates = listOfNotNull(
            leagueObj.optString("logo"),
            leagueObj.optString("icon"),
            leagueObj.optString("image"),
            leagueObj.optString("leagueLogo"),
            leagueObj.optString("stageLogo"),
            leagueObj.optString("competitionLogo"),
            leagueObj.optString("flag"),
            leagueObj.optString("countryLogo"),
            leagueObj.optJSONObject("league")?.optString("logo"),
            leagueObj.optJSONObject("league")?.optString("icon"),
            leagueObj.optJSONObject("stage")?.optString("logo"),
            leagueObj.optJSONObject("country")?.optString("logo"),
            leagueObj.optJSONObject("country")?.optString("flag")
        )
        for (candidate in rawCandidates) {
            val clean = candidate.trim()
            if (clean.isBlank() || clean.equals("null", ignoreCase = true)) continue
            val normalized = normalizeRemoteImageUrl(clean, "https://match-cdn.varzesh3.ir")
            if (normalized.startsWith("https://")) return normalized
        }
        return ""
    }

    /**
     * Real multi-source global team search so users can find and follow ANY club or national team
     * (not limited to teams playing today). Combines:
     * 1. WorldTeamDirectory (instant Persian/English clubs & national teams with official crests)
     * 2. ESPN public autocomplete search (`site.web.api.espn.com`) with strict 3.5s timeout
     * 3. Live Persian search endpoint (`search-api.varzesh3.ir`) with strict 3.5s timeout
     * 4. TheSportsDB public club search (`thesportsdb.com`) with strict 3.5s timeout
     * 5. Loaded matchday teams + cached adjacent-day teams (never stalls search)
     */
    suspend fun searchTeams(
        query: String,
        currentLeagues: List<LeagueGroup> = emptyList()
    ): List<TeamSearchResult> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext emptyList()

        val encodedPersian = URLEncoder.encode(cleanQuery, "UTF-8")
        val englishQuery = WorldTeamDirectory.resolveEnglishQuery(cleanQuery)
        val encodedEnglish = URLEncoder.encode(englishQuery, "UTF-8")
        val directoryMatches = WorldTeamDirectory.search(cleanQuery, limit = 18)

        val localCurrent = currentLeagues.flatMap { lg ->
            lg.matches.flatMap { m ->
                listOf(
                    TeamSearchResult(m.host, lg.title, lg.sport),
                    TeamSearchResult(m.guest, lg.title, lg.sport)
                )
            }
        }

        if (cleanQuery.length < 2) {
            return@withContext mergeAndRankTeamSearchResults(
                cleanQuery = cleanQuery,
                englishQuery = englishQuery,
                groups = listOf(localCurrent, directoryMatches)
            )
        }

        coroutineScope {
            val espnDeferred = async {
                withTimeoutOrNull(3_500L) {
                    runCatching {
                        val raw = executeGet(
                            "https://site.web.api.espn.com/apis/common/v3/search?region=us&lang=en&query=$encodedEnglish&limit=12&mode=prefix&type=team"
                        )
                        parseEspnTeamSearchJson(raw, cleanQuery)
                    }.getOrDefault(emptyList())
                }.orEmpty()
            }
            val varzesh3Deferred = async {
                withTimeoutOrNull(3_500L) {
                    runCatching {
                        val raw = executeGet("https://search-api.varzesh3.ir/v1.0/query?q=$encodedPersian")
                        parseVarzesh3TeamSearchJson(raw)
                    }.getOrDefault(emptyList())
                }.orEmpty()
            }
            val sportsDbDeferred = async {
                withTimeoutOrNull(3_500L) {
                    runCatching {
                        val raw = executeGet("https://www.thesportsdb.com/api/v1/json/3/searchteams.php?t=$encodedEnglish")
                        parseTheSportsDbTeamSearchJson(raw, cleanQuery)
                    }.getOrDefault(emptyList())
                }.orEmpty()
            }
            val adjacentDaysDeferred = async {
                val now = System.currentTimeMillis()
                if (cachedAdjacentDayTeams.isNotEmpty() && now - cachedAdjacentDayFetchedAtMs < 10 * 60_000L) {
                    return@async cachedAdjacentDayTeams
                }
                withTimeoutOrNull(2_500L) {
                    val harvested = linkedMapOf<String, TeamSearchResult>()
                    listOf("yesterday", "tomorrow").forEach { daySlug ->
                        runCatching {
                            val raw = executeGet("https://web-api.varzesh3.ir/v2.0/livescore/$daySlug")
                            val dayLeagues = parseVarzesh3LiveScoresJson(raw, effectiveNowMs())
                            dayLeagues.forEach { lg ->
                                lg.matches.forEach { m ->
                                    listOf(m.host, m.guest).forEach { t ->
                                        val key = WorldTeamDirectory.canonicalKey(t.name)
                                        if (key.isNotBlank() && !harvested.containsKey(key)) {
                                            harvested[key] = TeamSearchResult(t, lg.title, lg.sport)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val list = harvested.values.toList()
                    if (list.isNotEmpty()) {
                        cachedAdjacentDayTeams = list
                        cachedAdjacentDayFetchedAtMs = now
                    }
                    list
                }.orEmpty()
            }

            val remoteEspn = espnDeferred.await()
            val remoteV3 = varzesh3Deferred.await()
            val remoteSportsDb = sportsDbDeferred.await()
            val adjacentTeams = adjacentDaysDeferred.await()

            val normQ = WorldTeamDirectory.normalize(cleanQuery)
            val normEngQ = WorldTeamDirectory.normalize(englishQuery)

            val localFiltered = (localCurrent + adjacentTeams).filter { item ->
                val normName = WorldTeamDirectory.normalize(item.team.name)
                val normLeague = WorldTeamDirectory.normalize(item.leagueTitle)
                normName.contains(normQ) ||
                    normLeague.contains(normQ) ||
                    (normEngQ.isNotBlank() && normName.contains(normEngQ)) ||
                    WorldTeamDirectory.areTeamNamesEquivalent(item.team.name, cleanQuery)
            }

            mergeAndRankTeamSearchResults(
                cleanQuery = cleanQuery,
                englishQuery = englishQuery,
                groups = listOf(localFiltered, directoryMatches, remoteV3, remoteEspn, remoteSportsDb)
            )
        }
    }

    private fun mergeAndRankTeamSearchResults(
        cleanQuery: String,
        englishQuery: String,
        groups: List<List<TeamSearchResult>>
    ): List<TeamSearchResult> {
        val normQ = WorldTeamDirectory.normalize(cleanQuery)
        val normEngQ = WorldTeamDirectory.normalize(englishQuery)
        val merged = linkedMapOf<String, TeamSearchResult>()

        groups.forEach { list ->
            list.forEach { candidate ->
                val name = candidate.team.name.trim()
                if (name.length < 2) return@forEach
                val key = WorldTeamDirectory.canonicalKey(name)
                if (key.isBlank()) return@forEach
                val existing = merged[key]
                if (existing == null) {
                    merged[key] = candidate
                } else {
                    val bestLogo = existing.team.logoUrl.ifBlank { candidate.team.logoUrl }
                    val bestLeague = existing.leagueTitle.ifBlank { candidate.leagueTitle }
                    merged[key] = existing.copy(
                        team = existing.team.copy(logoUrl = bestLogo),
                        leagueTitle = bestLeague
                    )
                }
            }
        }

        return merged.values
            .sortedWith(
                compareByDescending<TeamSearchResult> {
                    val k = WorldTeamDirectory.normalize(it.team.name)
                    k == normQ || k == normEngQ || WorldTeamDirectory.areTeamNamesEquivalent(it.team.name, cleanQuery)
                }.thenByDescending {
                    val k = WorldTeamDirectory.normalize(it.team.name)
                    k.startsWith(normQ) || (normEngQ.isNotBlank() && k.startsWith(normEngQ))
                }.thenByDescending {
                    it.team.logoUrl.isNotBlank()
                }
            )
            .take(24)
    }

    private fun parseEspnTeamSearchJson(raw: String, originalQuery: String): List<TeamSearchResult> {
        if (raw.isBlank()) return emptyList()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList()
        val items = root.optJSONArray("items") ?: return emptyList()
        val hasPersianQuery = originalQuery.any { it in '\u0600'..'\u06FF' }
        val results = mutableListOf<TeamSearchResult>()

        for (i in 0 until minOf(items.length(), 15)) {
            val obj = items.optJSONObject(i) ?: continue
            val enName = obj.optString("displayName")
                .ifBlank { obj.optString("name") }
                .trim()
            if (enName.length < 2 || enName.equals("null", ignoreCase = true)) continue

            val imageObj = obj.optJSONObject("image")
            val sources = imageObj?.optJSONArray("sources")
            var logoUrl = ""
            if (sources != null && sources.length() > 0) {
                logoUrl = sources.optJSONObject(0)?.optString("url").orEmpty().trim()
            }
            if (logoUrl.isBlank()) {
                logoUrl = obj.optString("logo").trim()
            }
            if (logoUrl.startsWith("http://")) {
                logoUrl = logoUrl.replace("http://", "https://")
            }

            val leagueRaw = obj.optString("league")
                .ifBlank { obj.optString("sport") }
                .trim()
            val sportStr = obj.optString("sport").lowercase(Locale.ROOT)
            val sportId = when {
                sportStr.contains("basketball") -> 2
                sportStr.contains("volleyball") -> 3
                else -> 1
            }

            val directoryMatch = WorldTeamDirectory.findEntryByName(enName)
            val displayName = when {
                directoryMatch != null && hasPersianQuery -> directoryMatch.persianName
                else -> enName
            }
            val leagueTitle = directoryMatch?.leagueTitle?.ifBlank { leagueRaw } ?: leagueRaw

            results.add(
                TeamSearchResult(
                    team = TeamInfo(name = displayName, logoUrl = logoUrl.ifBlank { directoryMatch?.logoUrl.orEmpty() }),
                    leagueTitle = leagueTitle,
                    sport = sportId
                )
            )
        }
        return results
    }

    private fun parseVarzesh3TeamSearchJson(raw: String): List<TeamSearchResult> {
        if (raw.isBlank()) return emptyList()
        val parsed = runCatching { JSONTokener(raw).nextValue() }.getOrNull() ?: return emptyList()
        val results = mutableListOf<TeamSearchResult>()

        fun extractFromArray(arr: JSONArray?, assumeTeam: Boolean) {
            if (arr == null) return
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val typeStr = listOf(
                    obj.optString("type"),
                    obj.optString("entityType"),
                    obj.optString("kind"),
                    obj.optString("category")
                ).joinToString(" ").lowercase(Locale.ROOT)
                val link = obj.optString("link").ifBlank { obj.optString("url") }.lowercase(Locale.ROOT)
                val looksLikeTeam = assumeTeam ||
                    typeStr.contains("team") ||
                    typeStr.contains("club") ||
                    link.contains("/team/") ||
                    link.contains("/football/team")
                if (!looksLikeTeam) continue

                val name = listOf(
                    obj.optString("title"),
                    obj.optString("name"),
                    obj.optString("persianName"),
                    obj.optString("shortName")
                ).firstOrNull { it.isNotBlank() && !it.equals("null", ignoreCase = true) }?.trim().orEmpty()
                if (name.length < 2) continue

                val rawLogo = listOf(
                    obj.optString("logo"),
                    obj.optString("image"),
                    obj.optString("picture"),
                    obj.optString("badge"),
                    obj.optString("icon")
                ).firstOrNull { it.isNotBlank() && !it.equals("null", ignoreCase = true) }.orEmpty()
                val logoUrl = if (rawLogo.isNotBlank()) {
                    normalizeRemoteImageUrl(rawLogo, "https://match-cdn.varzesh3.ir")
                } else ""
                val league = listOf(
                    obj.optString("league"),
                    obj.optString("leagueTitle"),
                    obj.optString("country"),
                    obj.optString("subtitle")
                ).firstOrNull { it.isNotBlank() && !it.equals("null", ignoreCase = true) }?.trim().orEmpty()
                val sport = obj.optInt("sport", 1)
                results.add(TeamSearchResult(TeamInfo(name = name, logoUrl = logoUrl), league, sport))
            }
        }

        when (parsed) {
            is JSONArray -> extractFromArray(parsed, assumeTeam = false)
            is JSONObject -> {
                extractFromArray(parsed.optJSONArray("teams"), assumeTeam = true)
                extractFromArray(parsed.optJSONArray("clubs"), assumeTeam = true)
                extractFromArray(parsed.optJSONArray("items"), assumeTeam = false)
                extractFromArray(parsed.optJSONArray("results"), assumeTeam = false)
                extractFromArray(parsed.optJSONArray("data"), assumeTeam = false)
                parsed.optJSONObject("data")?.let { dataObj ->
                    extractFromArray(dataObj.optJSONArray("teams"), assumeTeam = true)
                    extractFromArray(dataObj.optJSONArray("clubs"), assumeTeam = true)
                    extractFromArray(dataObj.optJSONArray("items"), assumeTeam = false)
                }
            }
        }
        return results
    }

    private fun parseTheSportsDbTeamSearchJson(raw: String, originalQuery: String): List<TeamSearchResult> {
        if (raw.isBlank()) return emptyList()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("teams") ?: return emptyList()
        val hasPersianQuery = originalQuery.any { it in '\u0600'..'\u06FF' }
        val results = mutableListOf<TeamSearchResult>()
        for (i in 0 until minOf(arr.length(), 15)) {
            val obj = arr.optJSONObject(i) ?: continue
            val enName = obj.optString("strTeam").trim()
            if (enName.isBlank() || enName.equals("null", ignoreCase = true)) continue
            val badgeRaw = obj.optString("strBadge")
                .ifBlank { obj.optString("strTeamBadge") }
                .ifBlank { obj.optString("strLogo") }
                .trim()
            val logoUrl = if (badgeRaw.startsWith("http")) badgeRaw.replace("http://", "https://") else ""
            val league = obj.optString("strLeague")
                .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                .orEmpty()
            val sportStr = obj.optString("strSport").lowercase(Locale.ROOT)
            val sportId = when {
                sportStr.contains("basketball") -> 2
                sportStr.contains("volleyball") -> 3
                else -> 1
            }
            val directoryMatch = WorldTeamDirectory.findEntryByName(enName)
            val displayName = when {
                directoryMatch != null && hasPersianQuery -> directoryMatch.persianName
                hasPersianQuery && i == 0 && enName.equals(WorldTeamDirectory.resolveEnglishQuery(originalQuery), ignoreCase = true) ->
                    originalQuery.trim()
                else -> enName
            }
            results.add(
                TeamSearchResult(
                    team = TeamInfo(name = displayName, logoUrl = logoUrl.ifBlank { directoryMatch?.logoUrl.orEmpty() }),
                    leagueTitle = directoryMatch?.leagueTitle?.ifBlank { league } ?: league,
                    sport = sportId
                )
            )
        }
        return results
    }

    suspend fun fetchVarzesh3Events(matchId: String): List<MatchEvent> = withContext(Dispatchers.IO) {
        val raw = executeGet("https://web-api.varzesh3.ir/v2.0/livescore/football/matches/$matchId/events")
        val array = JSONArray(raw)
        val events = mutableListOf<MatchEvent>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val timeStr = obj.opt("time")?.toString()?.takeIf { it != "null" } ?: "—"
            val rawTime = obj.optInt("rawTime", timeStr.filter { it.isDigit() }.toIntOrNull() ?: 0)
            val videoLink = safeHttpsUrl(obj.optString("videoLink"), setOf("video.varzesh3.ir"))
            val rawVideoId = obj.opt("videoId")?.toString()?.takeIf { it != "null" && it.all(Char::isDigit) }
                ?: Regex("""/video/(\d+)""").find(videoLink)?.groupValues?.getOrNull(1)
                ?: ""
            val resultObj = obj.optJSONObject("matchResult")
            events.add(
                MatchEvent(
                    id = "${i}_${rawTime}_${obj.optInt("eventType")}",
                    time = timeStr,
                    rawTime = rawTime,
                    eventType = obj.optInt("eventType", 0),
                    side = obj.optInt("side", 0),
                    description = obj.optString("description").takeIf { it != "null" } ?: "",
                    decisionTitle = obj.optString("decisionTitle").takeIf { it != "null" } ?: "",
                    strikerName = obj.optString("strickerName").takeIf { it != "null" } ?: "",
                    assisterName = obj.optString("assisterName").takeIf { it != "null" } ?: "",
                    hostScore = if (resultObj != null && !resultObj.isNull("host")) resultObj.optInt("host") else null,
                    guestScore = if (resultObj != null && !resultObj.isNull("guest")) resultObj.optInt("guest") else null,
                    videoId = rawVideoId,
                    videoLink = videoLink
                )
            )
        }
        events.sortedBy { it.rawTime }
    }

    suspend fun fetchVarzesh3MatchDetails(matchId: String): MatchDetailInfo = withContext(Dispatchers.IO) {
        val pageUrl = "https://www.varzesh3.ir/football/match/$matchId/"
        val html = executeGet(pageUrl, accept = "text/html")
        val matchJson = extractNextFlightMatchData(html, matchId.toLongOrNull() ?: -1L)
            ?: throw IllegalStateException("ساختار جزئیات مسابقه در صفحه پیدا نشد.")

        val stadium = matchJson.optString("stadium").takeIf { it != "null" } ?: ""
        val refereeObj = matchJson.opt("referee")
        val referee = when (refereeObj) {
            is JSONObject -> refereeObj.optString("name").takeIf { it != "null" } ?: ""
            is String -> refereeObj.takeIf { it != "null" } ?: ""
            else -> ""
        }
        val week = matchJson.opt("week")?.toString()?.takeIf { it != "null" && it.isNotBlank() } ?: ""

        val statsArray = matchJson.optJSONArray("stats") ?: JSONArray()
        var chosenStatsSection: JSONObject? = null
        for (i in 0 until statsArray.length()) {
            val sec = statsArray.optJSONObject(i) ?: continue
            val title = sec.optString("title")
            if (title.contains("مجموع") || title.contains("کل")) {
                chosenStatsSection = sec
                break
            }
            chosenStatsSection = sec
        }

        val statEntries = mutableListOf<StatEntry>()
        val statsTitle = chosenStatsSection?.optString("title")?.ifBlank { "مجموع بازی" } ?: "مجموع بازی"
        val innerStats = chosenStatsSection?.optJSONObject("stats")
        if (innerStats != null) {
            parseStatEntry(innerStats.optJSONObject("possession"))?.let { statEntries.add(it) }
            val items = innerStats.optJSONArray("items")
            if (items != null) {
                for (i in 0 until items.length()) {
                    parseStatEntry(items.optJSONObject(i))?.let { statEntries.add(it) }
                }
            }
        }

        val lineupObj = matchJson.optJSONObject("lineup")
        val hostLineup = parseLineupSide(lineupObj?.optJSONObject("host"))
        val guestLineup = parseLineupSide(lineupObj?.optJSONObject("guest"))

        MatchDetailInfo(
            stadium = stadium,
            referee = referee,
            week = week,
            pageUrl = pageUrl,
            statsTitle = statsTitle,
            stats = statEntries,
            hostLineup = hostLineup,
            guestLineup = guestLineup
        )
    }

    suspend fun fetchVarzesh3HighlightVideo(videoId: String): HighlightVideo = withContext(Dispatchers.IO) {
        val html = executeGet("https://video.varzesh3.ir/video/$videoId/", accept = "text/html")
        val ldRegex = Regex(
            """<script\b[^>]*type=["']application/ld\+json["'][^>]*>([\s\S]*?)</script>""",
            setOf(RegexOption.IGNORE_CASE)
        )
        var videoObj: JSONObject? = null
        for (match in ldRegex.findAll(html)) {
            val rawJson = match.groupValues[1].trim()
            runCatching {
                val parsed = JSONTokener(rawJson).nextValue()
                val candidates = mutableListOf<JSONObject>()
                when (parsed) {
                    is JSONArray -> {
                        for (i in 0 until parsed.length()) {
                            parsed.optJSONObject(i)?.let { candidates.add(it) }
                        }
                    }
                    is JSONObject -> {
                        val graph = parsed.optJSONArray("@graph")
                        if (graph != null) {
                            for (i in 0 until graph.length()) {
                                graph.optJSONObject(i)?.let { candidates.add(it) }
                            }
                        } else {
                            candidates.add(parsed)
                        }
                    }
                }
                videoObj = candidates.firstOrNull { it.optString("@type") == "VideoObject" }
            }
            if (videoObj != null) break
        }

        val found = videoObj ?: throw IllegalStateException("اطلاعات ویدئوی صحنه پیدا نشد.")
        val contentUrl = found.optString("contentUrl").trim()
        val safeSrc = safeHttpsUrl(contentUrl, setOf("video-vcdn.varzesh3.ir"))
        if (safeSrc.isBlank() || !safeSrc.lowercase().substringBefore('?').endsWith(".mp4")) {
            throw IllegalStateException("فایل قابل پخش برای این صحنه پیدا نشد.")
        }
        val thumbRaw = when (val t = found.opt("thumbnailUrl")) {
            is JSONArray -> t.optString(0)
            is String -> t
            else -> ""
        }
        val poster = safeHttpsUrl(thumbRaw, setOf("video-icdn.varzesh3.ir"))
        val cleanTitle = sanitizeNewsText(found.optString("name"))
            .ifBlank { "خلاصه بازی" }
        HighlightVideo(
            id = videoId,
            title = toPersianDigits(cleanTitle),
            mp4Url = safeSrc,
            posterUrl = poster
        )
    }

    suspend fun fetchMatchHighlights(): List<MatchHighlightItem> = withContext(Dispatchers.IO) {
        val html = executeGet(
            url = "https://www.varzesh3.ir/tag/927733/%D8%AE%D9%84%D8%A7%D8%B5%D9%87-%D8%A8%D8%A7%D8%B2%DB%8C?tab=video",
            accept = "text/html"
        )
        parseMatchHighlightsHtml(html)
    }

    suspend fun fetchSportsNews(): List<NewsArticle> = fetchSportsNewsFeed().articles

    suspend fun fetchSportsNewsFeed(): NewsFeedData = withContext(Dispatchers.IO) {
        coroutineScope {
            val homeSliderDeferred = async {
                runCatching {
                    val homeHtml = executeGet("https://www.varzesh3.ir/", accept = "text/html")
                    parseVarzesh3MainSlider(homeHtml)
                }.getOrDefault(emptyList())
            }
            val rssDeferred = async {
                runCatching {
                    val rssXml = executeGet(
                        url = "https://www.varzesh3.ir/rss/all",
                        accept = "application/rss+xml, application/xml, text/xml"
                    )
                    parseVarzesh3Rss(rssXml)
                }.getOrDefault(emptyList())
            }
            val htmlDeferred = async {
                runCatching {
                    executeGet("https://www.varzesh3.ir/news", accept = "text/html")
                }.getOrDefault("")
            }

            val sliderArticles = homeSliderDeferred.await()
            val rssArticles = rssDeferred.await()
            val newsHtml = htmlDeferred.await()
            val htmlImageMap = buildMap {
                sliderArticles.forEach { slide ->
                    if (slide.imageUrl.isNotBlank()) put(slide.id, slide.imageUrl)
                }
                if (newsHtml.isNotBlank()) {
                    putAll(extractVarzesh3NewsImageMap(newsHtml))
                }
            }
            val htmlArticles = if (newsHtml.isNotBlank()) {
                parseVarzesh3NewsHtml(newsHtml, htmlImageMap)
            } else {
                emptyList()
            }

            val baseArticles = if (rssArticles.isNotEmpty()) {
                val rssIds = rssArticles.mapTo(mutableSetOf()) { it.id }
                val enrichedRss = rssArticles.map { article ->
                    if (article.imageUrl.isBlank()) {
                        val mappedImg = htmlImageMap[article.id].orEmpty()
                        if (mappedImg.isNotBlank()) article.copy(imageUrl = mappedImg) else article
                    } else {
                        article
                    }
                }
                val extraHtml = htmlArticles.filter { it.id !in rssIds && it.imageUrl.isNotBlank() }
                (enrichedRss + extraHtml).take(36)
            } else if (htmlArticles.isNotEmpty()) {
                htmlArticles.take(36)
            } else {
                sliderArticles
            }

            if (sliderArticles.isEmpty() && baseArticles.isEmpty()) {
                throw IllegalStateException("اخبار ورزشی در حال حاضر دریافت نشد.")
            }

            // Enrich any top articles still missing a real image using each article's og:image / lead photo
            val missingIndices = baseArticles.indices
                .take(18)
                .filter { baseArticles[it].imageUrl.isBlank() }

            val finalArticles = if (missingIndices.isEmpty()) {
                baseArticles
            } else {
                val semaphore = Semaphore(6)
                val resolvedMap = missingIndices.map { idx ->
                    async {
                        semaphore.withPermit {
                            val img = runCatching {
                                fetchNewsArticleOgImage(baseArticles[idx].link)
                            }.getOrDefault("")
                            idx to img
                        }
                    }
                }.awaitAll().toMap()

                baseArticles.mapIndexed { idx, article ->
                    val foundImg = resolvedMap[idx].orEmpty()
                    if (article.imageUrl.isBlank() && foundImg.isNotBlank()) {
                        article.copy(imageUrl = foundImg)
                    } else {
                        article
                    }
                }
            }

            NewsFeedData(
                sliderArticles = sliderArticles,
                articles = finalArticles
            )
        }
    }

    suspend fun fetchNewsArticleOgImage(articleUrl: String): String = withContext(Dispatchers.IO) {
        val safeUrl = safeVarzesh3MatchUrl(articleUrl)
        if (safeUrl.isBlank()) return@withContext ""
        val html = executeGet(safeUrl, accept = "text/html")
        extractOgImageUrl(html)
    }

    suspend fun fetchNewsArticleDetail(articleUrl: String): Pair<String, String> = withContext(Dispatchers.IO) {
        val safeUrl = safeVarzesh3MatchUrl(articleUrl)
        if (safeUrl.isBlank()) throw IllegalStateException("نشانی خبر نامعتبر است.")
        val html = executeGet(safeUrl, accept = "text/html")
        val ogImage = extractOgImageUrl(html)
        val body = extractArticleBodyFromHtml(html)
        body to ogImage
    }

    suspend fun fetchNewsArticleBody(articleUrl: String): String =
        fetchNewsArticleDetail(articleUrl).first

    private fun extractArticleBodyFromHtml(html: String): String =
        extractVarzesh3ArticleBody(html)

    private fun parseVarzesh3Rss(xml: String): List<NewsArticle> =
        parseVarzesh3RssFeed(xml)

    private fun parseVarzesh3NewsHtml(
        html: String,
        imageMap: Map<String, String> = extractVarzesh3NewsImageMap(html)
    ): List<NewsArticle> = parseVarzesh3NewsPageHtml(html, imageMap)

    // Anten & Aparat feeds are parsed via companion methods for unified today-only filtering and testability

    private fun mergeAparatPosterIndexes(indexes: List<AparatPosterIndex>): AparatPosterIndex {
        if (indexes.isEmpty()) return AparatPosterIndex()
        val byUuid = linkedMapOf<String, String>()
        val byTitleKey = linkedMapOf<String, String>()
        for (idx in indexes) {
            idx.byUuid.forEach { (k, v) -> if (v.isNotBlank() && !byUuid.containsKey(k)) byUuid[k] = v }
            idx.byTitleKey.forEach { (k, v) -> if (v.isNotBlank() && !byTitleKey.containsKey(k)) byTitleKey[k] = v }
        }
        return AparatPosterIndex(byUuid = byUuid, byTitleKey = byTitleKey)
    }

    private fun mergeAparatProgramSources(
        todayPrograms: List<BroadcastProgram>,
        tomorrowPrograms: List<BroadcastProgram>,
        homePrograms: List<BroadcastProgram>,
        posterIndex: AparatPosterIndex
    ): List<BroadcastProgram> {
        val byKey = linkedMapOf<String, BroadcastProgram>()

        fun upsert(program: BroadcastProgram, preferIncomingPoster: Boolean, isAuthoritativeDay: Boolean) {
            val lookupKey = program.id.trim().ifBlank { gameKey(program.title) }
            if (lookupKey.isBlank()) return
            val indexedPoster = posterIndex.findPosterFor(program.id, program.title)
            val resolvedPoster = if (preferIncomingPoster) {
                program.posterUrl.ifBlank { indexedPoster }
            } else {
                indexedPoster.ifBlank { program.posterUrl }
            }
            val normalizedProg = program.copy(posterUrl = resolvedPoster)
            val existing = byKey[lookupKey]
            if (existing == null) {
                byKey[lookupKey] = normalizedProg
            } else {
                val bestPoster = if (preferIncomingPoster) {
                    normalizedProg.posterUrl.ifBlank { existing.posterUrl }
                } else {
                    existing.posterUrl.ifBlank { normalizedProg.posterUrl }
                }
                val mergedTomorrow = if (isAuthoritativeDay) {
                    normalizedProg.isTomorrow
                } else {
                    existing.isTomorrow || normalizedProg.isTomorrow
                }
                val mergedLive = if (mergedTomorrow) {
                    false
                } else {
                    existing.isLive || normalizedProg.isLive
                }
                byKey[lookupKey] = existing.copy(
                    title = existing.title.ifBlank { normalizedProg.title },
                    time = resolveBestDisplayClockTime(existing.time, normalizedProg.time)
                        .ifBlank { existing.time.ifBlank { normalizedProg.time } },
                    isLive = mergedLive,
                    posterUrl = bestPoster,
                    hostLogoUrl = existing.hostLogoUrl.ifBlank { normalizedProg.hostLogoUrl },
                    guestLogoUrl = existing.guestLogoUrl.ifBlank { normalizedProg.guestLogoUrl },
                    leagueTitle = existing.leagueTitle.ifBlank { normalizedProg.leagueTitle },
                    isTomorrow = mergedTomorrow
                )
            }
        }

        todayPrograms.forEach { upsert(it, preferIncomingPoster = false, isAuthoritativeDay = true) }
        tomorrowPrograms.forEach { upsert(it, preferIncomingPoster = false, isAuthoritativeDay = true) }
        homePrograms.forEach { upsert(it, preferIncomingPoster = true, isAuthoritativeDay = false) }

        return byKey.values.toList()
    }

    private fun parseMatchSummary(obj: JSONObject, nowMs: Long = effectiveNowMs()): MatchSummary {
        val hostObj = obj.optJSONObject("host")
        val guestObj = obj.optJSONObject("guest")
        val goalsObj = obj.optJSONObject("goals")
        val goals = if (goalsObj != null && (!goalsObj.isNull("host") || !goalsObj.isNull("guest"))) {
            MatchGoals(
                host = if (goalsObj.isNull("host")) null else goalsObj.optInt("host"),
                guest = if (goalsObj.isNull("guest")) null else goalsObj.optInt("guest")
            )
        } else {
            null
        }
        val liveStreamLink = obj.optJSONObject("liveStream")
            ?.optString("link")
            ?.let { safeHttpsUrl(it, setOf("anten.ir", "www.anten.ir")) }
            ?: ""

        val rawIsLive = obj.optBoolean("isLive", false)
        val liveTimeStr = obj.optString("liveTime").takeIf { it != "null" } ?: ""
        val timeStr = obj.optString("time").takeIf { it != "null" } ?: ""
        val safeIsLive = rawIsLive && (
            liveTimeStr.isNotBlank() ||
                goals != null ||
                !isTehranKickoffTooFarInFutureToBeLive(
                    clockTime = timeStr,
                    isTomorrow = false,
                    nowMs = nowMs
                )
        )

        return MatchSummary(
            id = obj.opt("id")?.toString() ?: "",
            host = TeamInfo(
                id = hostObj?.opt("id")?.toString() ?: "",
                name = hostObj?.optString("name")?.ifBlank { "میزبان" } ?: "میزبان",
                logoUrl = safeHttpsUrl(hostObj?.optString("logo") ?: "", setOf("match-cdn.varzesh3.ir"))
            ),
            guest = TeamInfo(
                id = guestObj?.opt("id")?.toString() ?: "",
                name = guestObj?.optString("name")?.ifBlank { "میهمان" } ?: "میهمان",
                logoUrl = safeHttpsUrl(guestObj?.optString("logo") ?: "", setOf("match-cdn.varzesh3.ir"))
            ),
            goals = goals,
            isLive = safeIsLive,
            liveTime = liveTimeStr,
            statusTitle = obj.optString("statusTitle").takeIf { it != "null" } ?: "",
            time = timeStr,
            date = obj.optString("date").takeIf { it != "null" } ?: "",
            startOnUtc = obj.optString("startOnUtc").takeIf { it != "null" } ?: "",
            link = obj.optString("link").takeIf { it != "null" } ?: "",
            liveStreamLink = liveStreamLink
        )
    }

    private fun parseStatEntry(obj: JSONObject?): StatEntry? {
        if (obj == null) return null
        val title = obj.optString("title").takeIf { it != "null" && it.isNotBlank() } ?: return null
        val hostObj = obj.optJSONObject("host")
        val guestObj = obj.optJSONObject("guest")
        val hostVal = hostObj?.opt("value")?.toString()?.takeIf { it != "null" } ?: "—"
        val guestVal = guestObj?.opt("value")?.toString()?.takeIf { it != "null" } ?: "—"
        var hostPct = hostObj?.optDouble("percent", Double.NaN) ?: Double.NaN
        if (hostPct.isNaN() || hostPct <= 0.0) {
            val hNum = hostVal.replace("%", "").trim().toDoubleOrNull()
            val gNum = guestVal.replace("%", "").trim().toDoubleOrNull()
            hostPct = if (hNum != null && gNum != null && (hNum + gNum) > 0.0) {
                (100.0 * hNum) / (hNum + gNum)
            } else {
                50.0
            }
        }
        return StatEntry(
            title = title,
            hostValue = hostVal,
            guestValue = guestVal,
            hostPercent = hostPct.toFloat().coerceIn(0f, 100f)
        )
    }

    private fun parseLineupSide(obj: JSONObject?): LineupSide? {
        if (obj == null) return null
        val formation = obj.optString("formation").takeIf { it != "null" } ?: ""
        val coachRaw = obj.opt("coach")
        val coach = when (coachRaw) {
            is JSONObject -> coachRaw.optString("name").takeIf { it != "null" } ?: ""
            is String -> coachRaw.takeIf { it != "null" } ?: ""
            else -> ""
        }
        val starters = mutableListOf<LineupPlayer>()
        val lines = obj.optJSONArray("formationLines")
        if (lines != null) {
            for (i in 0 until lines.length()) {
                val lineObj = lines.optJSONObject(i) ?: continue
                val players = lineObj.optJSONArray("players") ?: continue
                for (p in 0 until players.length()) {
                    parseLineupPlayer(players.optJSONObject(p))?.let { starters.add(it) }
                }
            }
        }
        val bench = mutableListOf<LineupPlayer>()
        val benchArr = obj.optJSONArray("benchedPlayers")
        if (benchArr != null) {
            for (p in 0 until benchArr.length()) {
                parseLineupPlayer(benchArr.optJSONObject(p))?.let { bench.add(it) }
            }
        }
        if (starters.isEmpty() && bench.isEmpty() && formation.isBlank() && coach.isBlank()) return null
        return LineupSide(
            formation = formation,
            coach = coach,
            starters = starters,
            bench = bench
        )
    }

    private fun parseLineupPlayer(obj: JSONObject?): LineupPlayer? {
        if (obj == null) return null
        val name = obj.optString("name").takeIf { it != "null" && it.isNotBlank() } ?: "بازیکن"
        val number = obj.opt("shirtNumber")?.toString()?.takeIf { it != "null" } ?: ""
        val score = obj.opt("score")?.toString()?.takeIf { it != "null" && it != "0" } ?: ""
        return LineupPlayer(
            name = name,
            shirtNumber = number,
            isCaptain = obj.optBoolean("isCaptain", false),
            isManOfTheMatch = obj.optBoolean("isManOfTheMatch", false),
            score = score,
            portraitUrl = safeHttpsUrl(obj.optString("portrait"), setOf("match-cdn.varzesh3.ir"))
        )
    }

    private fun extractNextFlightMatchData(html: String, targetId: Long): JSONObject? {
        val scriptRegex = Regex("""<script>self\.__next_f\.push\((\[1,[\s\S]*?\])\)</script>""")
        for (match in scriptRegex.findAll(html)) {
            val rawFrame = match.groupValues[1]
            if (!rawFrame.contains("lineup") && !rawFrame.contains("stats")) continue
            val result = runCatching {
                val frame = JSONArray(rawFrame)
                val content = frame.optString(1)
                val sep = content.indexOf(':')
                if (sep == -1) return@runCatching null
                val flightValue = JSONTokener(content.substring(sep + 1)).nextValue()
                findMatchJson(flightValue, targetId, 0)
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    private fun findMatchJson(value: Any?, targetId: Long, depth: Int): JSONObject? {
        if (value == null || depth > 16) return null
        when (value) {
            is JSONObject -> {
                if (value.optLong("id", -1L) == targetId &&
                    value.has("host") &&
                    value.has("guest") &&
                    (value.has("lineup") || value.has("stats"))
                ) {
                    return value
                }
                val keys = value.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val found = findMatchJson(value.opt(key), targetId, depth + 1)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until value.length()) {
                    val found = findMatchJson(value.opt(i), targetId, depth + 1)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun executeAparatGet(
        pathAndQuery: String,
        accept: String = "application/json, text/plain, */*",
        preferIrHost: Boolean = true,
        useBroadcastProxy: Boolean = false
    ): String {
        val defaultHosts = if (preferIrHost) {
            listOf("https://www.aparatsport.ir", "https://www.aparatsport.com")
        } else {
            listOf("https://www.aparatsport.com", "https://www.aparatsport.ir")
        }
        val sticky = preferredAparatHost
        val hosts = if (sticky != null && sticky in defaultHosts) {
            listOf(sticky) + defaultHosts.filterNot { it == sticky }
        } else {
            defaultHosts
        }
        var lastError: Throwable? = null
        for ((index, host) in hosts.withIndex()) {
            val url = "$host$pathAndQuery"
            val request = Request.Builder()
                .url(url)
                .header("Accept", accept)
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Referer", "$host/")
                .header("Origin", host)
                .header("Accept-Language", "fa-IR,fa;q=0.9,en-US;q=0.8,en;q=0.7")
                .build()
            val httpClient = resolveHttpClient(
                useBroadcastProxy = useBroadcastProxy,
                fastFailover = index < hosts.lastIndex
            )
            try {
                val body = executeRequest(request, httpClient)
                val trimmed = body.trimStart()
                if (accept.contains("json", ignoreCase = true) &&
                    trimmed.isNotEmpty() &&
                    !trimmed.startsWith("{") &&
                    !trimmed.startsWith("[")
                ) {
                    lastError = IllegalStateException("پاسخ نامعتبر از $host")
                    continue
                }
                if (trimmed.isEmpty()) {
                    lastError = IllegalStateException("پاسخ خالی از $host")
                    continue
                }
                preferredAparatHost = host
                return body
            } catch (e: Throwable) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("خطا در اتصال به سرور پخش")
    }

    private fun executeGet(
        url: String,
        bearerToken: String = "",
        accept: String = "application/json",
        useBroadcastProxy: Boolean = false
    ): String {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", accept)
            .header("User-Agent", BROWSER_USER_AGENT)
            .header("Accept-Language", "fa-IR,fa;q=0.9,en-US;q=0.8,en;q=0.7")
        if (url.contains("anten.ir", ignoreCase = true) || url.contains("antenapi.com", ignoreCase = true)) {
            builder.header("Referer", ANTEN_REFERER)
            builder.header("Origin", ANTEN_DEFAULT_HOST)
        }
        if (bearerToken.isNotBlank()) {
            builder.header("Authorization", "Bearer ${bearerToken.trim()}")
        }
        return executeRequest(builder.build(), resolveHttpClient(useBroadcastProxy = useBroadcastProxy))
    }

    private fun executeRequest(request: Request, httpClient: OkHttpClient = client): String {
        httpClient.newCall(request).execute().use { response ->
            response.header("Date")?.let { dateHeader ->
                parseHttpDateHeaderMs(dateHeader)?.let { serverMs ->
                    lastServerNowMs = serverMs
                    lastServerCapturedAtMs = System.currentTimeMillis()
                }
            }
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = runCatching { JSONObject(bodyStr).optString("error") }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "خطای سرور (${response.code})"
                throw HttpStatusException(response.code, errMsg)
            }
            return bodyStr
        }
    }

    data class AparatPosterIndex(
        val byUuid: Map<String, String> = emptyMap(),
        val byTitleKey: Map<String, String> = emptyMap()
    ) {
        fun findPosterFor(uuid: String, title: String): String {
            if (uuid.isNotBlank()) {
                byUuid[uuid]?.takeIf { it.isNotBlank() }?.let { return it }
            }
            val key = gameKey(title)
            if (key.isNotBlank()) {
                byTitleKey[key]?.takeIf { it.isNotBlank() }?.let { return it }
                val tokens = key.split('|', ' ').filter { it.length >= 3 }
                if (tokens.size >= 2) {
                    byTitleKey.entries.firstOrNull { (k, _) ->
                        tokens.all { tok -> k.contains(tok) }
                    }?.value?.let { return it }
                }
            }
            return ""
        }
    }

    data class AparatHomeDataResult(
        val programs: List<BroadcastProgram> = emptyList(),
        val posterIndex: AparatPosterIndex = AparatPosterIndex()
    )

    companion object {
        const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        const val ANTEN_DEFAULT_HOST = "https://www.anten.ir"
        const val ANTEN_REFERER = "https://www.anten.ir/"
        const val ANTEN_MAPI_PROGRAMS_URL = "https://mapi.antenapi.com/v4.3/programs"
        const val APARAT_DEFAULT_HOST = "https://www.aparatsport.ir"
        const val APARAT_REFERER = "https://www.aparatsport.ir/"
        const val IMAGE_ACCEPT_HEADER = "image/webp,image/jpeg,image/png,image/*;q=0.8"

        private val TEHRAN_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Tehran")
        private val PROTOCOL_LESS_HOST_REGEX = Regex("""^[a-zA-Z0-9-]+(?:\.[a-zA-Z0-9-]+)+/""")
        private val APARAT_MATCH_PATH_UUID_REGEX = Regex("""/(?:m|match|live)/([A-Za-z0-9_-]{3,48})""")
        private val ISO_DATE_TIME_REGEX = Regex("""(20\d{2}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:?\d{2}))""")
        private val GREGORIAN_DATE_REGEX = Regex("""(?<!\d)(20\d{2})[-/](\d{1,2})[-/](\d{1,2})(?!\d)""")
        private val JALALI_DATE_REGEX = Regex("""(?<!\d)(1[34]\d{2})[-/](\d{1,2})[-/](\d{1,2})(?!\d)""")
        private val PERSIAN_MONTH_NAMES = listOf(
            "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
            "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
        )
        private val PERSIAN_DAY_MONTH_REGEX = Regex(
            """(?<!\d)(\d{1,2})\s+(${PERSIAN_MONTH_NAMES.joinToString("|")})(?![\u0600-\u06FFa-zA-Z])"""
        )

        fun parseHttpDateHeaderMs(headerValue: String): Long? {
            val trimmed = headerValue.trim()
            if (trimmed.isBlank()) return null
            val patterns = listOf(
                "EEE, dd MMM yyyy HH:mm:ss zzz",
                "EEE, dd-MMM-yy HH:mm:ss zzz",
                "EEE MMM d HH:mm:ss yyyy"
            )
            for (pattern in patterns) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("GMT")
                    }.parse(trimmed)?.time
                }.getOrNull()
                if (parsed != null) return parsed
            }
            return null
        }

        fun refererForImageUrl(url: String): String {
            val lower = url.lowercase(Locale.US)
            return when {
                lower.contains("anten.ir") -> ANTEN_REFERER
                lower.contains("aparatsport.com") -> "https://www.aparatsport.com/"
                lower.contains("aparatsport.ir") || lower.contains("aparat.com") -> APARAT_REFERER
                lower.contains("varzesh3.ir") -> "https://www.varzesh3.ir/"
                else -> ANTEN_REFERER
            }
        }

        fun toAsciiDigits(input: String): String {
            if (input.isEmpty()) return input
            val sb = StringBuilder(input.length)
            for (ch in input) {
                when (ch) {
                    in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                    in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
            val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
            val gy2 = if (gm > 2) gy + 1 else gy
            var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
            var jy = -1595 + (33 * (days / 12053))
            days %= 12053
            jy += 4 * (days / 1461)
            days %= 1461
            if (days > 365) {
                jy += (days - 1) / 365
                days = (days - 1) % 365
            }
            val jm: Int
            val jd: Int
            if (days < 186) {
                jm = 1 + (days / 31)
                jd = 1 + (days % 31)
            } else {
                jm = 7 + ((days - 186) / 30)
                jd = 1 + ((days - 186) % 30)
            }
            return Triple(jy, jm, jd)
        }

        fun currentTehranIsoDate(nowMs: Long = System.currentTimeMillis()): String {
            val cal = Calendar.getInstance(TEHRAN_TIME_ZONE, Locale.US)
            cal.timeInMillis = nowMs
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH) + 1
            val d = cal.get(Calendar.DAY_OF_MONTH)
            return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
        }

        fun currentTehranJalaliDate(nowMs: Long = System.currentTimeMillis()): String {
            val cal = Calendar.getInstance(TEHRAN_TIME_ZONE, Locale.US)
            cal.timeInMillis = nowMs
            val (jy, jm, jd) = gregorianToJalali(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
            return String.format(Locale.US, "%04d/%02d/%02d", jy, jm, jd)
        }

        private fun tehranIsoDateFromEpoch(rawEpoch: Long): String {
            val millis = if (rawEpoch < 100_000_000_000L) rawEpoch * 1000L else rawEpoch
            return currentTehranIsoDate(millis)
        }

        private fun extractExplicitIsoDate(raw: String): String? {
            val ascii = toAsciiDigits(raw).trim()
            if (ascii.isBlank()) return null
            ISO_DATE_TIME_REGEX.find(ascii)?.groupValues?.getOrNull(1)?.let { isoTs ->
                val patterns = listOf(
                    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                    "yyyy-MM-dd'T'HH:mm:ss'Z'",
                    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                    "yyyy-MM-dd'T'HH:mm:ssXXX",
                    "yyyy-MM-dd'T'HH:mm:ssZ"
                )
                for (pattern in patterns) {
                    val parsedDate = runCatching {
                        SimpleDateFormat(pattern, Locale.US).apply {
                            if (pattern.endsWith("'Z'")) timeZone = TimeZone.getTimeZone("UTC")
                        }.parse(isoTs)
                    }.getOrNull()
                    if (parsedDate != null) {
                        return currentTehranIsoDate(parsedDate.time)
                    }
                }
            }
            val match = GREGORIAN_DATE_REGEX.find(ascii) ?: return null
            val y = match.groupValues[1].toIntOrNull() ?: return null
            val m = match.groupValues[2].toIntOrNull() ?: return null
            val d = match.groupValues[3].toIntOrNull() ?: return null
            if (m !in 1..12 || d !in 1..31) return null
            return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
        }

        private fun extractExplicitJalaliDate(raw: String): String? {
            val ascii = toAsciiDigits(raw).trim()
            if (ascii.isBlank()) return null
            val match = JALALI_DATE_REGEX.find(ascii) ?: return null
            val y = match.groupValues[1].toIntOrNull() ?: return null
            val m = match.groupValues[2].toIntOrNull() ?: return null
            val d = match.groupValues[3].toIntOrNull() ?: return null
            if (m !in 1..12 || d !in 1..31) return null
            return String.format(Locale.US, "%04d/%02d/%02d", y, m, d)
        }

        enum class ScheduleDay { YESTERDAY, TODAY, TOMORROW, OTHER }

        fun mergePostMidnightLiveScoreLeagues(
            todayLeagues: List<LeagueGroup>,
            yesterdayLeagues: List<LeagueGroup>
        ): List<LeagueGroup> {
            val existingIds = todayLeagues
                .flatMap { it.matches }
                .map { it.id }
                .filter { it.isNotBlank() }
                .toMutableSet()
            val carryByLeagueKey = linkedMapOf<Pair<Int, String>, MutableList<MatchSummary>>()
            val carryLeagueMeta = linkedMapOf<Pair<Int, String>, Triple<Int, String, String>>()

            for (league in yesterdayLeagues) {
                val liveMatches = league.matches.filter { match ->
                    match.isLive && (match.id.isBlank() || existingIds.add(match.id))
                }
                if (liveMatches.isEmpty()) continue
                val key = league.sport to normalizeDateLabel(league.title)
                carryByLeagueKey.getOrPut(key) { mutableListOf() }.addAll(liveMatches)
                val existingMeta = carryLeagueMeta[key]
                if (existingMeta == null || (existingMeta.third.isBlank() && league.logoUrl.isNotBlank())) {
                    carryLeagueMeta[key] = Triple(league.sport, league.title, league.logoUrl)
                }
            }
            if (carryByLeagueKey.isEmpty()) return todayLeagues

            val merged = mutableListOf<LeagueGroup>()
            val consumedKeys = mutableSetOf<Pair<Int, String>>()
            for (league in todayLeagues) {
                val key = league.sport to normalizeDateLabel(league.title)
                val extra = carryByLeagueKey[key]
                if (extra != null) {
                    consumedKeys.add(key)
                    val resolvedLogo = league.logoUrl.ifBlank { carryLeagueMeta[key]?.third.orEmpty() }
                    merged.add(league.copy(matches = extra + league.matches, logoUrl = resolvedLogo))
                } else {
                    merged.add(league)
                }
            }
            val newCarryLeagues = carryByLeagueKey
                .filterKeys { it !in consumedKeys }
                .map { (key, matches) ->
                    val (sport, title, logoUrl) = carryLeagueMeta.getValue(key)
                    LeagueGroup(title = title, sport = sport, matches = matches, logoUrl = logoUrl)
                }
            return newCarryLeagues + merged
        }

        private fun isoDateDayDiff(isoA: String, isoB: String): Int? {
            return runCatching {
                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TEHRAN_TIME_ZONE }
                val a = fmt.parse(isoA) ?: return null
                val b = fmt.parse(isoB) ?: return null
                kotlin.math.abs(((a.time - b.time) / 86_400_000L).toInt())
            }.getOrNull()
        }

        private fun jalaliFromIsoDate(isoDate: String): String {
            return runCatching {
                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TEHRAN_TIME_ZONE }
                val date = fmt.parse(isoDate) ?: return ""
                val cal = Calendar.getInstance(TEHRAN_TIME_ZONE, Locale.US).apply { time = date }
                val (jy, jm, jd) = gregorianToJalali(
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH)
                )
                String.format(Locale.US, "%04d/%02d/%02d", jy, jm, jd)
            }.getOrDefault("")
        }

        private fun extractAnyExplicitIsoDate(obj: JSONObject, fallbackObj: JSONObject? = null): String? {
            val nodes = listOfNotNull(obj, fallbackObj)
            for (node in nodes) {
                readExplicitEpoch(
                    node,
                    "start_time_timestamp", "startTimestamp", "start_timestamp",
                    "kickoff_timestamp", "event_timestamp", "timestamp"
                )?.let { ts -> return tehranIsoDateFromEpoch(ts) }
            }
            val dateKeys = listOf(
                "startAt", "streamStartAt", "start_at", "stream_start_at",
                "startOnUtc", "start_on_utc", "startDate", "start_date",
                "programDate", "program_date", "match_date", "date",
                "gregorianDate", "gregorian_date", "start_time_date", "time"
            )
            for (node in nodes) {
                for (k in dateKeys) {
                    val txt = node.optString(k)
                    extractExplicitIsoDate(txt)?.let { return it }
                }
            }
            return null
        }

        private fun nextIsoDate(isoDate: String, daysAhead: Int = 1): String {
            return runCatching {
                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TEHRAN_TIME_ZONE }
                val date = fmt.parse(isoDate) ?: return ""
                val cal = Calendar.getInstance(TEHRAN_TIME_ZONE, Locale.US).apply {
                    time = date
                    add(Calendar.DAY_OF_MONTH, daysAhead)
                }
                fmt.format(cal.time)
            }.getOrDefault("")
        }

        private fun nextJalaliDate(todayIsoDate: String, todayJalaliDate: String, daysAhead: Int = 1): String {
            val fromIso = runCatching {
                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TEHRAN_TIME_ZONE }
                val date = fmt.parse(todayIsoDate) ?: return@runCatching ""
                val cal = Calendar.getInstance(TEHRAN_TIME_ZONE, Locale.US).apply {
                    time = date
                    add(Calendar.DAY_OF_MONTH, daysAhead)
                }
                val (jy, jm, jd) = gregorianToJalali(
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH)
                )
                String.format(Locale.US, "%04d/%02d/%02d", jy, jm, jd)
            }.getOrDefault("")
            if (fromIso.isNotBlank()) return fromIso

            val parts = todayJalaliDate.split('/')
            val y = parts.getOrNull(0)?.toIntOrNull() ?: return ""
            val m = parts.getOrNull(1)?.toIntOrNull() ?: return ""
            val d = parts.getOrNull(2)?.toIntOrNull() ?: return ""
            val maxDay = when {
                m <= 6 -> 31
                m <= 11 -> 30
                else -> 29
            }
            var ny = y
            var nm = m
            var nd = d + daysAhead
            if (nd > maxDay) {
                nd -= maxDay
                nm += 1
                if (nm > 12) {
                    nm = 1
                    ny += 1
                }
            } else if (nd < 1) {
                nm -= 1
                if (nm < 1) {
                    nm = 12
                    ny -= 1
                }
                val prevMax = when {
                    nm <= 6 -> 31
                    nm <= 11 -> 30
                    else -> 29
                }
                nd += prevMax
            }
            return String.format(Locale.US, "%04d/%02d/%02d", ny, nm, nd)
        }

        private fun isLateNightEarlyMorningClock(clockPersianOrAscii: String): Boolean {
            val ascii = toAsciiDigits(clockPersianOrAscii).trim()
            val hour = ascii.substringBefore(':').toIntOrNull() ?: return false
            return hour in 0..3
        }

        private fun normalizeDateLabel(rawText: String): String =
            toAsciiDigits(rawText.trim())
                .replace('ي', 'ی')
                .replace('ك', 'ک')
                .replace('\u200C', ' ')
                .replace(Regex("""\s+"""), " ")
                .lowercase(Locale.US)

        private fun isExplicitlyYesterdayLabel(rawText: String): Boolean {
            val norm = normalizeDateLabel(rawText)
            return norm.contains("دیروز") || norm.contains("yesterday")
        }

        private fun isExplicitlyOutsideWindowLabel(rawText: String): Boolean {
            val norm = normalizeDateLabel(rawText)
            return norm.contains("پس فردا") || norm.contains("پریروز")
        }

        private fun isExplicitlyTomorrowLabel(rawText: String): Boolean {
            val norm = normalizeDateLabel(rawText)
            if (norm.contains("پس فردا")) return false
            return norm.contains("فردا") || norm.contains("tomorrow")
        }

        fun classifyTextScheduleDay(
            rawText: String,
            todayIsoDate: String,
            todayJalaliDate: String,
            allowLateNightNextDay: Boolean = false,
            fallbackClockText: String = ""
        ): ScheduleDay? {
            val trimmed = rawText.trim()
            if (trimmed.isBlank() || trimmed.equals("null", ignoreCase = true)) return null
            val norm = normalizeDateLabel(trimmed)

            if (isExplicitlyOutsideWindowLabel(norm)) {
                return ScheduleDay.OTHER
            }
            if (isExplicitlyYesterdayLabel(norm)) {
                return ScheduleDay.YESTERDAY
            }
            if (isExplicitlyTomorrowLabel(norm)) {
                return ScheduleDay.TOMORROW
            }
            if (norm.contains("امروز") || norm.contains("today")) {
                return ScheduleDay.TODAY
            }

            val yesterdayIsoDate = nextIsoDate(todayIsoDate, -1)
            val tomorrowIsoDate = nextIsoDate(todayIsoDate, 1)
            val dayAfterTomorrowIso = nextIsoDate(todayIsoDate, 2)
            val yesterdayJalaliDate = nextJalaliDate(todayIsoDate, todayJalaliDate, -1)
            val tomorrowJalaliDate = nextJalaliDate(todayIsoDate, todayJalaliDate, 1)

            extractExplicitIsoDate(norm)?.let { iso ->
                if (iso == yesterdayIsoDate) return ScheduleDay.YESTERDAY
                if (iso == todayIsoDate) return ScheduleDay.TODAY
                if (iso == tomorrowIsoDate) {
                    if (allowLateNightNextDay) {
                        val clock = extractClockTimeFromText(norm).ifBlank { extractClockTimeFromText(fallbackClockText) }
                        if (isLateNightEarlyMorningClock(clock)) return ScheduleDay.TODAY
                    }
                    return ScheduleDay.TOMORROW
                }
                if (allowLateNightNextDay && iso == dayAfterTomorrowIso) {
                    val clock = extractClockTimeFromText(norm).ifBlank { extractClockTimeFromText(fallbackClockText) }
                    if (isLateNightEarlyMorningClock(clock)) return ScheduleDay.TOMORROW
                }
                return ScheduleDay.OTHER
            }
            extractExplicitJalaliDate(norm)?.let { jalali ->
                return when (jalali) {
                    yesterdayJalaliDate -> ScheduleDay.YESTERDAY
                    todayJalaliDate -> ScheduleDay.TODAY
                    tomorrowJalaliDate -> ScheduleDay.TOMORROW
                    else -> ScheduleDay.OTHER
                }
            }
            PERSIAN_DAY_MONTH_REGEX.find(norm)?.let { m ->
                val day = m.groupValues[1].toIntOrNull()
                val monthIdx = PERSIAN_MONTH_NAMES.indexOf(m.groupValues[2]) + 1
                val yestParts = yesterdayJalaliDate.split('/')
                val yestMonth = yestParts.getOrNull(1)?.toIntOrNull()
                val yestDay = yestParts.getOrNull(2)?.toIntOrNull()
                val todayParts = todayJalaliDate.split('/')
                val todayMonth = todayParts.getOrNull(1)?.toIntOrNull()
                val todayDay = todayParts.getOrNull(2)?.toIntOrNull()
                val tmrwParts = tomorrowJalaliDate.split('/')
                val tmrwMonth = tmrwParts.getOrNull(1)?.toIntOrNull()
                val tmrwDay = tmrwParts.getOrNull(2)?.toIntOrNull()
                if (day != null && monthIdx in 1..12 && todayMonth != null && todayDay != null) {
                    if (yestMonth != null && yestDay != null && monthIdx == yestMonth && day == yestDay) {
                        return ScheduleDay.YESTERDAY
                    }
                    if (monthIdx == todayMonth && day == todayDay) return ScheduleDay.TODAY
                    if (tmrwMonth != null && tmrwDay != null && monthIdx == tmrwMonth && day == tmrwDay) {
                        return ScheduleDay.TOMORROW
                    }
                    return ScheduleDay.OTHER
                }
            }
            return null
        }

        private fun readExplicitBoolean(obj: JSONObject, vararg keys: String): Boolean? {
            for (k in keys) {
                if (!obj.has(k) || obj.isNull(k)) continue
                val v = obj.opt(k)
                when (v) {
                    is Boolean -> return v
                    is Number -> return v.toInt() != 0
                    is String -> {
                        val s = v.trim().lowercase(Locale.US)
                        if (s == "true" || s == "1" || s == "yes") return true
                        if (s == "false" || s == "0" || s == "no") return false
                    }
                }
            }
            return null
        }

        private fun readExplicitInt(obj: JSONObject, vararg keys: String): Int? {
            for (k in keys) {
                if (!obj.has(k) || obj.isNull(k)) continue
                val v = obj.opt(k)
                when (v) {
                    is Number -> return v.toInt()
                    is String -> toAsciiDigits(v).trim().toIntOrNull()?.let { return it }
                }
            }
            return null
        }

        fun extractProgramIsLive(
            obj: JSONObject,
            fallbackObj: JSONObject? = null,
            forceLive: Boolean = false,
            nowMs: Long = System.currentTimeMillis(),
            clockCheckNowMs: Long? = null,
            isYesterdayCarryover: Boolean = false
        ): Boolean {
            val nodes = buildList {
                add(obj)
                obj.optJSONObject("program")?.let { add(it) }
                obj.optJSONObject("attributes")?.let { add(it) }
                obj.optJSONObject("layoutData")?.let { add(it) }
                obj.optJSONObject("liveStream")?.let { add(it) }
                obj.optJSONObject("stream")?.let { add(it) }
                if (fallbackObj != null && fallbackObj !== obj) {
                    add(fallbackObj)
                    fallbackObj.optJSONObject("attributes")?.let { add(it) }
                }
            }

            // 1. Explicit NOT-LIVE / FINISHED / FUTURE-COUNTDOWN guards ALWAYS win first.
            val finishedKeys = arrayOf("isFinished", "is_finished", "finished", "isEnded", "is_ended", "ended")
            if (nodes.any { readExplicitBoolean(it, *finishedKeys) == true }) return false

            for (node in nodes) {
                val remSec = readExplicitInt(node, "remainingToStart", "remaining_to_start")
                if (remSec != null && remSec > 60) return false
            }

            val numericStatusKeys = arrayOf("status", "programStatus", "program_status")
            var hasAntenLiveStatusCode = false
            for (node in nodes) {
                for (k in numericStatusKeys) {
                    if (!node.has(k) || node.isNull(k)) continue
                    val rawVal = node.opt(k)
                    val intStatus = when (rawVal) {
                        is Number -> rawVal.toInt()
                        is String -> toAsciiDigits(rawVal).trim().toIntOrNull()
                        else -> null
                    }
                    // Anten v4.3 status codes: 1 = upcoming/scheduled, 2 = live on air, 3/4 = finished/ended
                    if (intStatus != null) {
                        if (intStatus == 1 || intStatus >= 3) return false
                        if (intStatus == 2) hasAntenLiveStatusCode = true
                    }
                }
            }

            val statusKeys = listOf(
                "status", "state", "programStatus", "program_status",
                "matchStatus", "match_status", "broadcastStatus", "broadcast_status",
                "liveStatus", "live_status", "eventStatus", "event_status",
                "statusText", "status_text"
            )
            val negativeTokens = listOf(
                "not_live", "notlive", "not_started", "notstarted", "upcoming",
                "scheduled", "ended", "finished", "cancel", "postponed",
                "پایان", "آینده", "لغو", "به تعویق", "شروع نشده"
            )
            val positiveTokens = listOf(
                "live", "on_air", "onair", "in_play", "inplay",
                "playing", "broadcasting", "streaming",
                "در حال پخش"
            )
            for (node in nodes) {
                for (k in statusKeys) {
                    if (!node.has(k) || node.isNull(k)) continue
                    val rawVal = node.opt(k)
                    if (rawVal is JSONObject) continue
                    val txt = rawVal?.toString()?.trim()?.lowercase(Locale.US) ?: continue
                    if (txt.isBlank() || txt == "null") continue
                    if (negativeTokens.any { txt.contains(it) }) return false
                }
            }

            // 1b. Future kickoff & stale yesterday carryover time guard:
            // - A game scheduled > 15 min in the future cannot be marked live regardless of section bucket or stale flags.
            // - A match from yesterday's date can only remain live during the post-midnight carryover window (00:00..04:59)
            //   within 4.5 hours of its late-evening kickoff.
            if (clockCheckNowMs != null) {
                for (node in nodes) {
                    val startEpoch = readExplicitEpoch(
                        node,
                        "start_time_timestamp", "startTimestamp", "start_timestamp", "kickoff_timestamp"
                    )
                    if (startEpoch != null) {
                        val startMs = if (startEpoch < 100_000_000_000L) startEpoch * 1000L else startEpoch
                        if (startMs - clockCheckNowMs > 15 * 60_000L) return false
                        if (isYesterdayCarryover && clockCheckNowMs - startMs > 270 * 60_000L) return false
                    }
                }
                val itemClockTime = extractProgramClockTime(obj, fallbackObj)
                if (isYesterdayCarryover) {
                    if (!isTehranPostMidnightCarryoverHour(clockCheckNowMs)) return false
                    if (itemClockTime.isNotBlank() && !isLateEveningCarryoverKickoff(itemClockTime, clockCheckNowMs)) {
                        return false
                    }
                } else if (itemClockTime.isNotBlank() &&
                    isTehranKickoffTooFarInFutureToBeLive(
                        clockTime = itemClockTime,
                        isTomorrow = false,
                        nowMs = clockCheckNowMs
                    )
                ) {
                    return false
                }
            }

            // Explicit false on live-now flags blocks section-bucket forceLive (e.g. Aparat "live" section listing
            // scheduled matches with is_live=0/false), while Anten v4.3 status==2 still wins below.
            val strictLiveFlagKeys = arrayOf(
                "is_live", "isLive", "live",
                "is_on_air", "isOnAir", "on_air", "onAir",
                "is_live_now", "isLiveNow"
            )
            val explicitlyNotLiveFlag = !hasAntenLiveStatusCode && nodes.any {
                readExplicitBoolean(it, *strictLiveFlagKeys) == false
            }

            if (forceLive && !explicitlyNotLiveFlag) return true

            val boolKeys = arrayOf(
                "live", "isLive", "is_live",
                "isOnAir", "is_on_air", "onAir", "on_air",
                "isPlaying", "is_playing", "playing",
                "inPlay", "in_play",
                "isLiveNow", "is_live_now", "isStreaming", "is_streaming"
            )
            for (node in nodes) {
                if (readExplicitBoolean(node, *boolKeys) == true) return true
            }

            // Anten v4.3 marks currently airing live broadcasts via numeric status == 2 (with isLive == false)
            if (hasAntenLiveStatusCode) return true

            for (node in nodes) {
                for (k in statusKeys) {
                    if (!node.has(k) || node.isNull(k)) continue
                    val rawVal = node.opt(k)
                    if (rawVal is JSONObject) {
                        if (readExplicitBoolean(rawVal, *boolKeys) == true) return true
                        continue
                    }
                    val txt = rawVal?.toString()?.trim()?.lowercase(Locale.US) ?: continue
                    if (txt.isBlank() || txt == "null") continue
                    if (txt == "زنده" || positiveTokens.any { txt.contains(it) }) {
                        return true
                    }
                }
            }

            // Explicit start/end epoch window if both are present and not explicitly finished
            val effectiveEpochCheckMs = clockCheckNowMs ?: nowMs
            for (node in nodes) {
                val startEpoch = readExplicitEpoch(
                    node,
                    "start_time_timestamp", "startTimestamp", "start_timestamp", "kickoff_timestamp"
                )
                val endEpoch = readExplicitEpoch(
                    node,
                    "end_time_timestamp", "endTimestamp", "end_timestamp"
                )
                if (startEpoch != null && endEpoch != null && endEpoch > startEpoch) {
                    val startMs = if (startEpoch < 100_000_000_000L) startEpoch * 1000L else startEpoch
                    val endMs = if (endEpoch < 100_000_000_000L) endEpoch * 1000L else endEpoch
                    if (effectiveEpochCheckMs in startMs..endMs) return true
                }
            }
            return false
        }

        fun isTehranPostMidnightCarryoverHour(nowMs: Long = System.currentTimeMillis()): Boolean {
            val nowCal = Calendar.getInstance(TEHRAN_TIME_ZONE, Locale.US).apply { timeInMillis = nowMs }
            return nowCal.get(Calendar.HOUR_OF_DAY) in 0..4
        }

        fun isLateEveningCarryoverKickoff(
            clockTime: String,
            nowMs: Long = System.currentTimeMillis(),
            maxElapsedMinutes: Int = 270
        ): Boolean {
            if (!isTehranPostMidnightCarryoverHour(nowMs)) return false
            val kickoffMins = clockMinutesOfDay(clockTime) ?: return false
            val nowClock = tehranClockTimeFromEpoch(nowMs)
            val nowMins = clockMinutesOfDay(nowClock) ?: return false
            if (kickoffMins < 19 * 60) return false
            val elapsedSinceLateKickoff = (24 * 60 - kickoffMins) + nowMins
            return elapsedSinceLateKickoff in 0..maxElapsedMinutes
        }

        fun isTehranKickoffTooFarInFutureToBeLive(
            clockTime: String,
            isTomorrow: Boolean = false,
            nowMs: Long = System.currentTimeMillis(),
            preKickoffGraceMinutes: Int = 15
        ): Boolean {
            if (isTomorrow) return true
            val kickoffMins = clockMinutesOfDay(clockTime) ?: return false
            val nowClock = tehranClockTimeFromEpoch(nowMs)
            val nowMins = clockMinutesOfDay(nowClock) ?: return false

            return if (nowMins >= 5 * 60) {
                // Daytime/evening (05:00..23:59): early-morning 00:00..04:59 kickoffs on today's slate happen after midnight tonight
                val effectiveKickoffMins = if (kickoffMins < 5 * 60) kickoffMins + 24 * 60 else kickoffMins
                (effectiveKickoffMins - nowMins) > preKickoffGraceMinutes
            } else {
                // After midnight (00:00..04:59):
                // Late-night games that started >= 19:00 yesterday may still be live up to 4.5 hours after kickoff;
                // otherwise any kickoff > preKickoffGraceMinutes ahead of nowMins is in the future.
                if (kickoffMins >= 19 * 60) {
                    val elapsedSinceLateKickoff = (24 * 60 - kickoffMins) + nowMins
                    elapsedSinceLateKickoff > 270
                } else {
                    (kickoffMins - nowMins) > preKickoffGraceMinutes
                }
            }
        }

        fun isTehranKickoffLikelyLiveNow(
            clockTime: String,
            nowMs: Long = System.currentTimeMillis(),
            windowMinutes: Int = 110
        ): Boolean {
            val kickoffMins = clockMinutesOfDay(clockTime) ?: return false
            val nowClock = tehranClockTimeFromEpoch(nowMs)
            val nowMins = clockMinutesOfDay(nowClock) ?: return false
            val elapsed = when {
                nowMins >= kickoffMins -> nowMins - kickoffMins
                // Handle late-night matches that kicked off before midnight (e.g. 23:30) and it's now 00:30
                kickoffMins >= 21 * 60 && nowMins < 3 * 60 -> (24 * 60 - kickoffMins) + nowMins
                else -> -1
            }
            return elapsed in 0..windowMinutes
        }

        private fun readExplicitEpoch(obj: JSONObject, vararg keys: String): Long? {
            for (k in keys) {
                if (!obj.has(k) || obj.isNull(k)) continue
                val v = obj.opt(k)
                val num = when (v) {
                    is Number -> v.toLong()
                    is String -> toAsciiDigits(v).trim().toLongOrNull()
                    else -> null
                }
                if (num != null && num > 1_000_000_000L) {
                    return num
                }
            }
            return null
        }

        fun classifyCalendarDay(
            dayObj: JSONObject,
            todayIsoDate: String = currentTehranIsoDate(),
            todayJalaliDate: String = currentTehranJalaliDate()
        ): ScheduleDay? {
            if (readExplicitBoolean(dayObj, "isYesterday", "is_yesterday", "yesterday") == true) {
                return ScheduleDay.YESTERDAY
            }
            if (readExplicitBoolean(dayObj, "isToday", "is_today", "today") == true) {
                return ScheduleDay.TODAY
            }
            if (readExplicitBoolean(dayObj, "isTomorrow", "is_tomorrow", "tomorrow") == true) {
                return ScheduleDay.TOMORROW
            }
            val yesterdayIsoDate = nextIsoDate(todayIsoDate, -1)
            val tomorrowIsoDate = nextIsoDate(todayIsoDate, 1)
            readExplicitEpoch(dayObj, "timestamp", "dateTimestamp", "date_timestamp", "epoch")?.let { ts ->
                return when (tehranIsoDateFromEpoch(ts)) {
                    yesterdayIsoDate -> ScheduleDay.YESTERDAY
                    todayIsoDate -> ScheduleDay.TODAY
                    tomorrowIsoDate -> ScheduleDay.TOMORROW
                    else -> ScheduleDay.OTHER
                }
            }
            val dateKeys = listOf(
                "date", "gregorianDate", "gregorian_date", "isoDate", "iso_date", "miladiDate",
                "persianDate", "persian_date", "jalaliDate", "jalali_date", "shamsiDate",
                "dateString", "dateFa", "dayTitle", "day_title", "header", "title", "label", "name", "day"
            )
            for (k in dateKeys) {
                val txt = dayObj.optString(k)
                classifyTextScheduleDay(txt, todayIsoDate, todayJalaliDate)?.let { return it }
            }
            return null
        }

        fun classifyProgramScheduleDay(
            obj: JSONObject,
            isLive: Boolean,
            fallbackObj: JSONObject? = null,
            todayIsoDate: String = currentTehranIsoDate(),
            todayJalaliDate: String = currentTehranJalaliDate(),
            trustTodayEndpoint: Boolean = false
        ): ScheduleDay {
            if (isLive) return ScheduleDay.TODAY
            val nodes = listOfNotNull(obj, fallbackObj)
            val clockHint = extractProgramClockTime(obj, fallbackObj)

            if (trustTodayEndpoint) {
                val labelKeys = listOf("date_label", "dayTitle", "day_title", "start_time_date", "date", "sub_title")
                for (node in nodes) {
                    for (k in labelKeys) {
                        val txt = node.optString(k)
                        if (isExplicitlyOutsideWindowLabel(txt)) return ScheduleDay.OTHER
                        if (isExplicitlyYesterdayLabel(txt)) return ScheduleDay.YESTERDAY
                        if (isExplicitlyTomorrowLabel(txt)) return ScheduleDay.TOMORROW
                    }
                }
                return ScheduleDay.TODAY
            }

            for (node in nodes) {
                if (readExplicitBoolean(node, "isYesterday", "is_yesterday", "yesterday") == true) return ScheduleDay.YESTERDAY
                if (readExplicitBoolean(node, "isToday", "is_today", "today") == true) return ScheduleDay.TODAY
                if (readExplicitBoolean(node, "isTomorrow", "is_tomorrow", "tomorrow") == true) return ScheduleDay.TOMORROW
            }
            val yesterdayIsoDate = nextIsoDate(todayIsoDate, -1)
            val tomorrowIsoDate = nextIsoDate(todayIsoDate, 1)
            val dayAfterTomorrowIso = nextIsoDate(todayIsoDate, 2)
            for (node in nodes) {
                readExplicitEpoch(
                    node,
                    "start_time_timestamp", "startTimestamp", "start_timestamp",
                    "kickoff_timestamp", "event_timestamp", "timestamp"
                )?.let { ts ->
                    val iso = tehranIsoDateFromEpoch(ts)
                    val clock = tehranClockTimeFromEpoch(ts)
                    return when {
                        iso == yesterdayIsoDate -> ScheduleDay.YESTERDAY
                        iso == todayIsoDate -> ScheduleDay.TODAY
                        iso == tomorrowIsoDate && isLateNightEarlyMorningClock(clock) -> ScheduleDay.TODAY
                        iso == tomorrowIsoDate -> ScheduleDay.TOMORROW
                        iso == dayAfterTomorrowIso && isLateNightEarlyMorningClock(clock) -> ScheduleDay.TOMORROW
                        else -> ScheduleDay.OTHER
                    }
                }
            }
            val dateKeys = listOf(
                "startAt", "streamStartAt", "start_at", "stream_start_at",
                "startOnUtc", "start_on_utc", "startDate", "start_date",
                "programDate", "program_date", "match_date", "date",
                "gregorianDate", "gregorian_date", "persianDate", "persian_date",
                "jalaliDate", "jalali_date", "date_label", "dayTitle", "day_title",
                "start_time_date", "start_time", "time", "sub_title"
            )
            for (node in nodes) {
                for (k in dateKeys) {
                    val txt = node.optString(k)
                    classifyTextScheduleDay(
                        rawText = txt,
                        todayIsoDate = todayIsoDate,
                        todayJalaliDate = todayJalaliDate,
                        allowLateNightNextDay = true,
                        fallbackClockText = clockHint
                    )?.let { return it }
                }
            }
            return ScheduleDay.TODAY
        }

        fun parseAntenProgramsFeed(
            raw: String,
            todayIsoDate: String = currentTehranIsoDate(),
            todayJalaliDate: String = currentTehranJalaliDate(),
            clockCheckNowMs: Long? = null
        ): List<BroadcastProgram> {
            if (raw.isBlank()) return emptyList()
            val parsed = runCatching { JSONTokener(raw).nextValue() }.getOrNull() ?: return emptyList()

            data class AntenCandidate(
                val rawObj: JSONObject,
                val parentDay: JSONObject?,
                val dayHint: ScheduleDay?,
                val forceLive: Boolean
            )
            val candidates = mutableListOf<AntenCandidate>()

            fun appendArray(
                arr: JSONArray?,
                parentDay: JSONObject? = null,
                dayHint: ScheduleDay? = null,
                forceLive: Boolean = false,
                depth: Int = 0
            ) {
                if (arr == null || depth > 5) return
                for (i in 0 until arr.length()) {
                    val rawObj = arr.optJSONObject(i) ?: continue
                    val prog = rawObj.optJSONObject("program")
                    val hasDirectProgram = prog != null ||
                        rawObj.has("programId") ||
                        rawObj.has("program_id") ||
                        rawObj.has("titleProgram")
                    if (!hasDirectProgram) {
                        val nestedArr = rawObj.optJSONArray("items")
                            ?: rawObj.optJSONArray("programs")
                            ?: rawObj.optJSONArray("matches")
                            ?: rawObj.optJSONArray("events")
                            ?: rawObj.optJSONArray("games")
                            ?: rawObj.optJSONArray("list")
                            ?: rawObj.optJSONArray("data")
                        if (nestedArr != null) {
                            val groupDayHint = dayHint ?: classifyCalendarDay(rawObj, todayIsoDate, todayJalaliDate)
                            if (groupDayHint != ScheduleDay.OTHER) {
                                appendArray(
                                    nestedArr,
                                    parentDay = parentDay ?: rawObj,
                                    dayHint = groupDayHint,
                                    forceLive = forceLive,
                                    depth = depth + 1
                                )
                            }
                            continue
                        }
                    }
                    val targetProg = prog ?: rawObj
                    if (parentDay != null && targetProg.optString("time").isBlank()) {
                        val fallbackTime = rawObj.optString("time").ifBlank { parentDay.optString("date") }
                        if (fallbackTime.isNotBlank()) targetProg.put("time", fallbackTime)
                    }
                    candidates.add(AntenCandidate(rawObj, parentDay, dayHint, forceLive))
                }
            }

            fun isCalendarLikeArray(arr: JSONArray?): Boolean {
                if (arr == null || arr.length() == 0) return false
                val first = arr.optJSONObject(0) ?: return false
                val hasNestedItems = first.optJSONArray("items") != null ||
                    first.optJSONArray("programs") != null ||
                    first.optJSONArray("matches") != null ||
                    first.optJSONArray("events") != null ||
                    first.optJSONArray("games") != null ||
                    first.optJSONArray("list") != null
                val hasDirectProgram = first.has("programId") || first.has("titleProgram") || first.optJSONObject("program") != null
                return hasNestedItems && !hasDirectProgram
            }

            fun appendCalendar(cal: JSONArray?) {
                if (cal == null || cal.length() == 0) return
                val dayChecks = (0 until cal.length()).mapNotNull { d ->
                    val day = cal.optJSONObject(d) ?: return@mapNotNull null
                    day to classifyCalendarDay(day, todayIsoDate, todayJalaliDate)
                }
                val selectedByIndex = linkedMapOf<Int, Pair<JSONObject, ScheduleDay>>()
                dayChecks.forEachIndexed { idx, (day, cls) ->
                    if (cls == ScheduleDay.YESTERDAY || cls == ScheduleDay.TODAY || cls == ScheduleDay.TOMORROW) {
                        selectedByIndex[idx] = day to cls
                    }
                }
                // If TODAY matched (e.g. "امروز") but TOMORROW had a weekday-only title like "شنبه", include the next day bucket too
                val todayIdx = selectedByIndex.entries.firstOrNull { it.value.second == ScheduleDay.TODAY }?.key
                val hasTomorrow = selectedByIndex.values.any { it.second == ScheduleDay.TOMORROW }
                if (todayIdx != null && !hasTomorrow && todayIdx + 1 < dayChecks.size) {
                    val (nextDay, nextCls) = dayChecks[todayIdx + 1]
                    val nextLabels = listOf(
                        nextDay.optString("title"),
                        nextDay.optString("dayTitle"),
                        nextDay.optString("label"),
                        nextDay.optString("date")
                    )
                    if (nextCls == null && nextLabels.none { isExplicitlyOutsideWindowLabel(it) || isExplicitlyYesterdayLabel(it) }) {
                        selectedByIndex[todayIdx + 1] = nextDay to ScheduleDay.TOMORROW
                    }
                }

                val hasTodayOrTomorrow = selectedByIndex.values.any {
                    it.second == ScheduleDay.TODAY || it.second == ScheduleDay.TOMORROW
                }
                val selectedDays: List<Pair<JSONObject, ScheduleDay>> = if (hasTodayOrTomorrow) {
                    selectedByIndex.values.toList()
                } else {
                    // Only apply clock-skew fallback if this calendar page does NOT have explicit ISO dates near today
                    // (otherwise a paginated page containing day+2 / day+3 would mistakenly be treated as today+tomorrow).
                    val explicitDayIsos = dayChecks.mapNotNull { (day, _) ->
                        listOf("date", "gregorianDate", "gregorian_date", "isoDate", "iso_date", "miladiDate")
                            .firstNotNullOfOrNull { k -> extractExplicitIsoDate(day.optString(k)) }
                    }
                    val hasNearTodayExplicitDates = explicitDayIsos.any { iso ->
                        (isoDateDayDiff(iso, todayIsoDate) ?: Int.MAX_VALUE) <= 3
                    }
                    if (hasNearTodayExplicitDates) {
                        selectedByIndex.values.toList()
                    } else {
                        val nonExcluded = dayChecks.filter { (day, cls) ->
                            if (cls == ScheduleDay.YESTERDAY) return@filter false
                            val labels = listOf(
                                day.optString("title"),
                                day.optString("dayTitle"),
                                day.optString("label"),
                                day.optString("date")
                            )
                            labels.none { isExplicitlyOutsideWindowLabel(it) || isExplicitlyYesterdayLabel(it) }
                        }.map { it.first }
                        selectedByIndex.values.toList() + nonExcluded.take(2).mapIndexed { idx, day ->
                            day to if (idx == 0) ScheduleDay.TODAY else ScheduleDay.TOMORROW
                        }
                    }
                }
                selectedDays.forEach { (day, dayClass) ->
                    val dayItems = day.optJSONArray("items")
                        ?: day.optJSONArray("programs")
                        ?: day.optJSONArray("matches")
                        ?: day.optJSONArray("events")
                        ?: day.optJSONArray("games")
                        ?: day.optJSONArray("list")
                        ?: day.optJSONArray("data")
                    appendArray(dayItems, parentDay = day, dayHint = dayClass)
                }
            }

            fun appendCalendarObject(calObj: JSONObject?) {
                if (calObj == null) return
                val keys = calObj.keys()
                val syntheticDays = JSONArray()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val v = calObj.opt(key)
                    when (v) {
                        is JSONArray -> {
                            syntheticDays.put(JSONObject().apply {
                                put("date", key)
                                put("items", v)
                            })
                        }
                        is JSONObject -> {
                            if (!v.has("date") && !v.has("title")) v.put("date", key)
                            syntheticDays.put(v)
                        }
                    }
                }
                if (syntheticDays.length() > 0) appendCalendar(syntheticDays)
            }

            fun appendArrayOrCalendar(arr: JSONArray?) {
                if (arr == null) return
                if (isCalendarLikeArray(arr)) {
                    appendCalendar(arr)
                } else {
                    appendArray(arr)
                }
            }

            when (parsed) {
                is JSONArray -> appendArrayOrCalendar(parsed)
                is JSONObject -> {
                    val containers = listOfNotNull(
                        parsed,
                        parsed.optJSONObject("data"),
                        parsed.optJSONObject("result")
                    )
                    for (container in containers) {
                        appendArray(container.optJSONArray("livePrograms"), forceLive = true)
                        appendArray(container.optJSONArray("live"), forceLive = true)
                        appendArray(container.optJSONArray("liveMatches"), forceLive = true)
                        appendArray(container.optJSONArray("featured"))
                        appendArray(container.optJSONArray("sliders"))
                        appendArray(container.optJSONArray("slider"))
                        appendArray(container.optJSONArray("today"), dayHint = ScheduleDay.TODAY)
                        appendArray(container.optJSONArray("tomorrow"), dayHint = ScheduleDay.TOMORROW)
                        val calArr = container.optJSONArray("calendar")
                        if (calArr != null) {
                            appendCalendar(calArr)
                        } else {
                            appendCalendarObject(container.optJSONObject("calendar"))
                        }
                        appendArrayOrCalendar(container.optJSONArray("days"))
                        appendArrayOrCalendar(container.optJSONArray("schedules"))
                        appendArrayOrCalendar(container.optJSONArray("sections"))
                        appendArrayOrCalendar(container.optJSONArray("categories"))
                        appendArrayOrCalendar(container.optJSONArray("leagues"))
                        appendArrayOrCalendar(container.optJSONArray("upcoming"))
                        appendArrayOrCalendar(container.optJSONArray("data"))
                        appendArrayOrCalendar(container.optJSONArray("programs"))
                        appendArrayOrCalendar(container.optJSONArray("items"))
                    }
                }
            }

            fun collectCandidates(effectiveTodayIso: String, effectiveTodayJalali: String): LinkedHashMap<String, BroadcastProgram> {
                val map = linkedMapOf<String, BroadcastProgram>()
                for ((idx, cand) in candidates.withIndex()) {
                    val (rawObj, parentDay, dayHint, forceLive) = cand
                    val obj = rawObj.optJSONObject("program") ?: rawObj
                    val rawDayClass = if (parentDay != null && dayHint != null) {
                        dayHint
                    } else {
                        classifyProgramScheduleDay(obj, isLive = false, rawObj, effectiveTodayIso, effectiveTodayJalali)
                    }
                    val live = when (rawDayClass) {
                        ScheduleDay.TOMORROW, ScheduleDay.OTHER -> false
                        ScheduleDay.YESTERDAY -> extractProgramIsLive(
                            obj = obj,
                            fallbackObj = rawObj,
                            forceLive = forceLive,
                            clockCheckNowMs = clockCheckNowMs,
                            isYesterdayCarryover = true
                        )
                        ScheduleDay.TODAY -> extractProgramIsLive(
                            obj = obj,
                            fallbackObj = rawObj,
                            forceLive = forceLive,
                            clockCheckNowMs = clockCheckNowMs
                        )
                    }
                    val dayClass = if (live) ScheduleDay.TODAY else rawDayClass
                    if (dayClass == ScheduleDay.OTHER || dayClass == ScheduleDay.YESTERDAY) continue
                    val isTomorrow = !live && dayClass == ScheduleDay.TOMORROW

                    val id = obj.opt("programId")?.toString()?.takeIf { it != "null" && it.isNotBlank() }
                        ?: obj.opt("program_id")?.toString()?.takeIf { it != "null" && it.isNotBlank() }
                        ?: obj.opt("id")?.toString()?.takeIf { it != "null" && it.isNotBlank() }
                        ?: obj.opt("uuid")?.toString()?.takeIf { it != "null" && it.isNotBlank() }
                        ?: idx.toString()
                    val layoutData = obj.optJSONObject("layoutData")
                    val ldHostName = layoutData?.optString("hostName")?.takeIf { it != "null" }?.trim().orEmpty()
                    val ldGuestName = layoutData?.optString("guestName")?.takeIf { it != "null" }?.trim().orEmpty()
                    val rawTitle = obj.optString("titleProgram").ifBlank {
                        obj.optString("programTitle").ifBlank {
                            obj.optString("matchTitle").ifBlank {
                                obj.optString("eventTitle").ifBlank {
                                    obj.optString("title").ifBlank {
                                        obj.optString("name").ifBlank { "برنامه" }
                                    }
                                }
                            }
                        }
                    }
                    val title = if (ldHostName.isNotBlank() && ldGuestName.isNotBlank()) {
                        "$ldHostName - $ldGuestName"
                    } else {
                        rawTitle
                    }
                    val time = extractProgramClockTime(obj, rawObj)
                    val poster = extractPosterUrl(obj, defaultHost = ANTEN_DEFAULT_HOST)
                        .ifBlank { if (rawObj !== obj) extractPosterUrl(rawObj, defaultHost = ANTEN_DEFAULT_HOST) else "" }
                    val (hostLogo, guestLogo) = extractTeamLogos(obj, defaultHost = ANTEN_DEFAULT_HOST)
                    val league = extractLeagueTitle(obj)
                    val existing = map[id]
                    if (existing == null) {
                        map[id] = BroadcastProgram(
                            id = id,
                            title = title,
                            time = time,
                            isLive = live,
                            source = BroadcastSource.ANTEN,
                            posterUrl = poster,
                            hostLogoUrl = hostLogo,
                            guestLogoUrl = guestLogo,
                            leagueTitle = league,
                            isTomorrow = isTomorrow
                        )
                    } else {
                        val mergedTomorrow = if (existing.isLive || live) {
                            false
                        } else {
                            existing.isTomorrow || isTomorrow
                        }
                        val mergedLive = !mergedTomorrow && (existing.isLive || live)
                        map[id] = existing.copy(
                            time = resolveBestDisplayClockTime(existing.time, time),
                            isLive = mergedLive,
                            posterUrl = existing.posterUrl.ifBlank { poster },
                            hostLogoUrl = existing.hostLogoUrl.ifBlank { hostLogo },
                            guestLogoUrl = existing.guestLogoUrl.ifBlank { guestLogo },
                            leagueTitle = existing.leagueTitle.ifBlank { league },
                            isTomorrow = mergedTomorrow
                        )
                    }
                }
                return map
            }

            var byId = collectCandidates(todayIsoDate, todayJalaliDate)
            if (byId.values.none { !it.isLive } && candidates.isNotEmpty()) {
                val earliestExplicitIso = candidates
                    .mapNotNull { cand ->
                        val obj = cand.rawObj.optJSONObject("program") ?: cand.rawObj
                        extractAnyExplicitIsoDate(obj, cand.rawObj)
                    }
                    .minOrNull()
                if (earliestExplicitIso != null && (isoDateDayDiff(earliestExplicitIso, todayIsoDate) ?: 0) > 3) {
                    val anchoredJalali = jalaliFromIsoDate(earliestExplicitIso).ifBlank { todayJalaliDate }
                    byId = collectCandidates(earliestExplicitIso, anchoredJalali)
                }
            }
            return byId.values.toList()
        }

        fun extractAntenNextPageUrl(raw: String): String {
            if (raw.isBlank()) return ""
            val obj = runCatching { JSONTokener(raw).nextValue() as? JSONObject }.getOrNull() ?: return ""
            return obj.optString("nextPageUrl")
                .ifBlank { obj.optJSONObject("data")?.optString("nextPageUrl").orEmpty() }
                .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                .orEmpty()
        }

        fun normalizeAntenNextPageUrl(rawNext: String, fallbackOffset: Int, pageSize: Int = 50): String {
            val trimmed = rawNext.trim()
            if (trimmed.isBlank()) {
                return "$ANTEN_MAPI_PROGRAMS_URL?offset=$fallbackOffset&count=$pageSize"
            }
            // Anten's own first-page response sometimes emits ".../programs&offset=10&count=10" (missing '?')
            val fixedQuery = if (!trimmed.contains('?') && trimmed.contains('&')) {
                trimmed.replaceFirst('&', '?')
            } else {
                trimmed
            }
            return if (fixedQuery.startsWith("http://", ignoreCase = true)) {
                "https://" + fixedQuery.substring(7)
            } else {
                fixedQuery
            }
        }

        fun shouldFetchNextAntenPage(
            raw: String,
            todayIsoDate: String,
            tomorrowIsoDate: String
        ): Boolean {
            if (raw.isBlank()) return false
            val obj = runCatching { JSONTokener(raw).nextValue() as? JSONObject }.getOrNull() ?: return false
            val nextUrl = obj.optString("nextPageUrl")
                .ifBlank { obj.optJSONObject("data")?.optString("nextPageUrl").orEmpty() }
            if (nextUrl.isBlank() || nextUrl.equals("null", ignoreCase = true)) return false

            val cal = obj.optJSONArray("calendar")
                ?: obj.optJSONObject("data")?.optJSONArray("calendar")
                ?: return false
            if (cal.length() == 0) return false
            val lastDay = cal.optJSONObject(cal.length() - 1) ?: return false
            val lastIso = listOf("date", "gregorianDate", "gregorian_date", "isoDate")
                .firstNotNullOfOrNull { k -> extractExplicitIsoDate(lastDay.optString(k)) }
                ?: return true
            if (tomorrowIsoDate.isBlank()) return true
            // Stop paginating once the last calendar day on this page has already moved past tomorrow
            return lastIso <= tomorrowIsoDate
        }

        fun mergeAntenFeedPages(
            rawPages: List<String>,
            todayIsoDate: String = currentTehranIsoDate(),
            todayJalaliDate: String = currentTehranJalaliDate(),
            clockCheckNowMs: Long? = null
        ): List<BroadcastProgram> {
            val byId = linkedMapOf<String, BroadcastProgram>()
            for (raw in rawPages) {
                val parsed = parseAntenProgramsFeed(
                    raw = raw,
                    todayIsoDate = todayIsoDate,
                    todayJalaliDate = todayJalaliDate,
                    clockCheckNowMs = clockCheckNowMs
                )
                for (prog in parsed) {
                    val existing = byId[prog.id]
                    if (existing == null) {
                        byId[prog.id] = prog
                    } else {
                        val mergedTomorrow = if (existing.isLive || prog.isLive) {
                            false
                        } else {
                            existing.isTomorrow || prog.isTomorrow
                        }
                        val mergedLive = !mergedTomorrow && (existing.isLive || prog.isLive)
                        byId[prog.id] = existing.copy(
                            time = resolveBestDisplayClockTime(existing.time, prog.time),
                            isLive = mergedLive,
                            posterUrl = existing.posterUrl.ifBlank { prog.posterUrl },
                            hostLogoUrl = existing.hostLogoUrl.ifBlank { prog.hostLogoUrl },
                            guestLogoUrl = existing.guestLogoUrl.ifBlank { prog.guestLogoUrl },
                            leagueTitle = existing.leagueTitle.ifBlank { prog.leagueTitle },
                            isTomorrow = mergedTomorrow
                        )
                    }
                }
            }
            return byId.values.toList()
        }

        fun parseAparatProgramsFeed(
            raw: String,
            todayIsoDate: String = currentTehranIsoDate(),
            todayJalaliDate: String = currentTehranJalaliDate(),
            trustTodayEndpoint: Boolean = false,
            clockCheckNowMs: Long? = null
        ): List<BroadcastProgram> {
            if (raw.isBlank()) return emptyList()
            val parsed = runCatching { JSONTokener(raw).nextValue() }.getOrNull() ?: return emptyList()
            val sliderPosterMap = mutableMapOf<String, String>()
            if (parsed is JSONObject) {
                val roots = listOfNotNull(parsed, parsed.optJSONObject("data"))
                roots.forEach { container ->
                    listOf("sliders", "banners", "featured", "posters", "top_matches").forEach { key ->
                        val arr = container.optJSONArray(key) ?: return@forEach
                        for (i in 0 until arr.length()) {
                            val sObj = arr.optJSONObject(i) ?: continue
                            val inner = sObj.optJSONObject("attributes")
                                ?: sObj.optJSONObject("match")
                                ?: sObj
                            val uid = inner.optString("uuid").ifBlank {
                                sObj.optString("uuid").ifBlank {
                                    inner.opt("id")?.toString()?.takeIf { it != "null" } ?: ""
                                }
                            }
                            val pUrl = extractPosterUrl(sObj, defaultHost = APARAT_DEFAULT_HOST)
                                .ifBlank { extractPosterUrl(inner, defaultHost = APARAT_DEFAULT_HOST) }
                            if (uid.isNotBlank() && pUrl.isNotBlank()) {
                                sliderPosterMap[uid] = pUrl
                            }
                        }
                    }
                }
            }

            val byKey = linkedMapOf<String, BroadcastProgram>()
            val nonMatchBranchKeys = setOf(
                "sliders", "banners", "featured", "posters", "top_matches",
                "videos", "news", "articles", "clips", "highlights", "ads", "meta", "links", "pagination"
            )

            fun addIfValid(obj: JSONObject, fallbackObj: JSONObject?, forceLive: Boolean = false) {
                val prog = aparatMatchToProgramIfToday(
                    obj = obj,
                    fallbackObj = fallbackObj,
                    sliderPosterMap = sliderPosterMap,
                    todayIsoDate = todayIsoDate,
                    todayJalaliDate = todayJalaliDate,
                    trustTodayEndpoint = trustTodayEndpoint,
                    forceLive = forceLive,
                    clockCheckNowMs = clockCheckNowMs
                ) ?: return
                if (prog.title == "مسابقه" && prog.id.isBlank()) return
                val dedupKey = prog.id.ifBlank { gameKey(prog.title) }
                if (dedupKey.isBlank()) return
                val existing = byKey[dedupKey]
                if (existing == null) {
                    byKey[dedupKey] = prog
                } else {
                    val mergedLive = existing.isLive || prog.isLive
                    byKey[dedupKey] = existing.copy(
                        time = resolveBestDisplayClockTime(existing.time, prog.time),
                        isLive = mergedLive,
                        posterUrl = existing.posterUrl.ifBlank { prog.posterUrl },
                        hostLogoUrl = existing.hostLogoUrl.ifBlank { prog.hostLogoUrl },
                        guestLogoUrl = existing.guestLogoUrl.ifBlank { prog.guestLogoUrl },
                        leagueTitle = existing.leagueTitle.ifBlank { prog.leagueTitle },
                        isTomorrow = !mergedLive && (existing.isTomorrow || prog.isTomorrow)
                    )
                }
            }

            fun walkAparatNode(node: Any?, parentMeta: JSONObject?, depth: Int, forceLive: Boolean = false) {
                if (node == null || depth > 7) return
                when (node) {
                    is JSONArray -> {
                        for (i in 0 until node.length()) {
                            walkAparatNode(node.opt(i), parentMeta, depth + 1, forceLive = forceLive)
                        }
                    }
                    is JSONObject -> {
                        val attrs = node.optJSONObject("attributes")
                        val primary = attrs ?: node
                        val knownArrayKeys = listOf(
                            "match_detail", "matches", "today_matches", "tomorrow_matches",
                            "live_matches", "upcoming", "not_started", "live", "items", "leagues"
                        )
                        val walkedKeys = mutableSetOf<String>()
                        for (ak in knownArrayKeys) {
                            val isLiveBucket = ak == "live_matches" || ak == "live"
                            node.optJSONArray(ak)?.let { arr ->
                                walkedKeys.add(ak)
                                val keyMeta = if (ak.contains("tomorrow", ignoreCase = true)) {
                                    JSONObject().put("date", "tomorrow")
                                } else {
                                    primary
                                }
                                walkAparatNode(arr, keyMeta, depth + 1, forceLive = forceLive || isLiveBucket)
                            }
                            attrs?.optJSONArray(ak)?.let { arr ->
                                walkedKeys.add("attributes")
                                val keyMeta = if (ak.contains("tomorrow", ignoreCase = true)) {
                                    JSONObject().put("date", "tomorrow")
                                } else {
                                    primary
                                }
                                walkAparatNode(arr, keyMeta, depth + 1, forceLive = forceLive || isLiveBucket)
                            }
                        }
                        val innerMatch = node.optJSONObject("match")
                        if (innerMatch != null) {
                            walkedKeys.add("match")
                            addIfValid(innerMatch, node, forceLive = forceLive)
                        }
                        val hasUuidOrTeams = extractAparatMatchUuid(node).isNotBlank() ||
                            primary.optString("home_team_name").isNotBlank() ||
                            primary.optString("team1_name").isNotBlank() ||
                            primary.has("is_live") ||
                            primary.has("start_time_date") ||
                            primary.has("match_title")
                        val hasTitle = primary.optString("title").isNotBlank() ||
                            primary.optString("match_title").isNotBlank() ||
                            primary.optString("home_team_name").isNotBlank() ||
                            primary.optString("team1_name").isNotBlank()
                        if (walkedKeys.isEmpty() && hasUuidOrTeams && hasTitle) {
                            addIfValid(node, parentMeta, forceLive = forceLive)
                            return
                        }
                        val keys = node.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            if (k in walkedKeys || k.lowercase(Locale.US) in nonMatchBranchKeys) continue
                            val child = node.opt(k)
                            if (child is JSONArray || child is JSONObject) {
                                val nextMeta = if (k.startsWith("20") || k.startsWith("14") ||
                                    k.contains("today", ignoreCase = true) || k.contains("tomorrow", ignoreCase = true)
                                ) {
                                    JSONObject().put("date", k)
                                } else {
                                    parentMeta
                                }
                                val keyIsLive = k.equals("live", ignoreCase = true) ||
                                    k.equals("live_matches", ignoreCase = true)
                                walkAparatNode(child, nextMeta, depth + 1, forceLive = forceLive || keyIsLive)
                            }
                        }
                    }
                }
            }

            walkAparatNode(parsed, null, 0)
            return byKey.values.toList()
        }

        private fun aparatMatchToProgramIfToday(
            obj: JSONObject,
            fallbackObj: JSONObject? = null,
            sliderPosterMap: Map<String, String> = emptyMap(),
            todayIsoDate: String,
            todayJalaliDate: String,
            trustTodayEndpoint: Boolean = false,
            forceLive: Boolean = false,
            clockCheckNowMs: Long? = null
        ): BroadcastProgram? {
            val attrs = obj.optJSONObject("attributes")
            val primary = attrs ?: obj
            val rawDayClass = classifyProgramScheduleDay(
                obj = primary,
                isLive = false,
                fallbackObj = fallbackObj,
                todayIsoDate = todayIsoDate,
                todayJalaliDate = todayJalaliDate,
                trustTodayEndpoint = trustTodayEndpoint
            )
            if (rawDayClass == ScheduleDay.OTHER) {
                return null
            }
            val live = when (rawDayClass) {
                ScheduleDay.TOMORROW, ScheduleDay.OTHER -> false
                ScheduleDay.YESTERDAY -> extractProgramIsLive(
                    primary,
                    fallbackObj ?: obj,
                    forceLive = forceLive,
                    clockCheckNowMs = clockCheckNowMs,
                    isYesterdayCarryover = true
                )
                ScheduleDay.TODAY -> extractProgramIsLive(
                    primary,
                    fallbackObj ?: obj,
                    forceLive = forceLive,
                    clockCheckNowMs = clockCheckNowMs
                )
            }
            if (rawDayClass == ScheduleDay.YESTERDAY && !live) {
                return null
            }
            val isTomorrow = !live && rawDayClass == ScheduleDay.TOMORROW
            val id = primary.optString("uuid").ifBlank {
                obj.optString("uuid").ifBlank {
                    primary.opt("id")?.toString()?.takeIf { it != "null" }
                        ?: obj.opt("id")?.toString()?.takeIf { it != "null" }
                        ?: ""
                }
            }
            val title = primary.optString("title").ifBlank {
                primary.optString("match_title").ifBlank {
                    val home = primary.optString("home_team_name").ifBlank { primary.optString("team1_name") }.trim()
                    val away = primary.optString("away_team_name").ifBlank { primary.optString("team2_name") }.trim()
                    if (home.isNotBlank() && away.isNotBlank()) {
                        "$home - $away"
                    } else {
                        obj.optString("title").ifBlank { home.ifBlank { "مسابقه" } }
                    }
                }
            }
            val time = extractProgramClockTime(primary, if (attrs != null) obj else fallbackObj)
            val poster = sliderPosterMap[id].orEmpty()
                .ifBlank { extractPosterUrl(primary, defaultHost = APARAT_DEFAULT_HOST) }
                .ifBlank { if (attrs != null) extractPosterUrl(obj, defaultHost = APARAT_DEFAULT_HOST) else "" }
                .ifBlank {
                    fallbackObj?.let { extractPosterUrl(it, defaultHost = APARAT_DEFAULT_HOST) }.orEmpty()
                }
            val (hostLogo, guestLogo) = extractTeamLogos(primary, defaultHost = APARAT_DEFAULT_HOST)
            val leagueTitle = extractLeagueTitle(primary)
                .ifBlank { fallbackObj?.let { extractLeagueTitle(it) }.orEmpty() }
            return BroadcastProgram(
                id = id,
                title = title,
                time = time,
                isLive = live,
                source = BroadcastSource.APARAT,
                posterUrl = poster,
                hostLogoUrl = hostLogo,
                guestLogoUrl = guestLogo,
                leagueTitle = leagueTitle,
                isTomorrow = isTomorrow
            )
        }

        fun extractAparatMatchUuid(obj: JSONObject): String {
            val attrs = obj.optJSONObject("attributes")
            val candidates = listOfNotNull(attrs, obj)
            for (c in candidates) {
                val direct = c.optString("uuid").ifBlank {
                    c.optString("match_uuid").ifBlank {
                        c.optString("stream_uuid").ifBlank {
                            c.optString("uid")
                        }
                    }
                }.trim()
                if (direct.isNotBlank() && !direct.equals("null", ignoreCase = true)) {
                    return direct
                }
                for (linkKey in listOf("link", "url", "match_link", "href")) {
                    val linkVal = c.optString(linkKey).trim()
                    if (linkVal.isNotBlank()) {
                        val m = APARAT_MATCH_PATH_UUID_REGEX.find(linkVal)
                        if (m != null) return m.groupValues[1]
                    }
                }
            }
            // Fallback to numeric/string id when object clearly represents a scheduled/live match
            for (c in candidates) {
                val looksLikeMatch = c.has("is_live") || c.has("start_time_date") || c.has("start_time") ||
                    c.optString("home_team_name").isNotBlank() || c.optString("team1_name").isNotBlank()
                if (looksLikeMatch) {
                    val fallbackId = c.opt("id")?.toString()?.trim().orEmpty()
                    if (fallbackId.isNotBlank() && !fallbackId.equals("null", ignoreCase = true)) {
                        return fallbackId
                    }
                }
            }
            return ""
        }

        fun parseAparatHomeData(
            raw: String,
            todayIsoDate: String = currentTehranIsoDate(),
            todayJalaliDate: String = currentTehranJalaliDate(),
            clockCheckNowMs: Long? = null
        ): AparatHomeDataResult {
            if (raw.isBlank()) return AparatHomeDataResult()
            val parsed = runCatching { JSONTokener(raw).nextValue() }.getOrNull() ?: return AparatHomeDataResult()
            val byUuid = linkedMapOf<String, String>()
            val byTitleKey = linkedMapOf<String, String>()
            data class AparatHomeCandidate(
                val obj: JSONObject,
                val parentMeta: JSONObject?,
                val poster: String,
                val forceLive: Boolean
            )
            val rawProgramCandidates = mutableListOf<AparatHomeCandidate>()

            fun indexPoster(uuid: String, title: String, posterUrl: String, overwrite: Boolean) {
                if (posterUrl.isBlank()) return
                if (uuid.isNotBlank() && (overwrite || !byUuid.containsKey(uuid))) {
                    byUuid[uuid] = posterUrl
                }
                val tk = gameKey(title)
                if (tk.length >= 3 && (overwrite || !byTitleKey.containsKey(tk))) {
                    byTitleKey[tk] = posterUrl
                }
            }

            fun parseItem(
                obj: JSONObject,
                isFeaturedSlider: Boolean,
                addAsProgram: Boolean,
                parentMeta: JSONObject? = null,
                forceLive: Boolean = false
            ) {
                val attrs = obj.optJSONObject("attributes")
                val primary = attrs ?: obj
                val uuid = extractAparatMatchUuid(obj)
                val title = primary.optString("title").ifBlank {
                    val home = primary.optString("home_team_name").ifBlank { primary.optString("team1_name") }
                    val away = primary.optString("away_team_name").ifBlank { primary.optString("team2_name") }
                    if (home.isNotBlank() && away.isNotBlank()) "$home - $away" else obj.optString("title")
                }.trim()
                val poster = extractPosterUrl(primary, APARAT_DEFAULT_HOST)
                    .ifBlank { if (attrs != null) extractPosterUrl(obj, APARAT_DEFAULT_HOST) else "" }
                indexPoster(uuid, title, poster, overwrite = isFeaturedSlider)

                if (addAsProgram && uuid.isNotBlank() && title.isNotBlank()) {
                    rawProgramCandidates.add(AparatHomeCandidate(obj, parentMeta, poster, forceLive))
                }
            }

            fun buildProgramsForDate(effectiveTodayIso: String, effectiveTodayJalali: String): List<BroadcastProgram> {
                val built = mutableListOf<BroadcastProgram>()
                for ((obj, parentMeta, poster, forceLive) in rawProgramCandidates) {
                    val attrs = obj.optJSONObject("attributes")
                    val primary = attrs ?: obj
                    val uuid = extractAparatMatchUuid(obj)
                    val title = primary.optString("title").ifBlank {
                        val home = primary.optString("home_team_name").ifBlank { primary.optString("team1_name") }
                        val away = primary.optString("away_team_name").ifBlank { primary.optString("team2_name") }
                        if (home.isNotBlank() && away.isNotBlank()) "$home - $away" else obj.optString("title")
                    }.trim()
                    val rawDayClass = classifyProgramScheduleDay(primary, isLive = false, parentMeta ?: obj, effectiveTodayIso, effectiveTodayJalali)
                    if (rawDayClass == ScheduleDay.OTHER) continue
                    val isLive = when (rawDayClass) {
                        ScheduleDay.TOMORROW, ScheduleDay.OTHER -> false
                        ScheduleDay.YESTERDAY -> extractProgramIsLive(
                            primary,
                            parentMeta ?: obj,
                            forceLive = forceLive,
                            clockCheckNowMs = clockCheckNowMs,
                            isYesterdayCarryover = true
                        )
                        ScheduleDay.TODAY -> extractProgramIsLive(
                            primary,
                            parentMeta ?: obj,
                            forceLive = forceLive,
                            clockCheckNowMs = clockCheckNowMs
                        )
                    }
                    if (rawDayClass == ScheduleDay.YESTERDAY && !isLive) continue
                    val (hLogo, gLogo) = extractTeamLogos(primary, APARAT_DEFAULT_HOST)
                    val time = extractProgramClockTime(primary, parentMeta ?: obj)
                    val league = extractLeagueTitle(primary).ifBlank { primary.optString("sub_title") }
                    built.add(
                        BroadcastProgram(
                            id = uuid,
                            title = title,
                            time = time,
                            isLive = isLive,
                            source = BroadcastSource.APARAT,
                            posterUrl = poster,
                            hostLogoUrl = hLogo,
                            guestLogoUrl = gLogo,
                            leagueTitle = league,
                            isTomorrow = !isLive && rawDayClass == ScheduleDay.TOMORROW
                        )
                    )
                }
                return built
            }

            fun processMatchArray(
                arr: JSONArray?,
                isFeatured: Boolean,
                addAsProgram: Boolean,
                parentMeta: JSONObject? = null,
                forceLive: Boolean = false,
                depth: Int = 0
            ) {
                if (arr == null || depth > 5) return
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val attrs = item.optJSONObject("attributes")
                    val detailArr = item.optJSONArray("match_detail")
                        ?: attrs?.optJSONArray("match_detail")
                        ?: item.optJSONArray("matches")
                        ?: attrs?.optJSONArray("matches")
                        ?: item.optJSONArray("items")
                        ?: attrs?.optJSONArray("items")
                        ?: item.optJSONArray("leagues")
                        ?: attrs?.optJSONArray("leagues")
                        ?: item.optJSONArray("data")
                        ?: attrs?.optJSONArray("data")
                    if (detailArr != null) {
                        val nextParent = attrs ?: item
                        processMatchArray(
                            detailArr,
                            isFeatured = isFeatured,
                            addAsProgram = addAsProgram,
                            parentMeta = nextParent,
                            forceLive = forceLive,
                            depth = depth + 1
                        )
                    } else {
                        parseItem(
                            item,
                            isFeaturedSlider = isFeatured,
                            addAsProgram = addAsProgram,
                            parentMeta = parentMeta,
                            forceLive = forceLive
                        )
                    }
                }
            }

            fun extractSectionArrays(sec: JSONObject): List<Pair<JSONArray, Boolean>> {
                sec.optJSONArray("data")?.let { return listOf(it to false) }
                val dataObj = sec.optJSONObject("data")
                    ?: sec.optJSONObject("attributes")
                    ?: return emptyList()
                val found = mutableListOf<Pair<JSONArray, Boolean>>()
                listOf(
                    "match_detail", "matches", "today_matches", "tomorrow_matches",
                    "live_matches", "live", "upcoming", "not_started", "items", "list", "data"
                ).forEach { k ->
                    dataObj.optJSONArray(k)?.let { arr ->
                        found.add(arr to (k == "live_matches" || k == "live"))
                    }
                }
                return found
            }

            fun processSectionsArray(sections: JSONArray) {
                val nonMatchKeywords = listOf("video", "news", "highlight", "vod", "clip", "story", "article", "podcast", "banner_ad", "ad")
                // Pass 1: sliders & top_game first so high-res editorial posters win
                for (i in 0 until sections.length()) {
                    val sec = sections.optJSONObject(i) ?: continue
                    val type = sec.optString("type").lowercase(Locale.US)
                    val secArrays = extractSectionArrays(sec)
                    if (secArrays.isEmpty()) continue
                    if (type in setOf("slider", "sliders", "banner", "banners", "top_game", "top_games", "top_matches", "featured")) {
                        secArrays.forEach { (arr, arrLive) ->
                            processMatchArray(arr, isFeatured = true, addAsProgram = true, forceLive = arrLive)
                        }
                    }
                }
                // Pass 2: match lists & schedules (today + tomorrow)
                for (i in 0 until sections.length()) {
                    val sec = sections.optJSONObject(i) ?: continue
                    val type = sec.optString("type").lowercase(Locale.US)
                    if (nonMatchKeywords.any { type.contains(it) }) continue
                    val secArrays = extractSectionArrays(sec)
                    if (secArrays.isEmpty()) continue
                    val isLiveSection = type == "live" || type == "live_matches" || type == "live_match"
                    val isMatchSection = type in setOf(
                        "match", "matches", "live", "live_matches",
                        "today", "today_matches", "tomorrow", "tomorrow_matches",
                        "schedule", "upcoming", "game", "games", "calendar", "program", "programs"
                    ) || type.contains("match") || type.contains("live") || type.contains("today") ||
                        type.contains("tomorrow") || type.contains("schedule") || type.contains("game") ||
                        type.contains("calendar")
                    if (isMatchSection) {
                        secArrays.forEach { (arr, arrLive) ->
                            processMatchArray(
                                arr,
                                isFeatured = false,
                                addAsProgram = true,
                                forceLive = isLiveSection || arrLive
                            )
                        }
                    }
                }
            }

            when (parsed) {
                is JSONArray -> processSectionsArray(parsed)
                is JSONObject -> {
                    val dataObj = parsed.optJSONObject("data")
                    val dataArr = parsed.optJSONArray("data")
                    val v2Sections = dataObj?.optJSONArray("attributes") ?: dataArr
                    if (v2Sections != null) {
                        processSectionsArray(v2Sections)
                    }
                    val containers = listOfNotNull(parsed, dataObj)
                    for (container in containers) {
                        processMatchArray(container.optJSONArray("slider"), isFeatured = true, addAsProgram = true)
                        processMatchArray(container.optJSONArray("sliders"), isFeatured = true, addAsProgram = true)
                        processMatchArray(container.optJSONArray("top_game"), isFeatured = true, addAsProgram = true)
                        processMatchArray(container.optJSONArray("top_matches"), isFeatured = true, addAsProgram = true)
                        processMatchArray(container.optJSONArray("live"), isFeatured = false, addAsProgram = true, forceLive = true)
                        processMatchArray(container.optJSONArray("live_matches"), isFeatured = false, addAsProgram = true, forceLive = true)
                        processMatchArray(container.optJSONArray("match"), isFeatured = false, addAsProgram = true)
                        processMatchArray(container.optJSONArray("matches"), isFeatured = false, addAsProgram = true)
                    }
                }
            }

            var resolvedPrograms = buildProgramsForDate(todayIsoDate, todayJalaliDate)
            if (resolvedPrograms.none { !it.isLive } && rawProgramCandidates.isNotEmpty()) {
                val earliestExplicitIso = rawProgramCandidates
                    .mapNotNull { cand ->
                        val primary = cand.obj.optJSONObject("attributes") ?: cand.obj
                        extractAnyExplicitIsoDate(primary, cand.parentMeta ?: cand.obj)
                    }
                    .minOrNull()
                if (earliestExplicitIso != null && (isoDateDayDiff(earliestExplicitIso, todayIsoDate) ?: 0) > 3) {
                    val anchoredJalali = jalaliFromIsoDate(earliestExplicitIso).ifBlank { todayJalaliDate }
                    resolvedPrograms = buildProgramsForDate(earliestExplicitIso, anchoredJalali)
                }
            }

            return AparatHomeDataResult(
                programs = resolvedPrograms,
                posterIndex = AparatPosterIndex(byUuid = byUuid, byTitleKey = byTitleKey)
            )
        }

        fun normalizeRemoteImageUrl(raw: String, defaultHost: String = "https://www.varzesh3.ir"): String {
            val cleaned = raw.trim()
                .replace("\\/", "/")
                .replace("\\u002F", "/")
                .replace("\\u002f", "/")
                .replace("\\u0026", "&")
                .replace("&amp;", "&")
                .removeSurrounding("\"")
                .removeSurrounding("'")
            if (cleaned.isBlank() || cleaned.equals("null", ignoreCase = true) || cleaned.startsWith("data:")) {
                return ""
            }
            return when {
                cleaned.startsWith("https://", ignoreCase = true) -> cleaned
                cleaned.startsWith("http://", ignoreCase = true) -> "https://" + cleaned.substring(7)
                cleaned.startsWith("//") -> "https:$cleaned"
                cleaned.startsWith("/") -> "${defaultHost.trimEnd('/')}$cleaned"
                PROTOCOL_LESS_HOST_REGEX.containsMatchIn(cleaned) -> "https://$cleaned"
                !cleaned.contains(' ') && (
                    cleaned.contains(".jpg", ignoreCase = true) ||
                        cleaned.contains(".jpeg", ignoreCase = true) ||
                        cleaned.contains(".png", ignoreCase = true) ||
                        cleaned.contains(".webp", ignoreCase = true) ||
                        cleaned.contains(".avif", ignoreCase = true) ||
                        cleaned.contains(".gif", ignoreCase = true)
                    ) -> "${defaultHost.trimEnd('/')}/${cleaned.trimStart('/')}"
                else -> ""
            }
        }

        fun isLikelyPosterImageUrl(url: String, allowLogoPath: Boolean = false): Boolean {
            if (url.isBlank()) return false
            val lower = url.lowercase(Locale.US)
            if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
            val pathOnly = lower.substringBefore('?').substringBefore('#')
            val blockedExtensions = listOf(".m3u8", ".mp4", ".ts", ".mpd", ".svg", ".json", ".html", ".htm", ".js", ".css", ".ico")
            if (blockedExtensions.any { pathOnly.endsWith(it) }) return false
            if (pathOnly.contains("favicon")) return false
            if (!allowLogoPath && (
                    pathOnly.contains("/logo") ||
                        pathOnly.contains("team_logo") ||
                        pathOnly.contains("team1_logo") ||
                        pathOnly.contains("team2_logo") ||
                        pathOnly.contains("home_team_logo") ||
                        pathOnly.contains("away_team_logo") ||
                        pathOnly.contains("aparat-sport-logo") ||
                        pathOnly.contains("tagicon") ||
                        pathOnly.contains("/profile-photo/") ||
                        pathOnly.contains("/avatar") ||
                        pathOnly.contains("/icon")
                    )
            ) {
                return false
            }
            val imageExtensions = listOf(".jpg", ".jpeg", ".png", ".webp", ".avif", ".gif")
            if (imageExtensions.any { pathOnly.endsWith(it) || lower.contains("$it?") }) return true
            val knownImageCdnHints = listOf(
                "cdn.anten.ir",
                "anten.ir",
                "cdn.asset.aparat.com",
                "cdn.asset.aparatsport",
                "cdn.aparatsport",
                "static.cdn.asset",
                "/agf/",
                "/avt/",
                "/uploads/",
                "/images/",
                "/poster",
                "/banner",
                "/pictures/",
                "/media/",
                "/thumb"
            )
            return knownImageCdnHints.any { lower.contains(it) }
        }

        fun extractPosterUrl(obj: JSONObject, defaultHost: String): String {
            val keys = listOf(
                "thumb_website", "web_pic", "desktop_pic", "background_desktop",
                "big_poster", "aparat_video_big_poster",
                "poster", "poster_url", "posterUrl",
                "thumb_mobile", "mobile_pic", "background_mobile",
                "mobilePoster", "desktopPoster", "posterImage", "appBanner", "sliderImage", "bannerImage",
                "coverImage", "banner", "cover", "cover_image", "coverUrl", "cover_url",
                "cover_src", "share_image", "sport_image", "mobile_poster", "desktop_poster",
                "wide_poster", "match_poster", "match_image", "match_pic", "matchPic",
                "poster_mobile", "poster_desktop", "poster_src", "poster_img", "poster_b", "poster_m", "poster_l", "poster_s",
                "banner_mobile", "banner_desktop", "banner_url", "banner_img", "banner_src",
                "live_poster", "event_poster", "video_poster", "player_poster", "player_bg",
                "image", "image_url", "imageUrl", "image_mobile", "image_desktop", "img_desktop", "img_mobile",
                "desktop_image", "mobile_image", "desktop_img", "mobile_img", "web_cover", "mobile_cover",
                "thumb_website_reserve", "thumb_mobile_reserve",
                "thumbnail", "thumbnail_url", "thumb", "medium_poster", "small_poster", "pic_b", "pic_m", "pic_s",
                "pic", "picture", "preview_src", "frame", "imagePath", "photo", "photo_url",
                "img", "img_url", "bg_image", "background_image", "background", "og_image",
                "posters", "images", "thumbnails", "media"
            )
            val nestedKeys = listOf(
                "aparat_video_big_poster", "thumb_website", "web_pic", "desktop_pic",
                "big_poster", "url", "src", "large", "medium", "original", "path",
                "image", "poster", "thumb_mobile", "mobile_pic", "mobile", "desktop",
                "file", "thumb_website_reserve", "thumb_mobile_reserve", "small_poster"
            )
            for (k in keys) {
                val value = obj.opt(k) ?: continue
                when (value) {
                    is String -> {
                        val normalized = normalizeRemoteImageUrl(value, defaultHost)
                        if (isLikelyPosterImageUrl(normalized)) return normalized
                    }
                    is JSONObject -> {
                        for (nk in nestedKeys) {
                            val normalized = normalizeRemoteImageUrl(value.optString(nk), defaultHost)
                            if (isLikelyPosterImageUrl(normalized)) return normalized
                        }
                    }
                    is JSONArray -> {
                        for (idx in 0 until value.length()) {
                            val item = value.opt(idx) ?: continue
                            when (item) {
                                is String -> {
                                    val normalized = normalizeRemoteImageUrl(item, defaultHost)
                                    if (isLikelyPosterImageUrl(normalized)) return normalized
                                }
                                is JSONObject -> {
                                    for (nk in nestedKeys) {
                                        val normalized = normalizeRemoteImageUrl(item.optString(nk), defaultHost)
                                        if (isLikelyPosterImageUrl(normalized)) return normalized
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pass 2: Deep recursive scan for nested or non-standard poster image URLs
            var bestUrl = ""
            var bestScore = Int.MIN_VALUE
            val skipBranchTokens = listOf(
                "logo", "avatar", "icon", "flag", "badge", "m3u8", "hls",
                "other_language", "reporter", "team1", "team2", "host", "guest"
            )

            fun scan(node: Any?, keyHint: String, depth: Int) {
                if (node == null || depth > 5) return
                when (node) {
                    is String -> {
                        val normalized = normalizeRemoteImageUrl(node, defaultHost)
                        if (!isLikelyPosterImageUrl(normalized)) return
                        val kLower = keyHint.lowercase(Locale.US)
                        var score = 1
                        if (kLower.contains("big_poster") || kLower.contains("poster") || kLower.contains("banner") ||
                            kLower.contains("slider") || kLower.contains("cover") || kLower.contains("hero")
                        ) {
                            score += 12
                        } else if (kLower.contains("image") || kLower.contains("img") || kLower.contains("pic") ||
                            kLower.contains("photo") || kLower.contains("thumb") || kLower.contains("frame") ||
                            kLower.contains("preview") || kLower.contains("bg")
                        ) {
                            score += 6
                        }
                        val uLower = normalized.lowercase(Locale.US)
                        if (uLower.contains("aparat") || uLower.contains("cdn")) score += 4
                        if (!uLower.contains("small") && !uLower.contains("mini")) score += 2
                        if (score > bestScore) {
                            bestScore = score
                            bestUrl = normalized
                        }
                    }
                    is JSONObject -> {
                        val iter = node.keys()
                        while (iter.hasNext()) {
                            val k = iter.next()
                            val kLower = k.lowercase(Locale.US)
                            if (skipBranchTokens.any { kLower.contains(it) }) continue
                            scan(node.opt(k), k, depth + 1)
                        }
                    }
                    is JSONArray -> {
                        val limit = node.length().coerceAtMost(12)
                        for (i in 0 until limit) {
                            scan(node.opt(i), keyHint, depth + 1)
                        }
                    }
                }
            }

            scan(obj, "", 0)
            return bestUrl
        }

        fun extractAparatHomepagePosters(html: String): AparatPosterIndex {
            if (html.isBlank()) return AparatPosterIndex()
            val byUuid = mutableMapOf<String, String>()
            val byTitleKey = mutableMapOf<String, String>()

            fun recordCandidate(uuid: String, title: String, posterUrl: String) {
                val cleanUrl = normalizeRemoteImageUrl(posterUrl, "https://www.aparatsport.com")
                if (!isLikelyPosterImageUrl(cleanUrl)) return
                val cleanUuid = uuid.trim()
                if (cleanUuid.length >= 4 && !byUuid.containsKey(cleanUuid)) {
                    byUuid[cleanUuid] = cleanUrl
                }
                val tk = gameKey(title)
                if (tk.length >= 3 && !byTitleKey.containsKey(tk)) {
                    byTitleKey[tk] = cleanUrl
                }
            }

            fun walkJsonForPosters(node: Any?, depth: Int) {
                if (node == null || depth > 12) return
                when (node) {
                    is JSONObject -> {
                        val uuid = node.optString("uuid").ifBlank {
                            node.optString("match_uuid").ifBlank {
                                val link = node.optString("link").ifBlank { node.optString("url") }
                                Regex("""/m/([A-Za-z0-9_-]{4,40})""").find(link)?.groupValues?.getOrNull(1).orEmpty()
                            }
                        }
                        val title = node.optString("title").ifBlank {
                            node.optString("match_title").ifBlank { node.optString("name") }
                        }
                        if (uuid.isNotBlank() || title.length >= 4) {
                            val directPoster = extractPosterUrl(node, "https://www.aparatsport.com")
                            if (directPoster.isNotBlank()) {
                                recordCandidate(uuid, title, directPoster)
                            }
                        }
                        val keys = node.keys()
                        while (keys.hasNext()) {
                            walkJsonForPosters(node.opt(keys.next()), depth + 1)
                        }
                    }
                    is JSONArray -> {
                        val limit = node.length().coerceAtMost(80)
                        for (i in 0 until limit) {
                            walkJsonForPosters(node.opt(i), depth + 1)
                        }
                    }
                }
            }

            // 1. Parse __NEXT_DATA__ script JSON if present
            val nextDataRegex = Regex(
                """<script[^>]*id=["']__NEXT_DATA__["'][^>]*>([\s\S]*?)</script>""",
                RegexOption.IGNORE_CASE
            )
            nextDataRegex.find(html)?.groupValues?.getOrNull(1)?.trim()?.let { rawJson ->
                runCatching {
                    walkJsonForPosters(JSONTokener(rawJson).nextValue(), 0)
                }
            }

            // 2. Scan HTML / inline scripts for /m/{uuid} or "uuid":"..." near Aparat CDN poster images
            val unescapedHtml = html.replace("\\/", "/").replace("\\\"", "\"")
            val cdnImageRegex = Regex(
                """https?://[^"'\s<>\\]*(?:cdn\.asset\.aparat\.com|aparatsport\.(?:com|ir)|sabaidea)[^"'\s<>\\]*\.(?:jpg|jpeg|png|webp|avif)(?:\?[^"'\s<>\\]*)?""",
                RegexOption.IGNORE_CASE
            )
            val uuidRefRegex = Regex("""(?:/m/|"uuid"\s*:\s*")([A-Za-z0-9_-]{4,40})""")
            for (m in uuidRefRegex.findAll(unescapedHtml)) {
                val uid = m.groupValues[1]
                if (byUuid.containsKey(uid)) continue
                val start = (m.range.first - 900).coerceAtLeast(0)
                val end = (m.range.last + 900).coerceAtMost(unescapedHtml.length)
                val window = unescapedHtml.substring(start, end)
                val foundImg = cdnImageRegex.findAll(window)
                    .map { normalizeRemoteImageUrl(it.value, "https://www.aparatsport.com") }
                    .firstOrNull { isLikelyPosterImageUrl(it) }
                if (!foundImg.isNullOrBlank()) {
                    byUuid[uid] = foundImg
                }
            }

            return AparatPosterIndex(byUuid = byUuid, byTitleKey = byTitleKey)
        }

        fun extractAparatMatchPagePoster(html: String): String {
            if (html.isBlank()) return ""
            val metaPatterns = listOf(
                Regex("""<meta[^>]+(?:property|name)=["'](?:og:image|og:image:secure_url|twitter:image)["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["'](?:og:image|og:image:secure_url|twitter:image)["']""", RegexOption.IGNORE_CASE)
            )
            for (pattern in metaPatterns) {
                for (m in pattern.findAll(html)) {
                    val candidate = normalizeRemoteImageUrl(m.groupValues[1], "https://www.aparatsport.com")
                    if (isLikelyPosterImageUrl(candidate)) return candidate
                }
            }

            val ldRegex = Regex(
                """<script\b[^>]*type=["']application/ld\+json["'][^>]*>([\s\S]*?)</script>""",
                RegexOption.IGNORE_CASE
            )
            for (m in ldRegex.findAll(html)) {
                val found = runCatching {
                    val parsed = JSONTokener(m.groupValues[1].trim()).nextValue()
                    when (parsed) {
                        is JSONObject -> extractPosterUrl(parsed, "https://www.aparatsport.com")
                        else -> ""
                    }
                }.getOrDefault("")
                if (found.isNotBlank()) return found
            }

            val nextDataRegex = Regex(
                """<script[^>]*id=["']__NEXT_DATA__["'][^>]*>([\s\S]*?)</script>""",
                RegexOption.IGNORE_CASE
            )
            nextDataRegex.find(html)?.groupValues?.getOrNull(1)?.trim()?.let { rawJson ->
                val found = runCatching {
                    val parsed = JSONTokener(rawJson).nextValue()
                    if (parsed is JSONObject) extractPosterUrl(parsed, "https://www.aparatsport.com") else ""
                }.getOrDefault("")
                if (found.isNotBlank()) return found
            }

            val unescaped = html.replace("\\/", "/")
            val cdnImageRegex = Regex(
                """https?://[^"'\s<>\\]*(?:cdn\.asset\.aparat\.com|aparatsport\.(?:com|ir))[^"'\s<>\\]*\.(?:jpg|jpeg|png|webp|avif)(?:\?[^"'\s<>\\]*)?""",
                RegexOption.IGNORE_CASE
            )
            return cdnImageRegex.findAll(unescaped)
                .map { normalizeRemoteImageUrl(it.value, "https://www.aparatsport.com") }
                .firstOrNull { isLikelyPosterImageUrl(it) }
                .orEmpty()
        }

        fun extractTeamLogos(obj: JSONObject, defaultHost: String): Pair<String, String> {
            fun fromKeys(target: JSONObject, vararg keys: String): String {
                for (k in keys) {
                    val v = target.opt(k) ?: continue
                    when (v) {
                        is String -> {
                            val u = normalizeRemoteImageUrl(v, defaultHost)
                            if (u.isNotBlank()) return u
                        }
                        is JSONObject -> {
                            val u = normalizeRemoteImageUrl(
                                v.optString("logo").ifBlank {
                                    v.optString("logoUrl").ifBlank { v.optString("image") }
                                },
                                defaultHost
                            )
                            if (u.isNotBlank()) return u
                        }
                    }
                }
                return ""
            }

            val otherInfo = obj.optJSONObject("other_info")
            val layoutData = obj.optJSONObject("layoutData")
            var hostLogo = fromKeys(
                obj,
                "home_team_logo", "team1_logo", "host_logo", "hostLogo", "homeLogo", "team1Logo", "team1", "host", "homeTeam"
            ).ifBlank {
                layoutData?.let { fromKeys(it, "hostLogo", "homeLogo", "team1Logo", "host_logo") }.orEmpty()
            }.ifBlank {
                otherInfo?.let { fromKeys(it, "home_team_logo", "team1_logo", "host_logo", "homeLogo") }.orEmpty()
            }
            var guestLogo = fromKeys(
                obj,
                "away_team_logo", "team2_logo", "guest_logo", "guestLogo", "awayLogo", "team2Logo", "team2", "guest", "awayTeam"
            ).ifBlank {
                layoutData?.let { fromKeys(it, "guestLogo", "awayLogo", "team2Logo", "guest_logo") }.orEmpty()
            }.ifBlank {
                otherInfo?.let { fromKeys(it, "away_team_logo", "team2_logo", "guest_logo", "awayLogo") }.orEmpty()
            }

            if (hostLogo.isBlank() || guestLogo.isBlank()) {
                val teamsArr = obj.optJSONArray("teams") ?: obj.optJSONArray("competitors")
                if (teamsArr != null && teamsArr.length() >= 2) {
                    if (hostLogo.isBlank()) {
                        val t0 = teamsArr.optJSONObject(0)
                        if (t0 != null) {
                            hostLogo = normalizeRemoteImageUrl(
                                t0.optString("logo").ifBlank { t0.optString("image") },
                                defaultHost
                            )
                        }
                    }
                    if (guestLogo.isBlank()) {
                        val t1 = teamsArr.optJSONObject(1)
                        if (t1 != null) {
                            guestLogo = normalizeRemoteImageUrl(
                                t1.optString("logo").ifBlank { t1.optString("image") },
                                defaultHost
                            )
                        }
                    }
                }
            }
            return hostLogo to guestLogo
        }

        fun extractLeagueTitle(obj: JSONObject): String {
            val keys = listOf(
                "upperTitle", "league_name", "tournament_name", "competition_title",
                "league", "competition", "category", "sportName"
            )
            for (k in keys) {
                val v = obj.opt(k) ?: continue
                when (v) {
                    is String -> if (v.isNotBlank() && v != "null") return v.trim()
                    is JSONObject -> {
                        val t = v.optString("title").ifBlank { v.optString("name") }
                        if (t.isNotBlank() && t != "null") return t.trim()
                    }
                }
            }
            return ""
        }

        private fun extractFirstImageFromHtmlSnippet(snippet: String): String {
            if (snippet.isBlank()) return ""
            val attrRegex = Regex(
                """(?:src|data-src|data-original|data-lazy-src|poster)=["']([^"']+)["']""",
                RegexOption.IGNORE_CASE
            )
            for (m in attrRegex.findAll(snippet)) {
                val url = normalizeRemoteImageUrl(m.groupValues[1], "https://www.varzesh3.ir")
                if (isUsefulNewsPhotoUrl(url)) return url
            }
            val srcsetMatch = Regex("""srcset=["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(snippet)
            if (srcsetMatch != null) {
                val firstEntry = srcsetMatch.groupValues[1]
                    .split(',')
                    .firstOrNull()
                    ?.trim()
                    ?.substringBefore(' ')
                    .orEmpty()
                val url = normalizeRemoteImageUrl(firstEntry, "https://www.varzesh3.ir")
                if (isUsefulNewsPhotoUrl(url)) return url
            }
            val cdnMatch = Regex(
                """https?://[^"'\s)]+(?:news-cdn|video-icdn|cdn)\.varzesh3\.ir[^"'\s)]+\.(?:jpg|jpeg|png|webp)(?:\?[^"'\s)]*)?""",
                RegexOption.IGNORE_CASE
            ).find(snippet)
            if (cdnMatch != null) {
                return normalizeRemoteImageUrl(cdnMatch.value)
            }
            return ""
        }

        private fun isUsefulNewsPhotoUrl(url: String): Boolean {
            if (url.isBlank()) return false
            val lower = url.lowercase(Locale.US)
            if (!lower.startsWith("https://")) return false
            if (lower.endsWith(".svg") || lower.contains("favicon") || lower.contains("/logo")) return false
            return lower.contains(".jpg") || lower.contains(".jpeg") ||
                lower.contains(".png") || lower.contains(".webp") ||
                lower.contains("news-cdn.varzesh3.ir") || lower.contains("video-icdn.varzesh3.ir")
        }

        fun extractOgImageUrl(html: String): String {
            if (html.isBlank()) return ""
            val metaPatterns = listOf(
                Regex("""<meta[^>]+(?:property|name)=["'](?:og:image|og:image:secure_url|twitter:image)["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["'](?:og:image|og:image:secure_url|twitter:image)["']""", RegexOption.IGNORE_CASE)
            )
            for (pattern in metaPatterns) {
                for (m in pattern.findAll(html)) {
                    val candidate = normalizeRemoteImageUrl(m.groupValues[1], "https://www.varzesh3.ir")
                    if (isUsefulNewsPhotoUrl(candidate)) return candidate
                }
            }
            val cdnPhoto = Regex(
                """https?://news-cdn\.varzesh3\.ir/[^"'\s>]+?\.(?:jpg|jpeg|png|webp)(?:\?[^"'\s>]*)?""",
                RegexOption.IGNORE_CASE
            ).find(html)?.value
            if (!cdnPhoto.isNullOrBlank()) {
                return normalizeRemoteImageUrl(cdnPhoto)
            }
            return ""
        }

        fun extractVarzesh3NewsImageMap(html: String): Map<String, String> {
            if (html.isBlank()) return emptyMap()
            val map = mutableMapOf<String, String>()
            val refRegex = Regex("""/news/(\d+)/""")
            for (match in refRegex.findAll(html)) {
                val id = match.groupValues[1]
                if (map.containsKey(id)) continue
                val start = (match.range.first - 600).coerceAtLeast(0)
                val end = (match.range.last + 600).coerceAtMost(html.length)
                val window = html.substring(start, end)
                val img = extractFirstImageFromHtmlSnippet(window)
                if (img.isNotBlank()) {
                    map[id] = img
                }
            }
            return map
        }

        fun parseVarzesh3RssFeed(xml: String): List<NewsArticle> {
            val parser = runCatching { Xml.newPullParser() }.getOrElse {
                XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
            }
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(xml))

            val items = mutableListOf<NewsArticle>()
            var insideItem = false
            var title = ""
            var link = ""
            var description = ""
            var contentEncoded = ""
            var pubDate = ""
            var imageUrl = ""
            var currentTag = ""

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT && items.size < 40) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name.orEmpty().lowercase()
                        if (currentTag == "item") {
                            insideItem = true
                            title = ""
                            link = ""
                            description = ""
                            contentEncoded = ""
                            pubDate = ""
                            imageUrl = ""
                        } else if (insideItem && (
                                currentTag == "enclosure" ||
                                    currentTag == "media:content" ||
                                    currentTag == "media:thumbnail" ||
                                    currentTag == "itunes:image"
                                )
                        ) {
                            val attrUrl = parser.getAttributeValue(null, "url")
                                ?: parser.getAttributeValue(null, "href")
                                ?: ""
                            val normalized = normalizeRemoteImageUrl(attrUrl, "https://www.varzesh3.ir")
                            if (isUsefulNewsPhotoUrl(normalized) && imageUrl.isBlank()) {
                                imageUrl = normalized
                            }
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (insideItem) {
                            val txt = parser.text.orEmpty()
                            when (currentTag) {
                                "title" -> title += txt
                                "link" -> link += txt
                                "description" -> description += txt
                                "content:encoded", "encoded" -> contentEncoded += txt
                                "pubdate" -> pubDate += txt
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.orEmpty().lowercase()
                        if (tag == "item" && insideItem) {
                            insideItem = false
                            val cleanTitle = sanitizeNewsText(cleanHtmlText(title))
                            val cleanLink = safeVarzesh3MatchUrl(link.trim())
                            if (imageUrl.isBlank()) {
                                imageUrl = extractFirstImageFromHtmlSnippet("$contentEncoded $description")
                            }
                            val cleanSummary = sanitizeNewsText(cleanHtmlText(description))
                            if (cleanTitle.isNotBlank() && cleanLink.isNotBlank()) {
                                val id = Regex("""/news/(\d+)""").find(cleanLink)?.groupValues?.getOrNull(1)
                                    ?: cleanLink.hashCode().toString()
                                items.add(
                                    NewsArticle(
                                        id = id,
                                        title = cleanTitle,
                                        summary = cleanSummary,
                                        link = cleanLink,
                                        imageUrl = imageUrl,
                                        publishedAtFa = formatNewsTimeFa(pubDate),
                                        sourceName = "",
                                        category = classifyNewsCategory(cleanTitle, cleanLink, cleanSummary)
                                    )
                                )
                            }
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
            return items
        }

        fun parseVarzesh3MainSlider(html: String): List<NewsArticle> {
            if (html.isBlank()) return emptyList()
            val sliderArray = extractSliderNewsJsonArray(html) ?: return emptyList()
            val results = mutableListOf<NewsArticle>()
            val seenIds = mutableSetOf<String>()

            for (i in 0 until sliderArray.length()) {
                val obj = sliderArray.optJSONObject(i) ?: continue
                val title = sanitizeNewsText(cleanHtmlText(obj.optString("title")))
                if (title.isBlank()) continue
                val rawLink = obj.optString("link").trim()
                val safeLink = safeVarzesh3MatchUrl(rawLink)
                if (safeLink.isBlank()) continue
                val rawPic = obj.optString("picturePath").ifBlank { obj.optString("image") }
                val imageUrl = normalizeRemoteImageUrl(rawPic, "https://www.varzesh3.ir")
                val shortDesc = sanitizeNewsText(cleanHtmlText(obj.optString("shortDescription")))
                val subtitle = sanitizeNewsText(cleanHtmlText(obj.optString("subtitle")))
                val summary = shortDesc.ifBlank { subtitle }
                val newsId = Regex("""/news/(\d+)""").find(safeLink)?.groupValues?.getOrNull(1)
                    ?: obj.optString("id").takeIf { it.isNotBlank() }?.let { "slider_$it" }
                    ?: safeLink.hashCode().toString()
                if (!seenIds.add(newsId)) continue

                results.add(
                    NewsArticle(
                        id = newsId,
                        title = title,
                        summary = summary,
                        link = safeLink,
                        imageUrl = imageUrl,
                        publishedAtFa = "",
                        sourceName = "",
                        category = classifyNewsCategory(title, safeLink, summary)
                    )
                )
            }
            return results
        }

        private fun extractSliderNewsJsonArray(html: String): JSONArray? {
            // 1. Direct unescaped JSON payload (e.g., __NEXT_DATA__ or API JSON)
            extractBalancedJsonArrayByKey(html, "sliderNews")?.let { return it }

            // 2. Direct escaped JSON array inside Next.js App Router RSC payload:
            //    self.__next_f.push([1,"...\"sliderNews\":[{\"id\":...}]..."])
            extractEscapedJsonArrayByKey(html, "sliderNews")?.let { return it }

            return null
        }

        fun parseMatchHighlightsHtml(html: String): List<MatchHighlightItem> {
            if (html.isBlank()) return emptyList()
            val results = mutableListOf<MatchHighlightItem>()
            val seenIds = mutableSetOf<String>()

            fun isVideoItemsArray(arr: JSONArray): Boolean {
                if (arr.length() == 0) return false
                for (i in 0 until arr.length().coerceAtMost(5)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val link = obj.optString("link")
                    val cover = obj.optString("cover")
                    val duration = obj.optString("duration")
                    if (link.contains("/video/", ignoreCase = true) ||
                        (cover.isNotBlank() && duration.isNotBlank())
                    ) {
                        return true
                    }
                }
                return false
            }

            val itemsArray = extractBalancedJsonArrayByKey(html, "items", ::isVideoItemsArray)
                ?: extractEscapedJsonArrayByKey(html, "items", ::isVideoItemsArray)

            if (itemsArray != null) {
                for (i in 0 until itemsArray.length()) {
                    val obj = itemsArray.optJSONObject(i) ?: continue
                    val rawLink = obj.optString("link").trim()
                    val idFromField = obj.opt("id")?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                    val idFromLink = Regex("""/video/(\d+)""").find(rawLink)?.groupValues?.getOrNull(1)
                    val videoId = idFromField ?: idFromLink ?: continue
                    if (!videoId.all(Char::isDigit) || !seenIds.add(videoId)) continue

                    val rawTitle = sanitizeNewsText(cleanHtmlText(obj.optString("title")))
                    if (rawTitle.isBlank()) continue
                    val coverRaw = obj.optString("cover")
                        .ifBlank { obj.optString("picturePath") }
                        .ifBlank { obj.optString("thumbnail") }
                    val posterUrl = normalizeRemoteImageUrl(coverRaw, "https://video-icdn.varzesh3.ir")
                    val rawDuration = obj.optString("duration").trim()
                    val cleanDuration = if (rawDuration.isNotBlank() && rawDuration != "null") {
                        toPersianDigits(rawDuration)
                    } else {
                        ""
                    }
                    val rawPublished = obj.optString("persianPublishedOn").trim()
                        .let { if (it == "تازه" || it == "null") "" else it }
                        .ifBlank { formatNewsTimeFa(obj.optString("publishedOn").trim()) }
                    val safeVideoUrl = safeHttpsUrl(rawLink, setOf("video.varzesh3.ir"))
                        .ifBlank { "https://video.varzesh3.ir/video/$videoId/" }

                    results.add(
                        MatchHighlightItem(
                            id = videoId,
                            title = toPersianDigits(rawTitle),
                            posterUrl = posterUrl,
                            duration = cleanDuration,
                            publishedAtFa = toPersianDigits(rawPublished),
                            videoPageUrl = safeVideoUrl
                        )
                    )
                    if (results.size >= 20) break
                }
            }

            if (results.isNotEmpty()) return results

            // HTML anchor fallback if RSC JSON payload structure changes
            val anchorRegex = Regex(
                """<a\b[^>]*href=["'](https?://video\.varzesh3\.ir/video/(\d+)/[^"']*)["'][^>]*>([\s\S]*?)</a>""",
                setOf(RegexOption.IGNORE_CASE)
            )
            val imgAltRegex = Regex("""<img\b[^>]*alt=["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
            val imgSrcRegex = Regex("""<img\b[^>]*src=["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
            val durationRegex = Regex("""(?<!\d)(\d{1,2}:\d{2}(?::\d{2})?)(?!\d)""")

            for (match in anchorRegex.findAll(html)) {
                val videoUrl = safeHttpsUrl(match.groupValues[1], setOf("video.varzesh3.ir"))
                val videoId = match.groupValues[2]
                if (videoId.isBlank() || !seenIds.add(videoId)) continue
                val inner = match.groupValues[3]
                val rawTitle = sanitizeNewsText(
                    cleanHtmlText(imgAltRegex.find(inner)?.groupValues?.getOrNull(1).orEmpty())
                )
                if (rawTitle.isBlank()) continue
                val rawSrc = imgSrcRegex.find(inner)?.groupValues?.getOrNull(1).orEmpty()
                    .substringBefore("?w=")
                val posterUrl = normalizeRemoteImageUrl(rawSrc, "https://video-icdn.varzesh3.ir")
                val duration = durationRegex.find(inner)?.groupValues?.getOrNull(1)
                    ?.let { toPersianDigits(it) }
                    .orEmpty()

                results.add(
                    MatchHighlightItem(
                        id = videoId,
                        title = toPersianDigits(rawTitle),
                        posterUrl = posterUrl,
                        duration = duration,
                        publishedAtFa = "",
                        videoPageUrl = videoUrl.ifBlank { "https://video.varzesh3.ir/video/$videoId/" }
                    )
                )
                if (results.size >= 20) break
            }

            return results
        }

        private fun extractEscapedJsonArrayByKey(
            html: String,
            key: String,
            predicate: (JSONArray) -> Boolean = { true }
        ): JSONArray? {
            val marker = """\"$key\":"""
            var searchFrom = 0
            while (searchFrom < html.length) {
                val keyIdx = html.indexOf(marker, startIndex = searchFrom)
                if (keyIdx < 0) return null
                var i = keyIdx + marker.length
                while (i < html.length && html[i].isWhitespace()) i++
                if (i < html.length && html[i] == '[') {
                    val arrayStart = i
                    var depth = 0
                    var inEscapedString = false
                    while (i < html.length) {
                        val ch = html[i]
                        if (ch == '\\') {
                            var bsCount = 0
                            while (i + bsCount < html.length && html[i + bsCount] == '\\') {
                                bsCount++
                            }
                            val nextIdx = i + bsCount
                            if (nextIdx < html.length && html[nextIdx] == '"') {
                                // Single backslash + quote (\") is an unescaped JSON string delimiter inside the JS string.
                                // Odd >= 3 (\\\" ) is an escaped quote inside a JSON string value.
                                if (bsCount == 1) {
                                    inEscapedString = !inEscapedString
                                }
                                i = nextIdx + 1
                            } else {
                                i = nextIdx
                            }
                            continue
                        }
                        if (!inEscapedString) {
                            when (ch) {
                                '[' -> depth++
                                ']' -> {
                                    depth--
                                    if (depth == 0) {
                                        val escapedSlice = html.substring(arrayStart, i + 1)
                                        val unescaped = unescapeJsStringFragment(escapedSlice)
                                        val parsed = runCatching { JSONArray(unescaped) }.getOrNull()
                                        if (parsed != null && predicate(parsed)) return parsed
                                        break
                                    }
                                }
                            }
                        }
                        i++
                    }
                }
                searchFrom = keyIdx + marker.length
            }
            return null
        }

        private fun unescapeJsStringFragment(escaped: String): String {
            val sb = StringBuilder(escaped.length)
            var i = 0
            while (i < escaped.length) {
                val ch = escaped[i]
                if (ch == '\\' && i + 1 < escaped.length) {
                    when (val next = escaped[i + 1]) {
                        '"' -> { sb.append('"'); i += 2 }
                        '\\' -> { sb.append('\\'); i += 2 }
                        '/' -> { sb.append('/'); i += 2 }
                        '\'' -> { sb.append('\''); i += 2 }
                        'n' -> { sb.append('\n'); i += 2 }
                        'r' -> { sb.append('\r'); i += 2 }
                        't' -> { sb.append('\t'); i += 2 }
                        'b' -> { sb.append('\b'); i += 2 }
                        'f' -> { sb.append('\u000C'); i += 2 }
                        'u' -> {
                            if (i + 5 < escaped.length) {
                                val hex = escaped.substring(i + 2, i + 6)
                                val code = hex.toIntOrNull(16)
                                if (code != null) {
                                    sb.append(code.toChar())
                                    i += 6
                                } else {
                                    sb.append(next); i += 2
                                }
                            } else {
                                sb.append(next); i += 2
                            }
                        }
                        else -> { sb.append(next); i += 2 }
                    }
                } else {
                    sb.append(ch)
                    i++
                }
            }
            return sb.toString()
        }

        private fun extractBalancedJsonArrayByKey(
            text: String,
            key: String,
            predicate: (JSONArray) -> Boolean = { true }
        ): JSONArray? {
            val marker = "\"$key\":"
            var searchFrom = 0
            while (searchFrom < text.length) {
                val keyIdx = text.indexOf(marker, startIndex = searchFrom)
                if (keyIdx < 0) return null
                var i = keyIdx + marker.length
                while (i < text.length && text[i].isWhitespace()) i++
                if (i < text.length && text[i] == '[') {
                    val arrayStart = i
                    var depth = 0
                    var inString = false
                    var escaped = false
                    while (i < text.length) {
                        val ch = text[i]
                        if (inString) {
                            if (escaped) {
                                escaped = false
                            } else if (ch == '\\') {
                                escaped = true
                            } else if (ch == '"') {
                                inString = false
                            }
                        } else {
                            when (ch) {
                                '"' -> inString = true
                                '[' -> depth++
                                ']' -> {
                                    depth--
                                    if (depth == 0) {
                                        val jsonSlice = text.substring(arrayStart, i + 1)
                                        val parsed = runCatching { JSONArray(jsonSlice) }.getOrNull()
                                        if (parsed != null && predicate(parsed)) return parsed
                                        break
                                    }
                                }
                            }
                        }
                        i++
                    }
                }
                searchFrom = keyIdx + marker.length
            }
            return null
        }

        fun extractVarzesh3ArticleBody(html: String): String {
            if (html.isBlank()) return ""

            val cleanDom = stripNonContentHtmlBlocks(html)

            // 1. Primary: balanced <div class="...news-body|news-text|article-body..."> container
            val bodyContainer = extractBalancedDivByClass(
                cleanDom,
                listOf("news-body", "news-text", "article-body")
            )
            if (!bodyContainer.isNullOrBlank()) {
                val innerClean = bodyContainer
                    .replace(Regex("""<(?:aside|figure|figcaption|iframe|button|nav|form)\b[\s\S]*?</(?:aside|figure|figcaption|iframe|button|nav|form)>""", RegexOption.IGNORE_CASE), " ")
                val paragraphs = extractCleanParagraphs(innerClean, minLength = 12)
                if (paragraphs.isNotEmpty()) {
                    return paragraphs.joinToString("\n\n")
                }
                val fallbackBlock = sanitizeNewsText(
                    cleanHtmlText(
                        innerClean.replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
                    )
                )
                if (fallbackBlock.length > 30 && !looksLikeRawMarkupOrJson(fallbackBlock)) {
                    return fallbackBlock
                }
            }

            // 2. Fallback: JSON-LD NewsArticle.articleBody
            val ldRegex = Regex(
                """<script\b[^>]*type=["']application/ld\+json["'][^>]*>([\s\S]*?)</script>""",
                setOf(RegexOption.IGNORE_CASE)
            )
            for (match in ldRegex.findAll(html)) {
                val body = runCatching {
                    val parsed = JSONTokener(match.groupValues[1].trim()).nextValue()
                    when (parsed) {
                        is JSONObject -> parsed.optString("articleBody").takeIf { it.isNotBlank() }
                        else -> null
                    }
                }.getOrNull()
                if (!body.isNullOrBlank()) {
                    val cleaned = sanitizeNewsText(cleanHtmlText(body))
                    if (cleaned.length > 30 && !looksLikeRawMarkupOrJson(cleaned)) {
                        return cleaned
                    }
                }
            }

            // 3. Last-resort fallback: strict <p> tags inside <article>/<main> (or stripped body)
            val strippedLayout = cleanDom
                .replace(Regex("""<(?:header|nav|footer|aside)\b[\s\S]*?</(?:header|nav|footer|aside)>""", RegexOption.IGNORE_CASE), " ")
            val scoped = Regex("""<(?:article|main)\b[^>]*>([\s\S]*?)</(?:article|main)>""", RegexOption.IGNORE_CASE)
                .find(strippedLayout)?.groupValues?.getOrNull(1)
                ?: strippedLayout
            val paragraphs = extractCleanParagraphs(scoped, minLength = 40).take(12)
            return paragraphs.joinToString("\n\n")
        }

        private fun stripNonContentHtmlBlocks(html: String): String {
            return html
                .replace(Regex("""<script\b[\s\S]*?</script>""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""<style\b[\s\S]*?</style>""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""<svg\b[\s\S]*?</svg>""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""<noscript\b[\s\S]*?</noscript>""", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("""<!--[\s\S]*?-->"""), " ")
        }

        private fun extractBalancedDivByClass(html: String, classTokens: List<String>): String? {
            val tokenPattern = classTokens.joinToString("|") { Regex.escape(it) }
            val startRegex = Regex(
                """<div\b[^>]*class=["'][^"']*\b(?:$tokenPattern)\b[^"']*["'][^>]*>""",
                RegexOption.IGNORE_CASE
            )
            val startMatch = startRegex.find(html) ?: return null
            val contentStart = startMatch.range.last + 1
            val divTagRegex = Regex("""<(/?)div\b[^>]*>""", RegexOption.IGNORE_CASE)
            var depth = 1
            for (tag in divTagRegex.findAll(html, contentStart)) {
                val isClose = tag.groupValues[1] == "/"
                if (isClose) {
                    depth--
                    if (depth == 0) {
                        return html.substring(contentStart, tag.range.first)
                    }
                } else {
                    depth++
                }
            }
            return html.substring(contentStart)
        }

        private fun extractCleanParagraphs(htmlFragment: String, minLength: Int): List<String> {
            // Strict <p> tag match: must be followed by whitespace or '>' so <path>/<picture>/<pre> NEVER match
            val pRegex = Regex("""<p(?:\s[^>]*)?>([\s\S]*?)</p>""", RegexOption.IGNORE_CASE)
            return pRegex.findAll(htmlFragment)
                .map { sanitizeNewsText(cleanHtmlText(it.groupValues[1])) }
                .filter { text ->
                    text.length >= minLength && !looksLikeRawMarkupOrJson(text)
                }
                .distinct()
                .toList()
        }

        private fun looksLikeRawMarkupOrJson(text: String): Boolean {
            val lower = text.lowercase(Locale.US)
            return lower.contains("\"@context\"") ||
                lower.contains("\"@type\"") ||
                lower.contains("self.__next_f") ||
                lower.contains("schema.org") ||
                lower.contains("varzesh3.ir") ||
                text.contains("کپی‌رایت") ||
                text.contains("کلیه حقوق") ||
                (text.contains("صفحه‌اصلی") && text.contains("جدول لیگ"))
        }

        fun sanitizeNewsText(raw: String): String {
            if (raw.isBlank()) return ""
            return raw
                .replace(
                    Regex("""به\s+گزارش\s+(?:خبرنگار\s+)?(?:سایت\s+)?["«“']?\s*ورزش[\s\u200C]*(?:سه|3|۳)\s*["»”']?\s*[،,:؛-]*\s*"""),
                    ""
                )
                .replace(
                    Regex("""["«“']?\s*ورزش[\s\u200C]*(?:سه|3|۳)\s*["»”']?"""),
                    ""
                )
                .replace(
                    Regex("""(?:https?://)?(?:www\.)?varzesh3\.(?:ir|com)""", RegexOption.IGNORE_CASE),
                    ""
                )
                .replace(
                    Regex("""\bvarzesh3\b""", RegexOption.IGNORE_CASE),
                    ""
                )
                .replace(Regex("""^[،,:؛\-–—\s]+"""), "")
                .replace(Regex("""[ \t]{2,}"""), " ")
                .replace(Regex("""\s+([،.؛:!؟])"""), "$1")
                .trim()
        }

        fun parseVarzesh3NewsPageHtml(
            html: String,
            imageMap: Map<String, String> = extractVarzesh3NewsImageMap(html)
        ): List<NewsArticle> {
            val articles = mutableListOf<NewsArticle>()
            val seenIds = mutableSetOf<String>()

            val linkRegex = Regex(
                """<a[^>]+href=["'](https?://www\.varzesh3\.ir)?(/news/(\d+)/[^"']*)["'][^>]*>([\s\S]{4,360}?)</a>""",
                setOf(RegexOption.IGNORE_CASE)
            )
            for (match in linkRegex.findAll(html)) {
                val path = match.groupValues[2]
                val id = match.groupValues[3]
                if (id in seenIds) continue
                val inner = match.groupValues[4]
                val headline = sanitizeNewsText(cleanHtmlText(inner))
                if (headline.length < 14) continue
                val fullLink = safeVarzesh3MatchUrl(path)
                if (fullLink.isBlank()) continue
                seenIds.add(id)
                val imgUrl = extractFirstImageFromHtmlSnippet(inner).ifBlank {
                    imageMap[id].orEmpty()
                }
                articles.add(
                    NewsArticle(
                        id = id,
                        title = headline,
                        summary = "",
                        link = fullLink,
                        imageUrl = imgUrl,
                        publishedAtFa = "",
                        sourceName = "",
                        category = classifyNewsCategory(headline, fullLink)
                    )
                )
                if (articles.size >= 36) break
            }
            return articles
        }

        fun cleanHtmlText(raw: String): String {
            if (raw.isBlank()) return ""
            val decoded = runCatching {
                HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
            }.getOrElse {
                raw.replace(Regex("""<[^>]+>"""), " ")
                    .replace("&nbsp;", " ")
                    .replace("&amp;", "&")
                    .replace("&quot;", "\"")
                    .replace("&#39;", "'")
                    .replace("&lt;", "<")
                    .replace("&gt;", ">")
                    .replace("&zwnj;", "\u200C")
            }
            return decoded
                .replace('\uFFFC', ' ')
                .replace(Regex("""[ \t]+"""), " ")
                .replace(Regex("""\n{3,}"""), "\n\n")
                .trim()
        }

        private fun containsCategoryKeyword(paddedText: String, keyword: String, exactWord: Boolean): Boolean {
            if (paddedText.isBlank() || keyword.isBlank()) return false
            return if (exactWord) {
                paddedText.contains(" $keyword ")
            } else {
                paddedText.contains(keyword)
            }
        }

        private val OTHER_EXACT_KEYWORDS: List<String> by lazy {
            listOf(
                "شنا", "کشتی", "تنیس", "جودو", "بوکس", "ووشو", "پدل", "اسنوکر",
                "بیلیارد", "هندبال", "شطرنج", "کاراته", "فوتسال", "nba", "ufc",
                "ان بی ای", "فرمول یک", "فرمول 1", "موتوجی پی"
            ).map { normalizePersianCategoryText(it) }
        }

        private val OTHER_STEM_KEYWORDS: List<String> by lazy {
            listOf(
                "والیبال", "بسکتبال", "تکواندو", "وزنه برداری", "المپیک",
                "پارالمپیک", "دوومیدانی", "تیراندازی", "شمشیربازی", "بدمینتون",
                "پینگ پنگ", "فوتبال ساحلی", "دوچرخه سواری", "کشتی گیر", "کشتی ازاد",
                "کشتی فرنگی", "وحید شمسایی", "شمسایی"
            ).map { normalizePersianCategoryText(it) }
        }

        private val IRAN_EXACT_KEYWORDS: List<String> by lazy {
            listOf(
                "فولاد", "پیکان", "خیبر", "الومینیوم", "سایپا", "داماش", "یوزها",
                "باشگاه هوادار", "تیم هوادار", "تارتار", "ربیعی", "رحمتی",
                "نکونام", "کارتال", "گاریدو", "مورایس", "نویدکیا", "منصوریان",
                "اسکوچیچ", "هاشمیان", "شهراورد", "دربی پایتخت"
            ).map { normalizePersianCategoryText(it) }
        }

        private val IRAN_STEM_KEYWORDS: List<String> by lazy {
            listOf(
                "پرسپولیس", "استقلال", "سپاهان", "تراکتور", "ذوب اهن", "گل گهر",
                "ملوان", "نساجی", "مس رفسنجان", "مس کرمان", "شمس اذر", "چادرملو",
                "فجر سپاسی", "صنعت نفت", "نفت مسجدسلیمان", "پارس جنوبی",
                "لیگ برتر ایران", "خلیج فارس", "جام حذفی ایران", "لیگ ازادگان",
                "لیگ یک ایران", "سازمان لیگ", "فدراسیون فوتبال ایران",
                "کمیته انضباطی", "کمیته استیناف", "کمیته داوران",
                "ورزشگاه ازادی", "نقش جهان", "یادگار امام", "سن سیروس",
                "فوتبال ایران", "تیم ملی ایران", "تیم ملی فوتبال ایران",
                "قلعه نویی", "مهدی تاج", "بیرانوند", "طارمی", "سردار ازمون",
                "جهانبخش", "سامان قدوس", "محمد محبی", "قایدی", "قلی زاده",
                "عزت اللهی", "کنعانی", "شجاع خلیل زاده", "پورعلی گنجی",
                "پیام نیازمند", "رجب زاده", "بختیاری زاده", "سا پینتو",
                "گل محمدی", "مازیار زارع", "علی دایی", "علی کریمی",
                "مهدوی کیا", "عابدزاده", "کریم باقری"
            ).map { normalizePersianCategoryText(it) }
        }

        private val WORLD_EXACT_KEYWORDS: List<String> by lazy {
            listOf(
                "سری ا", "اروپا", "یوفا", "فیفا", "مصر", "ولز", "عراق", "اردن",
                "امریکا", "ترکیه", "رئال", "بارسا", "سویا", "بتیس", "اینتر",
                "یووه", "مارسی", "لیون", "لیل", "پورتو", "اژاکس", "اس رم", "ا اس رم",
                "السد", "العین", "سانتوس", "مادرید",
                "مسی", "پدری", "گاوی", "کروس", "رودری", "ساکا", "فودن", "کانته",
                "فلیک", "توخل", "کلوپ", "اسلوت", "دشان", "کونته", "اموریم", "مارسکا"
            ).map { normalizePersianCategoryText(it) }
        }

        private val WORLD_STEM_KEYWORDS: List<String> by lazy {
            listOf(
                // Competitions & awards
                "لیگ ملت ها", "لیگ قهرمانان اروپا", "چمپیونزلیگ", "لیگ اروپا",
                "لیگ کنفرانس", "لالیگا", "کالچو", "بوندسلیگا", "لوشامپیونه",
                "لیگ برتر انگلیس", "پریمیرلیگ", "جام حذفی انگلیس", "اف ای کاپ",
                "کوپا دل ری", "کوپا امریکا", "جام ملت های اروپا", "جام جهانی",
                "جام باشگاه های جهان", "لیگ روشن", "لیگ عربستان", "لیگ ترکیه",
                "سوپرلیگ", "توپ طلا", "بالون دور", "کفش طلا", "فوتبال جهان",
                "فوتبال اروپا",
                // Non-Iran national teams
                "اسپانیا", "فرانسه", "المان", "انگلیس", "ایتالیا", "برزیل",
                "ارژانتین", "پرتغال", "هلند", "بلژیک", "کرواسی", "اروگوئه",
                "کلمبیا", "مراکش", "ژاپن", "کره جنوبی", "استرالیا", "عربستان",
                "امارات", "ازبکستان", "سنگال", "نیجریه", "مکزیک", "کانادا",
                "سوئیس", "اتریش", "دانمارک", "سوئد", "نروژ", "لهستان",
                "صربستان", "اوکراین", "اسکاتلند",
                // Clubs
                "بارسلونا", "اتلتیکو", "والنسیا", "بیلبائو", "ویارئال", "سوسیداد",
                "خیرونا", "لیورپول", "ارسنال", "منچستر", "من سیتی", "چلسی",
                "تاتنهام", "نیوکاسل", "استون ویلا", "وستهام", "وستهم", "برایتون",
                "فولام", "اورتون", "ناتینگهام", "بایرن", "دورتموند", "لورکوزن",
                "لایپزیگ", "فرانکفورت", "اشتوتگارت", "میلان", "یوونتوس", "ناپولی",
                "لاتزیو", "اتالانتا", "فیورنتینا", "بولونیا", "پاری سن ژرمن",
                "پی اس جی", "موناکو", "ایندهوون", "فاینورد", "بنفیکا", "اسپورتینگ",
                "گالاتاسرای", "فنرباغچه", "بشیکتاش", "الهلال", "النصر", "الاتحاد",
                "الاهلی", "الدحیل", "اینتر میامی", "فلامینگو", "بوکاجونیورز", "ریورپلاته",
                // Stars, managers & stadiums
                "رونالدو", "امباپه", "هالند", "وینیسیوس", "بلینگام", "یامال",
                "لواندوفسکی", "رافینیا", "کورتوا", "مودریچ", "والورده", "رودریگو",
                "محمد صلاح", "فن دایک", "پالمر", "دی بروینه", "هری کین", "موسیالا",
                "ویرتز", "لاوتارو", "دیبالا", "اوسیمن", "نیمار", "بنزما",
                "سادیو مانه", "ریاض محرز", "زیدان", "گواردیولا", "انچلوتی",
                "ارتتا", "الونسو", "مورینیو", "انریکه", "سیمئونه", "اینزاگی",
                "اسپالتی", "دلافوئنته", "ناگلزمان", "اسکالونی", "ونسان کمپانی",
                "برنابئو", "نوکمپ", "انفیلد", "الدترافورد", "سن سیرو"
            ).map { normalizePersianCategoryText(it) }
        }

        fun classifyNewsCategory(
            title: String,
            link: String,
            summary: String = ""
        ): NewsCategory {
            val normTitle = normalizePersianCategoryText(title)
            val normSummary = normalizePersianCategoryText(summary)
            val normLink = normalizePersianCategoryText(link)

            val paddedTitle = if (normTitle.isNotBlank()) " $normTitle " else ""
            val paddedBody = listOf(normSummary, normLink)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .let { if (it.isNotBlank()) " $it " else "" }
            val paddedAll = "$paddedTitle$paddedBody"

            val isOther = OTHER_EXACT_KEYWORDS.any { containsCategoryKeyword(paddedAll, it, exactWord = true) } ||
                OTHER_STEM_KEYWORDS.any { containsCategoryKeyword(paddedAll, it, exactWord = false) }
            if (isOther) return NewsCategory.OTHER

            fun score(paddedText: String, exactKeys: List<String>, stemKeys: List<String>): Int {
                if (paddedText.isBlank()) return 0
                return exactKeys.count { containsCategoryKeyword(paddedText, it, exactWord = true) } +
                    stemKeys.count { containsCategoryKeyword(paddedText, it, exactWord = false) }
            }

            val iranTitleHits = score(paddedTitle, IRAN_EXACT_KEYWORDS, IRAN_STEM_KEYWORDS)
            val worldTitleHits = score(paddedTitle, WORLD_EXACT_KEYWORDS, WORLD_STEM_KEYWORDS)
            val iranBodyHits = score(paddedBody, IRAN_EXACT_KEYWORDS, IRAN_STEM_KEYWORDS)
            val worldBodyHits = score(paddedBody, WORLD_EXACT_KEYWORDS, WORLD_STEM_KEYWORDS)

            val iranTotalHits = iranTitleHits * 2 + iranBodyHits
            val worldTotalHits = worldTitleHits * 2 + worldBodyHits

            return when {
                worldTotalHits == 0 && iranTotalHits == 0 -> NewsCategory.ALL
                iranTotalHits == 0 -> NewsCategory.WORLD_FOOTBALL
                worldTotalHits == 0 -> NewsCategory.IRAN_FOOTBALL
                iranTitleHits > 0 && worldTitleHits == 0 -> NewsCategory.IRAN_FOOTBALL
                worldTitleHits > 0 && iranTitleHits == 0 -> NewsCategory.WORLD_FOOTBALL
                worldTotalHits > iranTotalHits -> NewsCategory.WORLD_FOOTBALL
                else -> NewsCategory.IRAN_FOOTBALL
            }
        }

        private fun normalizePersianCategoryText(raw: String): String {
            if (raw.isBlank()) return ""
            return Normalizer.normalize(raw, Normalizer.Form.NFKC)
                .lowercase(Locale.US)
                .replace('ي', 'ی')
                .replace('ك', 'ک')
                .replace('ة', 'ه')
                .replace('آ', 'ا')
                .replace('أ', 'ا')
                .replace('إ', 'ا')
                .replace("ی\u0654", "ئ")
                .replace('\u200C', ' ')
                .replace(Regex("""[\u064B-\u065F\u0670]"""), "")
                .replace(Regex("""[-_/:،,.!؟?«»"'()\[\]؛;–—]+"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
        }

        private fun formatNewsTimeFa(rawDate: String): String {
            if (rawDate.isBlank()) return ""
            val patterns = listOf(
                "EEE, dd MMM yyyy HH:mm:ss Z",
                "EEE, dd MMM yyyy HH:mm:ss z",
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                "yyyy-MM-dd'T'HH:mm:ssXXX"
            )
            val millis = patterns.firstNotNullOfOrNull { pattern ->
                runCatching {
                    SimpleDateFormat(pattern, Locale.US).parse(rawDate.trim())?.time
                }.getOrNull()
            } ?: return ""

            val diffMin = ((System.currentTimeMillis() - millis) / 60_000L).coerceAtLeast(0L)
            return when {
                diffMin < 2L -> "هم‌اکنون"
                diffMin < 60L -> "${toPersianDigits(diffMin.toInt())} دقیقه پیش"
                diffMin < 24L * 60L -> "${toPersianDigits((diffMin / 60L).toInt())} ساعت پیش"
                else -> "${toPersianDigits((diffMin / (24L * 60L)).toInt())} روز پیش"
            }
        }

        private val CLOCK_TIME_REGEX = Regex("""(?<!\d)([01]?\d|2[0-3]):([0-5]\d)(?::[0-5]\d)?(?!\d)""")
        private val STRONG_VERSUS_SPLIT_REGEX = Regex(
            """\s*(?:-|–|—|\s+ـ\s+|/|×|\bvs\.?\b|در\s+برابر|به\s+مصاف|رو\s*در\s*روی|مقابل|برابر)\s*""",
            RegexOption.IGNORE_CASE
        )
        private val SOFT_VERSUS_SPLIT_REGEX = Regex("""\s+(?:و|با)\s+""")
        private val LEADING_NOISE_PREFIX_REGEX = Regex(
            """^(?:پخش\s+زنده|زنده|فوتبال|بسکتبال|والیبال|فوتسال|هندبال|تنیس|کشتی|اسنوکر|مسابقه|مسابقات|دیدار|بازی|رقابت|مصاف|نبرد)\s+"""
        )
        private val TEAM_ALIAS_MAP = mapOf(
            "پیاسجی" to "پاریسنژرمن",
            "پاریس" to "پاریسنژرمن",
            "منسیتی" to "منچسترسیتی",
            "منیونایتد" to "منچستریونایتد",
            "منچستر" to "منچستریونایتد",
            "بارسا" to "بارسلونا",
            "بایرن" to "بایرنمونیخ",
            "اتلتیکو" to "اتلتیکومادرید",
            "ولوز" to "ولورهمپتون",
            "وولورهمپتون" to "ولورهمپتون",
            "وستهام" to "وستهم",
            "وستهمیونایتد" to "وستهم",
            "وستهامیونایتد" to "وستهم",
            "ناتینگهمفارست" to "ناتینگهامفارست",
            "رئال" to "رئالمادرید",
            "تراکتورسازی" to "تراکتور",
            "استقلالتهران" to "استقلال",
            "پرسپولیستهران" to "پرسپولیس",
            "سپاهاناصفهان" to "سپاهان",
            "ذوبآهناصفهان" to "ذوباهن",
            "فولادخوزستان" to "فولاد"
        )

        fun tehranClockTimeFromEpoch(rawEpoch: Long): String {
            val millis = if (rawEpoch < 100_000_000_000L) rawEpoch * 1000L else rawEpoch
            val cal = Calendar.getInstance(TEHRAN_TIME_ZONE, Locale.US)
            cal.timeInMillis = millis
            val h = cal.get(Calendar.HOUR_OF_DAY)
            val m = cal.get(Calendar.MINUTE)
            return toPersianDigits(String.format(Locale.US, "%02d:%02d", h, m))
        }

        fun extractClockTimeFromText(raw: String): String {
            val ascii = toAsciiDigits(raw).trim()
            if (ascii.isBlank() || ascii.equals("null", ignoreCase = true)) return ""
            ISO_DATE_TIME_REGEX.find(ascii)?.groupValues?.getOrNull(1)?.let { isoTs ->
                val patterns = listOf(
                    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                    "yyyy-MM-dd'T'HH:mm:ss'Z'",
                    "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                    "yyyy-MM-dd'T'HH:mm:ssXXX",
                    "yyyy-MM-dd'T'HH:mm:ssZ"
                )
                for (pattern in patterns) {
                    val parsedDate = runCatching {
                        SimpleDateFormat(pattern, Locale.US).apply {
                            if (pattern.endsWith("'Z'")) timeZone = TimeZone.getTimeZone("UTC")
                        }.parse(isoTs)
                    }.getOrNull()
                    if (parsedDate != null) {
                        return tehranClockTimeFromEpoch(parsedDate.time)
                    }
                }
            }
            val clockMatch = CLOCK_TIME_REGEX.find(ascii) ?: return ""
            val h = clockMatch.groupValues[1].toIntOrNull() ?: return ""
            val m = clockMatch.groupValues[2].toIntOrNull() ?: return ""
            if (h !in 0..23 || m !in 0..59) return ""
            return toPersianDigits(String.format(Locale.US, "%02d:%02d", h, m))
        }

        fun extractProgramClockTime(obj: JSONObject, fallbackObj: JSONObject? = null): String {
            val nodes = listOfNotNull(obj, fallbackObj)
            val timeKeys = listOf(
                "startAt", "streamStartAt", "start_at", "stream_start_at",
                "start_time", "startTime", "clock", "hour", "playTime", "programTime",
                "match_time", "matchTime", "beginTime", "begin_time", "kickoff",
                "kickoffTime", "kickoff_time", "scheduleTime", "schedule_time",
                "startHour", "start_hour", "displayTime", "display_time",
                "timeString", "time_string", "persianTime", "persian_time",
                "time", "start", "start_time_date", "startOnUtc", "start_on_utc",
                "startDate", "start_date", "dateTime", "date_time", "dateTimeStr",
                "date_label", "date"
            )
            for (node in nodes) {
                for (k in timeKeys) {
                    val txt = node.optString(k)
                    val clock = extractClockTimeFromText(txt)
                    if (clock.isNotBlank()) return clock
                }
            }
            for (node in nodes) {
                readExplicitEpoch(
                    node,
                    "start_time_timestamp", "startTimestamp", "start_timestamp",
                    "kickoff_timestamp", "event_timestamp", "timestamp"
                )?.let { ts ->
                    return tehranClockTimeFromEpoch(ts)
                }
            }
            return ""
        }

        private fun isCleanKickoffMinute(clockTime: String): Boolean {
            val mins = clockMinutesOfDay(clockTime) ?: return false
            return mins % 5 == 0
        }

        fun resolveBestDisplayClockTime(vararg candidates: String): String {
            val extracted = candidates.mapNotNull { raw ->
                extractClockTimeFromText(raw).takeIf { it.isNotBlank() }
            }
            if (extracted.isEmpty()) return ""
            val primary = extracted.first()
            if (extracted.size == 1 || isCleanKickoffMinute(primary)) return primary
            val primaryMins = clockMinutesOfDay(primary) ?: return primary
            // Prefer a clean 5-minute official kickoff time (e.g. 16:00) over an early stream-start timestamp (e.g. 15:53)
            val cleanAlternative = extracted.drop(1).firstOrNull { alt ->
                val altMins = clockMinutesOfDay(alt) ?: return@firstOrNull false
                isCleanKickoffMinute(alt) && clockMinutesDiff(primaryMins, altMins) <= 25
            }
            return cleanAlternative ?: primary
        }

        fun broadcastSortKeyMinutes(
            clockTime: String,
            isTomorrow: Boolean,
            nowMs: Long = System.currentTimeMillis(),
            isLive: Boolean = false
        ): Int {
            val mins = clockMinutesOfDay(clockTime) ?: return Int.MAX_VALUE
            if (isTomorrow) return mins
            val nowCal = Calendar.getInstance(TEHRAN_TIME_ZONE, Locale.US).apply { timeInMillis = nowMs }
            val nowHour = nowCal.get(Calendar.HOUR_OF_DAY)
            // When it is daytime/evening (>= 05:00), late-night 00:00..04:59 matches in today's slate happen after 23:59 tonight
            if (nowHour >= 5 && mins < 5 * 60) {
                return mins + 24 * 60
            }
            // After midnight (00:00..04:59), ongoing live matches that kicked off late yesterday evening (>= 19:00)
            // started before today's 00:xx matches and should sort chronologically ahead of them
            if (isLive && nowHour < 5 && mins >= 19 * 60) {
                return mins - 24 * 60
            }
            return mins
        }

        private fun clockMinutesOfDay(rawTime: String): Int? {
            val clock = extractClockTimeFromText(rawTime)
            if (clock.isBlank()) return null
            val ascii = toAsciiDigits(clock)
            val h = ascii.substringBefore(':').toIntOrNull() ?: return null
            val m = ascii.substringAfter(':').toIntOrNull() ?: return null
            return h * 60 + m
        }

        private fun clockMinutesDiff(a: Int, b: Int): Int {
            val direct = kotlin.math.abs(a - b)
            return minOf(direct, 1440 - direct)
        }

        private val COMPETITION_SEGMENT_KEYWORDS = listOf(
            "لیگ", "جام", "فوتبال", "فوتسال", "والیبال", "بسکتبال", "هندبال",
            "تنیس", "کشتی", "اسنوکر", "پخش زنده", "زنده", "لالیگا", "سری ا",
            "بوندسلیگا", "چمپیونزلیگ", "هفته", "مرحله", "فینال", "مقدماتی",
            "گروه", "دور رفت", "دور برگشت", "nba", "ufc", "f1", "فرمول"
        )

        private val GENERIC_CLUB_WORDS = setOf(
            "رئال", "اتلتیکو", "منچستر", "یونایتد", "سیتی", "استقلال", "سنت",
            "سان", "دینامو", "المپیک", "اسپورت", "باشگاه", "تیم", "ملی",
            "فوتبال", "ایران", "تهران", "اصفهان", "تبریز", "لندن", "مادرید",
            "عربستان", "امارات", "قطر", "ترکیه", "پرتغال", "یونان", "پیکان", "جوانان", "بانوان"
        )

        private fun isCompetitionOrNoiseSegment(normSegment: String): Boolean {
            if (normSegment.isBlank()) return true
            if (COMPETITION_SEGMENT_KEYWORDS.any { normSegment.contains(it) }) {
                return true
            }
            return false
        }

        fun cleanGameName(value: String): String {
            var s = value
                .replace(Regex("""[\u200B\u200D\u200E\u200F\uFEFF\u202A-\u202E]"""), "")
                .trim()
            if (s.contains('|')) {
                val segments = s.split('|').map { it.trim() }.filter { it.isNotBlank() }
                val matchSegment = segments.firstOrNull { seg ->
                    STRONG_VERSUS_SPLIT_REGEX.containsMatchIn(seg) || SOFT_VERSUS_SPLIT_REGEX.containsMatchIn(seg)
                }
                s = matchSegment ?: segments.firstOrNull().orEmpty()
            }
            // Strip leading clock times first, then label prefixes ending in ": " (e.g. "هفته ۲۸ لیگ برتر: ...")
            s = s.replace(Regex("""^(?:ساعت\s+)?[0-9۰-۹]{1,2}:[0-9۰-۹]{2}\s*"""), "")
            s = s.replace(Regex("""^[^:]{2,46}:\s+"""), "")
            s = s.replace(Regex("""^[^0-9۰-۹:]{2,42}:(?![0-9۰-۹])\s*"""), "")
            s = s.replace(Regex("""\([^)]*\)"""), " ")
                .replace(Regex("""\[[^\]]*]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            var prev = ""
            while (s != prev) {
                prev = s
                s = s.replace(LEADING_NOISE_PREFIX_REGEX, "").trim()
            }
            return s
        }

        private fun normalizePersianTextForMatching(value: String): String {
            return Normalizer.normalize(cleanGameName(value), Normalizer.Form.NFKC)
                .replace(Regex("""[\u200B\u200D\u200E\u200F\uFEFF\u202A-\u202E]"""), "")
                .lowercase(Locale.US)
                .replace('ي', 'ی')
                .replace('ى', 'ی')
                .replace('ك', 'ک')
                .replace('أ', 'ا')
                .replace('إ', 'ا')
                .replace('آ', 'ا')
                .replace('ة', 'ه')
                .replace('ۀ', 'ه')
                .replace('ہ', 'ه')
                .replace('ھ', 'ه')
                .replace('ؤ', 'و')
                .replace('ئ', 'ی')
                .replace(Regex("""[\u064B-\u065F\u0670]"""), "")
                .replace('\u200C', ' ')
                .replace('.', ' ')
                .replace('،', ' ')
                .replace(Regex("""\s+"""), " ")
                .trim()
        }

        private val EXTENDED_TEAM_PREFIX_REGEX = Regex(
            """^(?:تیم\s+ملی|تیم\s+های|تیمهای|باشگاه\s+فوتبال|باشگاه|تیم|فوتبال|والیبال|بسکتبال|فوتسال|اف\s*سی|اس\s*سی|آف\s*سی|ا\s*ث|اث|ا\s*اس|اس\s*اس|ار\s*بی|سی\s*اف|اف\s*کی|یو\s*اس|fc|sc|ac|as|rb|cf)\s+""",
            RegexOption.IGNORE_CASE
        )

        private fun canonicalizeTeamToken(rawTeam: String): String {
            var cleaned = rawTeam.trim()
            var prev = ""
            while (cleaned != prev) {
                prev = cleaned
                cleaned = cleaned.replace(EXTENDED_TEAM_PREFIX_REGEX, "").trim()
            }
            val compact = cleaned.replace(" ", "")
            return TEAM_ALIAS_MAP[compact] ?: compact
        }

        private fun extractMatchTeams(value: String): Pair<String, String>? {
            val norm = normalizePersianTextForMatching(value)
            if (norm.isBlank()) return null
            val strongParts = norm.split(STRONG_VERSUS_SPLIT_REGEX)
                .map { it.trim() }
                .filter { it.isNotBlank() }
            if (strongParts.size >= 2) {
                val filteredParts = strongParts.filterNot { isCompetitionOrNoiseSegment(it) }
                if (filteredParts.size >= 2) {
                    return filteredParts[0] to filteredParts[1]
                }
                if (filteredParts.size == 1) {
                    val softInRemaining = filteredParts[0].split(SOFT_VERSUS_SPLIT_REGEX)
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                    if (softInRemaining.size == 2) {
                        return softInRemaining[0] to softInRemaining[1]
                    }
                }
                return strongParts[0] to strongParts[1]
            }
            val softParts = norm.split(SOFT_VERSUS_SPLIT_REGEX)
                .map { it.trim() }
                .filter { it.isNotBlank() }
            if (softParts.size == 2) {
                return softParts[0] to softParts[1]
            }
            return null
        }

        fun canonicalMatchKey(value: String): String {
            val teams = extractMatchTeams(value)
            if (teams != null) {
                val a = canonicalizeTeamToken(teams.first)
                val b = canonicalizeTeamToken(teams.second)
                if (a.isNotBlank() && b.isNotBlank()) {
                    return if (a <= b) "$a|$b" else "$b|$a"
                }
            }
            return normalizePersianTextForMatching(value).replace(" ", "")
        }

        private fun levenshteinDistance(a: String, b: String): Int {
            if (a == b) return 0
            if (a.isEmpty()) return b.length
            if (b.isEmpty()) return a.length
            var prev = IntArray(b.length + 1) { it }
            var curr = IntArray(b.length + 1)
            for (i in 1..a.length) {
                curr[0] = i
                for (j in 1..b.length) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    curr[j] = minOf(
                        curr[j - 1] + 1,
                        prev[j] + 1,
                        prev[j - 1] + cost
                    )
                }
                val tmp = prev
                prev = curr
                curr = tmp
            }
            return prev[b.length]
        }

        private fun teamsMatchLoosely(t1: String, t2: String): Boolean {
            val c1 = canonicalizeTeamToken(t1)
            val c2 = canonicalizeTeamToken(t2)
            if (c1.isBlank() || c2.isBlank()) return false
            if (c1 == c2) return true
            val minLen = minOf(c1.length, c2.length)
            if (minLen >= 3 && (c1.contains(c2) || c2.contains(c1))) {
                return true
            }
            if (minLen >= 4) {
                val maxAllowedDist = if (minLen >= 7) 2 else 1
                if (kotlin.math.abs(c1.length - c2.length) <= maxAllowedDist &&
                    levenshteinDistance(c1, c2) <= maxAllowedDist
                ) {
                    return true
                }
            }
            fun teamWords(raw: String): List<String> {
                var cleaned = raw.trim()
                var prev = ""
                while (cleaned != prev) {
                    prev = cleaned
                    cleaned = cleaned.replace(EXTENDED_TEAM_PREFIX_REGEX, "").trim()
                }
                return cleaned.split(' ').map { it.trim() }.filter { it.length >= 2 }
            }
            val w1 = teamWords(t1)
            val w2 = teamWords(t2)
            if (w1.isNotEmpty() && w2.isNotEmpty()) {
                val shorter = if (w1.size <= w2.size) w1 else w2
                val longer = if (w1.size <= w2.size) w2 else w1
                val longerCompact = if (w1.size <= w2.size) c2 else c1
                if (shorter.all { tok ->
                        longerCompact.contains(tok) || longer.any { lt ->
                            tok.length >= 4 && lt.length >= 4 && levenshteinDistance(tok, lt) <= 1
                        }
                    }
                ) {
                    return true
                }
                // Distinctive club-name token match (e.g. "اسپورتینگ لیسبون" vs "اسپورتینگ پرتغال", "الهلال عربستان" vs "الهلال ریاض")
                val distinctive1 = w1.filter { it.length >= 4 && it !in GENERIC_CLUB_WORDS }
                val distinctive2 = w2.filter { it.length >= 4 && it !in GENERIC_CLUB_WORDS }
                if (distinctive1.any { d1 ->
                        distinctive2.any { d2 ->
                            d1 == d2 || (minOf(d1.length, d2.length) >= 5 && levenshteinDistance(d1, d2) <= 1)
                        }
                    }
                ) {
                    return true
                }
            }
            return false
        }

        private fun hasStrongSingleTeamOverlap(titleA: String, titleB: String): Boolean {
            val teamsA = extractMatchTeams(titleA) ?: return false
            val teamsB = extractMatchTeams(titleB) ?: return false
            val pairs = listOf(
                teamsA.first to teamsB.first,
                teamsA.first to teamsB.second,
                teamsA.second to teamsB.first,
                teamsA.second to teamsB.second
            )
            return pairs.any { (x, y) ->
                val cx = canonicalizeTeamToken(x)
                val cy = canonicalizeTeamToken(y)
                minOf(cx.length, cy.length) >= 4 && teamsMatchLoosely(x, y)
            }
        }

        fun areProgramsSameMatch(titleA: String, titleB: String): Boolean {
            val canonA = canonicalMatchKey(titleA)
            val canonB = canonicalMatchKey(titleB)
            if (canonA.isNotBlank() && canonA == canonB) return true

            val teamsA = extractMatchTeams(titleA)
            val teamsB = extractMatchTeams(titleB)
            if (teamsA != null && teamsB != null) {
                return (teamsMatchLoosely(teamsA.first, teamsB.first) && teamsMatchLoosely(teamsA.second, teamsB.second)) ||
                    (teamsMatchLoosely(teamsA.first, teamsB.second) && teamsMatchLoosely(teamsA.second, teamsB.first))
            }

            if (canonA.length >= 6 && canonB.length >= 6 && (canonA.contains(canonB) || canonB.contains(canonA))) {
                return true
            }
            val wordsA = normalizePersianTextForMatching(titleA).split(' ').filter { it.length >= 3 }.toSet()
            val wordsB = normalizePersianTextForMatching(titleB).split(' ').filter { it.length >= 3 }.toSet()
            if (wordsA.size >= 2 && wordsB.size >= 2) {
                val shared = wordsA.intersect(wordsB).size
                val minSize = minOf(wordsA.size, wordsB.size)
                if (shared >= 2 && shared * 10 >= minSize * 6) return true
            }
            return false
        }

        fun gameKey(value: String): String {
            return normalizePersianTextForMatching(value)
                .replace('–', '-')
                .replace('—', '-')
                .replace(Regex("""\s*-\s*"""), "|")
        }

        fun safeHttpsUrl(raw: String, allowedHosts: Set<String>): String {
            return runCatching {
                val url = URL(raw)
                if (url.protocol == "https" && url.host in allowedHosts) url.toExternalForm() else ""
            }.getOrDefault("")
        }

        fun safeVarzesh3MatchUrl(pathOrUrl: String): String {
            if (pathOrUrl.isBlank()) return ""
            val normalized = if (pathOrUrl.startsWith("http://")) {
                "https://" + pathOrUrl.removePrefix("http://")
            } else {
                pathOrUrl
            }
            return runCatching {
                if (normalized.startsWith("/") && !normalized.startsWith("//")) {
                    val u = URL(URL("https://www.varzesh3.ir"), normalized)
                    if (u.host == "www.varzesh3.ir") u.toExternalForm() else ""
                } else {
                    safeHttpsUrl(normalized, setOf("www.varzesh3.ir", "varzesh3.ir"))
                }
            }.getOrDefault("")
        }

        fun toPersianDigits(input: Int): String = toPersianDigits(input.toString())

        fun toPersianDigits(input: String): String {
            val persian = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
            val sb = StringBuilder(input.length)
            for (ch in input) {
                if (ch in '0'..'9') sb.append(persian[ch - '0']) else sb.append(ch)
            }
            return sb.toString()
        }
    }
}

class HttpStatusException(val code: Int, override val message: String) : Exception(message)
