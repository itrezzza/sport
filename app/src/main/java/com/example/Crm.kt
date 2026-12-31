package com.example

import android.content.Context
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.auth.SessionStore
import com.example.data.model.*
import com.example.data.network.SportsRepository
import com.example.ui.viewmodel.*
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.tasks.await
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

internal fun JSONObject.rows(key: String): List<JSONObject> {
    val a = optJSONArray(key) ?: return emptyList()
    return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
}
internal fun JSONObject.s(key: String) = optString(key, "").takeUnless { it == "null" }.orEmpty()
internal val JSONObject.key get() = "crm-" + s("id")
internal val JSONObject.fixture get() = s("host") + " - " + s("guest")

object Crm {
    val feed = MutableStateFlow(JSONObject())
    val shop = MutableStateFlow<JSONObject?>(null)
    val routeReadyFor = MutableStateFlow<String?>(null)
    private var checkedToken: String? = null
    private var leaseEnd = 0L
    val shopError = MutableStateFlow("")
    private val reloadShop = MutableStateFlow(0L)
    fun refreshShop() { reloadShop.value++ }
    private fun applyShop(vm: SportsViewModel, data: JSONObject?) {
        val enabled = data?.optBoolean("active") == true
        val proxy = if (enabled) data?.optJSONObject("proxy") else null
        vm.applySubscription(SubscriptionProxyConfig(
            isSubscriptionActive = enabled,
            protocol = ProxyProtocol.fromId(proxy?.optString("protocol")),
            host = proxy?.optString("host").orEmpty(),
            port = proxy?.optInt("port", 0) ?: 0,
            username = proxy?.optString("username").orEmpty(),
            password = proxy?.optString("password").orEmpty(),
            proxyApiRequests = proxy?.optBoolean("api", true) ?: true
        ))
        subscriptionActive.value = enabled
        subscriptionExpires.value = data?.s("expires")?.takeIf { it.isNotBlank() }
        data?.remove("proxy")
        data?.put("receivedAt", android.os.SystemClock.elapsedRealtime())
        shop.value = data
    }
    val subscriptionActive = MutableStateFlow(false)
    val subscriptionExpires = MutableStateFlow<String?>(null)
    private val base = BuildConfig.CRM_URL.trimEnd('/')
    private val client = OkHttpClient.Builder().callTimeout(14, TimeUnit.SECONDS)
        .followRedirects(false).build()
    private var etag = ""
    private const val V3 = "https://web-api.varzesh3.ir/v2.0"
    private const val ANTEN = "https://mapi.antenapi.com"
    private const val APARAT = "https://www.aparatsport.com"

    val routing = Interceptor { chain ->
        val req = chain.request()
        val u = req.url
        val config = feed.value.optJSONObject("api")
        val pair = when (u.host) {
            "web-api.varzesh3.ir" -> "varzesh3" to V3
            "mapi.antenapi.com", "www.anten.ir", "anten.ir" -> "anten" to ANTEN
            "www.aparatsport.com", "www.aparatsport.ir", "aparatsport.com", "aparatsport.ir" -> "aparat" to APARAT
            else -> null
        }
        val target = pair?.let { config?.s(it.first) }.orEmpty()
        if (pair == null || !target.startsWith("https://") || target == pair.second) {
            chain.proceed(req)
        } else {
            val path = if (pair.first == "varzesh3") u.encodedPath.removePrefix("/v2.0") else u.encodedPath
            val next = (target.trimEnd('/') + path).toHttpUrl().newBuilder()
                .encodedQuery(u.encodedQuery).build()
            val b = req.newBuilder().url(next)
            if (u.host != next.host) b.removeHeader("Authorization").removeHeader("Cookie").removeHeader("Host")
            chain.proceed(b.build())
        }
    }

    @Synchronized private fun device(ctx: Context): String {
        val f = File(ctx.noBackupFilesDir, "crm-device")
        if (f.exists()) f.readText().trim().takeIf { it.length == 36 }?.let { return it }
        return UUID.randomUUID().toString().also { f.writeText(it) }
    }

    suspend fun post(path: String, data: JSONObject, token: String? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val b = Request.Builder().url(base + path)
                .post(data.toString().toRequestBody("application/json".toMediaType()))
            if (token != null) b.header("Authorization", "Bearer $token")
            client.newCall(b.build()).execute().use { r ->
                val json = JSONObject(r.body?.string().orEmpty())
                if (!r.isSuccessful) error(json.optString("detail", "خطا در ثبت درخواست"))
                json
            }
        }

    suspend fun get(path: String, token: String? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val b = Request.Builder().url(base + path)
            if (token != null) b.header("Authorization", "Bearer $token")
            client.newCall(b.build()).execute().use { r ->
                val json = JSONObject(r.body?.string().orEmpty())
                if (!r.isSuccessful) error(json.optString("detail", "خطا در دریافت"))
                json
            }
        }

    suspend fun vote(ctx: Context, id: String, index: Int) = withContext(Dispatchers.IO) {
        post("/api/vote/$id", JSONObject().put("deviceId",device(ctx)).put("choice",index))
    }

    private suspend fun ping(ctx: Context) {
        val token = runCatching { withTimeout(5000L) { FirebaseMessaging.getInstance().token.await() } }.getOrNull()
        post("/api/ping", JSONObject().put("deviceId",device(ctx))
            .put("version",BuildConfig.VERSION_NAME).put("fcmToken",token))
    }

    fun attach(owner: LifecycleOwner, ctx: Context, vm: SportsViewModel) {
        if (!base.startsWith("https://")) return
        val prefs = ctx.getSharedPreferences("crm-config",Context.MODE_PRIVATE)
        if (!feed.value.has("api")) runCatching {
            feed.value = JSONObject().put("api",JSONObject(prefs.getString("api","{}") ?: "{}"))
        }
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch(Dispatchers.IO) {
                    while (isActive) {
                        val start = android.os.SystemClock.elapsedRealtime()
                        runCatching { ping(ctx) }
                        delay((180000L - (android.os.SystemClock.elapsedRealtime() - start)).coerceAtLeast(1000L))
                    }
                }
                launch(Dispatchers.IO) {
                    while (isActive) {
                        runCatching {
                            val req = Request.Builder().url(base + "/api/feed.json")
                                .apply { if (etag.isNotEmpty()) header("If-None-Match",etag) }.build()
                            client.newCall(req).execute().use { r ->
                                if (r.isSuccessful) {
                                    val next = JSONObject(r.body?.string().orEmpty())
                                    require(next.getInt("schemaVersion")==1)
                                    val config = next.getJSONObject("api").toString()
                                    val changed = config != feed.value.optJSONObject("api")?.toString()
                                    prefs.edit().putString("api",config).apply()
                                    withContext(Dispatchers.Main) {
                                        feed.value = next
                                        vm.enforceCrm(next)
                                        if (changed) { vm.loadPrograms(); vm.refreshLiveScores() }
                                    }
                                    etag = r.header("ETag").orEmpty()
                                }
                            }
                        }
                        delay(30000L)
                    }
                }
                launch {
                    SessionStore.user.collectLatest { user ->
                        val token = SessionStore.token
                        if (user == null || token != checkedToken || android.os.SystemClock.elapsedRealtime() >= leaseEnd) {
                            routeReadyFor.value = null
                            applyShop(vm, null)
                            shopError.value = ""
                        }
                        if (user == null || token.isNullOrBlank()) return@collectLatest
                        reloadShop.collectLatest {
                            while (isActive && SessionStore.token == token) {
                                try {
                                    val result = get("/api/subscription/me", token)
                                    if (SessionStore.token != token) break
                                    checkedToken = token
                                    val seconds = if (result.optBoolean("active")) result.optLong("validFor", 30L) else 90L
                                    leaseEnd = android.os.SystemClock.elapsedRealtime() + seconds.coerceIn(0L, 90L) * 1000L
                                    applyShop(vm, result)
                                    routeReadyFor.value = user.uid
                                    shopError.value = if (result.s("reason") == "relogin") "دوباره با گوگل وارد شوید." else ""
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    if (SessionStore.token != token) break
                                    if (e is IllegalStateException || android.os.SystemClock.elapsedRealtime() >= leaseEnd || token != checkedToken) {
                                        routeReadyFor.value = null
                                        applyShop(vm, null)
                                    }
                                    shopError.value = if (e is IllegalStateException) e.message.orEmpty() else "وضعیت اشتراک دریافت نشد."
                                }
                                val interval = if (shop.value?.optJSONObject("order") != null || shopError.value.isNotEmpty()) 12_000L else 30_000L
                                val remaining = leaseEnd - android.os.SystemClock.elapsedRealtime()
                                delay(if (remaining > 0L) minOf(interval, remaining) else interval)
                                if (subscriptionActive.value && android.os.SystemClock.elapsedRealtime() >= leaseEnd) {
                                    routeReadyFor.value = null
                                    applyShop(vm, null)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun today(f: JSONObject) = f.rows("games").filter {
        it.s("date") == SportsRepository.currentTehranIsoDate()
    }
    fun same(row: JSONObject, game: MergedBroadcastGame): Boolean {
        if (game.isTomorrow) return false
        if (game.key.startsWith("crm-")) return game.key == row.key
        return SportsRepository.areProgramsSameMatch(row.fixture,game.title) ||
            (game.hostName.isNotBlank() && game.guestName.isNotBlank() &&
                SportsRepository.areProgramsSameMatch(row.fixture,game.hostName+" - "+game.guestName))
    }
    fun servers(game: MergedBroadcastGame, f: JSONObject): List<JSONObject> {
        val ids = today(f).filter { it.optBoolean("enabled",true) && same(it,game) }.map { it.s("id") }
        return f.rows("servers").filter { it.s("matchId") in ids }
    }

    fun broadcast(state: BroadcastUiState, f: JSONObject): BroadcastUiState {
        val fixtures = today(f)
        val off = fixtures.filterNot { it.optBoolean("enabled",true) }
        val list = state.mergedGames.filterNot { game -> off.any { same(it,game) } }.toMutableList()
        val ids = f.rows("servers").map { it.s("matchId") }.toSet()
        for (g in fixtures) {
            if (!g.optBoolean("enabled",true) || g.s("id") !in ids || list.any { same(g,it) }) continue
            val sources = state.rawPrograms.filter { !it.isTomorrow && SportsRepository.areProgramsSameMatch(g.fixture,it.title) }
                .associateBy { it.source }
            list.add(MergedBroadcastGame(key=g.key,title=g.fixture,time=g.s("time"),
                isLive=g.optBoolean("live"),hostName=g.s("host"),guestName=g.s("guest"),
                hostLogoUrl=g.s("hostLogo"),guestLogoUrl=g.s("guest"),leagueTitle=g.s("league"),sources=sources))
        }
        val manual = f.rows("highlights").map {
            MatchHighlightItem(it.key,it.s("title"),it.s("image"),it.s("duration"),videoPageUrl=it.s("url"))
        }
        return state.copy(mergedGames=list,highlights=manual+state.highlights,
            watchChooserGame=state.watchChooserGame?.takeUnless { game -> off.any { same(it,game) } })
    }

    fun scores(state: ScoresUiState, f: JSONObject): ScoresUiState {
        val extra = today(f).filter { it.optBoolean("manual") }.groupBy { it.s("league") }.map { (league, rows) ->
            LeagueGroup(league,1,rows.map {
                MatchSummary(it.s("id"),TeamInfo(name=it.s("host"),logoUrl=it.s("hostLogo")),
                    TeamInfo(name=it.s("guest"),logoUrl=it.s("guestLogo")),
                    goals=if(it.has("homeScore")) MatchGoals(it.optInt("homeScore"),it.optInt("awayScore")) else null,
                    isLive=it.optBoolean("live"),time=it.s("time"),date=it.s("date"),
                    startOnUtc=it.s("startOnUtc"),statusTitle=it.s("statusTitle"))
            })
        }
        return state.copy(leagues=extra+state.leagues,liveCount=state.liveCount+extra.sumOf { g -> g.matches.count { it.isLive } })
    }
    fun news(state: NewsUiState,f: JSONObject): NewsUiState {
        val extra = f.rows("news").map {
            NewsArticle(it.key,it.s("title"),it.s("body"),it.s("url"),it.s("image"),sourceName=it.s("source"))
        }
        return state.copy(articles=extra+state.articles,sliderArticles=extra+state.sliderArticles,
            errorMessage=if(extra.isEmpty()) state.errorMessage else null)
    }
    fun stories(state: StoryUiState,f: JSONObject): StoryUiState = state
}

class CrmMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val n=message.notification ?: return
        val manager=getSystemService(NotificationManager::class.java) ?: return
        val channel="crm_notifications"
        if(Build.VERSION.SDK_INT>=26) manager.createNotificationChannel(
            NotificationChannel(channel,"اعلان‌های خط بازی",NotificationManager.IMPORTANCE_DEFAULT))
        val pending=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val builder=NotificationCompat.Builder(this,channel).setSmallIcon(applicationInfo.icon)
            .setContentTitle(n.title).setContentText(n.body).setContentIntent(pending).setAutoCancel(true)
        val imageUrl=n.imageUrl?.toString() ?: message.data["image"]
        if(!imageUrl.isNullOrBlank()) {
            runCatching {
                val bmp=java.net.URL(imageUrl).openStream().use { android.graphics.BitmapFactory.decodeStream(it) }
                if(bmp!=null) builder.setLargeIcon(bmp)
                    .setStyle(NotificationCompat.BigPictureStyle().bigPicture(bmp).bigLargeIcon(null as android.graphics.Bitmap?))
            }
        }
        val notification=builder.build()
        runCatching { manager.notify(message.messageId?.hashCode() ?: System.currentTimeMillis().toInt(),notification) }
    }
}
